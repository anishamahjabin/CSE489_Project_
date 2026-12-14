package com.campusconnect.app.data.repository.firebase

import android.util.Log
import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.NotificationRepository
import com.campusconnect.app.util.Constants
import com.google.firebase.Timestamp
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date

/** [NotificationRepository] backed by notifications/{uid}/items and the notices collection. */
class FirebaseNotificationRepository(
    private val firestore: FirebaseFirestore,
    private val authRepository: AuthRepository
) : NotificationRepository {

    private fun uid(): String = checkNotNull(authRepository.currentUserId) { "Not signed in" }

    private fun items() = firestore.collection(Constants.COLLECTION_NOTIFICATIONS).document(uid())
        .collection(Constants.COLLECTION_ITEMS)

    private val notices get() = firestore.collection(Constants.COLLECTION_NOTICES)

    override suspend fun enqueue(
        toUid: String,
        type: String,
        title: String,
        body: String,
        route: String,
        args: Map<String, String>
    ) {
        val fromUid = authRepository.currentUserId ?: return
        try {
            // Offline: queued by Firestore and sent later, so we do not wait for the server.
            NotificationWrites.newItem(firestore, toUid)
                .set(NotificationWrites.data(fromUid, type, title, body, route, args))
                .awaitOrQueuedOffline()
        } catch (e: Exception) {
            Log.w(TAG, "Notification not delivered (${e.javaClass.simpleName})") // no personal data
        }
    }

    override suspend fun getPage(cursor: Any?, pageSize: Int): Page<AppNotification> {
        var query = items().orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING).limit(pageSize.toLong())
        if (cursor is DocumentSnapshot) query = query.startAfter(cursor)
        val snapshot = query.get().await()
        // An empty inbox is normal, so (unlike other lists) an empty cached answer is not an error.
        val items = snapshot.documents.mapNotNull { it.toObject(AppNotification::class.java) }
        val next = if (snapshot.size() == pageSize) snapshot.documents.last() else null
        return Page(items, next)
    }

    override suspend fun unreadCount(): Long =
        items().whereEqualTo(FIELD_READ, false).count().get(AggregateSource.SERVER).await().count

    override suspend fun markRead(id: String) {
        items().document(id).update(FIELD_READ, true).awaitOrQueuedOffline()
    }

    override suspend fun markAllRead() {
        val unread = items().whereEqualTo(FIELD_READ, false)
            .limit(NotificationRepository.MAX_MARK_ALL.toLong()).get().await()
        if (unread.isEmpty) return
        val batch = firestore.batch()
        unread.documents.forEach { batch.update(it.reference, FIELD_READ, true) }
        batch.commit().awaitOrQueuedOffline()
    }

    override suspend fun delete(id: String) {
        items().document(id).delete().awaitOrQueuedOffline()
    }

    /** Needs the composite index items (read ASC, createdAt DESC) in firestore.indexes.json. */
    override fun newItems(sinceMillis: Long): Flow<List<AppNotification>> = callbackFlow {
        val registration = items()
            .whereEqualTo(FIELD_READ, false)
            .whereGreaterThan(Constants.FIELD_CREATED_AT, Timestamp(Date(sinceMillis)))
            .orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING)
            .limit(NotificationRepository.LIVE_LIMIT)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    // Keep the app running; the center still works when opened.
                    Log.w(TAG, "Notification listener stopped (${error.code})")
                    close()
                    return@addSnapshotListener
                }
                // Pending local writes (e.g. our own "mark read") are not new items.
                if (snapshot != null && !snapshot.metadata.hasPendingWrites()) {
                    trySend(snapshot.documents.mapNotNull { it.toObject(AppNotification::class.java) })
                }
            }
        awaitClose { registration.remove() }
    }

    override suspend fun newAnnouncements(limit: Long): List<Notice> =
        notices.whereGreaterThan(Constants.FIELD_CREATED_AT, announcementsSeenAt())
            .orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING)
            .limit(limit)
            .get().await()
            .toObjects(Notice::class.java)

    override suspend fun newAnnouncementCount(): Long =
        notices.whereGreaterThan(Constants.FIELD_CREATED_AT, announcementsSeenAt())
            .count().get(AggregateSource.SERVER).await().count

    override suspend fun markAnnouncementsSeen() {
        firestore.collection(Constants.COLLECTION_USERS).document(uid())
            .update(FIELD_ANNOUNCEMENTS_SEEN, FieldValue.serverTimestamp())
            .awaitOrQueuedOffline()
    }

    /**
     * When I last opened the center. Never opened: when my account was made, so a new
     * student is not greeted with every old notice as "new".
     */
    private suspend fun announcementsSeenAt(): Timestamp {
        val user = firestore.collection(Constants.COLLECTION_USERS).document(uid()).get().await()
        return user.getTimestamp(FIELD_ANNOUNCEMENTS_SEEN)
            ?: user.getTimestamp(Constants.FIELD_CREATED_AT)
            ?: Timestamp.now()
    }

    private companion object {
        const val TAG = "Notifications"
        const val FIELD_READ = "read"
        const val FIELD_ANNOUNCEMENTS_SEEN = "lastAnnouncementsSeenAt"
    }
}

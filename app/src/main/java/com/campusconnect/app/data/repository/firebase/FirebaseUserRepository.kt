package com.campusconnect.app.data.repository.firebase

import android.util.Log
import com.campusconnect.app.data.model.NotificationPrefs
import com.campusconnect.app.data.model.PublicProfile
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.util.Constants
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/** [UserRepository] backed by the Firestore "users" and "publicProfiles" collections. */
class FirebaseUserRepository(private val firestore: FirebaseFirestore) : UserRepository {

    private val users get() = firestore.collection(Constants.COLLECTION_USERS)
    private val publicProfiles get() = firestore.collection(Constants.COLLECTION_PUBLIC_PROFILES)

    /**
     * Creates users/{uid} and publicProfiles/{uid} in one batch (both or neither).
     * Security rules only allow role = "student", suspended = false and an empty rating here.
     */
    override suspend fun createUser(user: User) {
        val public = PublicProfile(name = user.name, department = user.department)
        firestore.batch()
            .set(users.document(user.uid), user)
            .set(publicProfiles.document(user.uid), public)
            .commit().await()
    }

    override suspend fun getUser(uid: String): User? =
        users.document(uid).get().await().toObject(User::class.java)

    /**
     * Updates only name and department, in both documents.
     * @return true if the server confirmed the change; false if the device is offline.
     *         In that case Firestore has saved the change on the device and will
     *         send it automatically when the connection comes back.
     */
    override suspend fun updateProfile(uid: String, name: String, department: String): Boolean {
        val fields = mapOf(Constants.FIELD_NAME to name, Constants.FIELD_DEPARTMENT to department)
        return firestore.batch()
            .update(users.document(uid), fields)
            .set(publicProfiles.document(uid), fields, SetOptions.merge())
            .commit().awaitOrQueuedOffline()
    }

    override suspend fun getPublicProfile(uid: String): PublicProfile? =
        publicProfiles.document(uid).get().await().toObject(PublicProfile::class.java)

    override suspend fun syncPublicProfile(uid: String, emailVerified: Boolean) {
        val user = getUser(uid) ?: return
        val ref = publicProfiles.document(uid)
        val public = ref.get().await().toObject(PublicProfile::class.java)
        if (public == null) {
            ref.set(PublicProfile(name = user.name, department = user.department, verified = emailVerified)).await()
            return
        }
        val changes = buildMap<String, Any> {
            if (public.name != user.name) put(Constants.FIELD_NAME, user.name)
            if (public.department != user.department) put(Constants.FIELD_DEPARTMENT, user.department)
            if (emailVerified && !public.verified) put(FIELD_VERIFIED, true)
            if (public.createdAt == null) put(Constants.FIELD_CREATED_AT, FieldValue.serverTimestamp())
        }
        if (changes.isNotEmpty()) ref.update(changes).await()
    }

    override suspend fun getNotificationPrefs(uid: String): NotificationPrefs {
        val snapshot = users.document(uid).get().await()
        return NotificationPrefs.fromMap(snapshot.get(FIELD_NOTIFICATION_PREFS) as? Map<*, *>)
    }

    /** Waits for the server only briefly: offline, the change is queued and sent later. */
    override suspend fun setNotificationPrefs(uid: String, prefs: NotificationPrefs) {
        users.document(uid).update(FIELD_NOTIFICATION_PREFS, prefs.toMap()).awaitOrQueuedOffline()
    }

    /** One small document; the listener stops when the collector stops (callbackFlow). */
    override fun observeUser(uid: String): Flow<User?> = callbackFlow {
        val registration = users.document(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "Profile listener stopped (${error.code})")
                close()
                return@addSnapshotListener
            }
            trySend(snapshot?.toObject(User::class.java))
        }
        awaitClose { registration.remove() }
    }

    private companion object {
        const val TAG = "UserRepository"
        const val FIELD_VERIFIED = "verified"
        const val FIELD_NOTIFICATION_PREFS = "notificationPrefs"
    }
}

/** How long to wait for the server before treating a write as "queued offline". */
private const val WRITE_TIMEOUT_MS = 10_000L

/**
 * Firestore writes never fail when offline: they are queued and the Task only
 * completes once the server confirms. So we wait a limited time instead of forever.
 * Returns true when confirmed, false when still queued (offline).
 */
suspend fun Task<Void>.awaitOrQueuedOffline(): Boolean =
    withTimeoutOrNull(WRITE_TIMEOUT_MS) { await() } != null

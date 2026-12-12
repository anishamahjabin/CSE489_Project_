package com.campusconnect.app.data.repository.firebase

import android.util.Log
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.NotificationRepository
import com.google.firebase.firestore.FirebaseFirestore

/** [NotificationRepository] backed by notifications/{uid}/items in Firestore. */
class FirebaseNotificationRepository(
    private val firestore: FirebaseFirestore,
    private val authRepository: AuthRepository
) : NotificationRepository {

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

    private companion object {
        const val TAG = "Notifications"
    }
}

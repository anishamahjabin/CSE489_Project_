package com.campusconnect.app.notifications

import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging

/**
 * The FCM topic "announcements". Every call is wrapped in try/catch: the Firebase emulators
 * and the phone-only backend have no FCM, so these simply do nothing there.
 */
object AnnouncementTopic {

    const val TOPIC = "announcements"
    private const val TAG = "AnnouncementTopic"

    fun subscribe() = run { it.subscribeToTopic(TOPIC) }

    fun unsubscribe() = run { it.unsubscribeFromTopic(TOPIC) }

    private fun run(action: (FirebaseMessaging) -> com.google.android.gms.tasks.Task<Void>) {
        try {
            action(FirebaseMessaging.getInstance())
                .addOnFailureListener { Log.i(TAG, "Topic change failed (${it.javaClass.simpleName})") }
        } catch (e: Exception) {
            Log.i(TAG, "FCM not available here (${e.javaClass.simpleName})")
        }
    }
}

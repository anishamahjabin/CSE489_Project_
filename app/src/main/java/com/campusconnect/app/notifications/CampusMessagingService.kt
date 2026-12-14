package com.campusconnect.app.notifications

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Receives pushes sent to the "announcements" topic while the app is running and shows them
 * in the Announcements channel. (With the app in the background, FCM shows a "notification"
 * push by itself, in the default channel set in the manifest.) Optional data key: noticeId.
 */
class CampusMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: message.data[KEY_TITLE].orEmpty()
        val body = message.notification?.body ?: message.data[KEY_BODY].orEmpty()
        if (title.isBlank() && body.isBlank()) return
        SystemNotifier(this).showAnnouncement(title, body, message.data[KEY_NOTICE_ID])
    }

    /** Topics need no token on our side, and tokens are never logged. */
    override fun onNewToken(token: String) = Unit

    private companion object {
        const val KEY_TITLE = "title"
        const val KEY_BODY = "body"
        const val KEY_NOTICE_ID = "noticeId"
    }
}

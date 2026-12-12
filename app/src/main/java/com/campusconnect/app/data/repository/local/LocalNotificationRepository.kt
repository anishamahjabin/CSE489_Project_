package com.campusconnect.app.data.repository.local

import com.campusconnect.app.data.repository.NotificationRepository

/** Phone-only [NotificationRepository]: items are kept per user in [LocalStore]. */
class LocalNotificationRepository(private val store: LocalStore) : NotificationRepository {

    override suspend fun enqueue(
        toUid: String,
        type: String,
        title: String,
        body: String,
        route: String,
        args: Map<String, String>
    ) {
        val fromUid = store.sessionUid ?: return
        store.update { data -> LocalNotifications.add(data, fromUid, toUid, type, title, body, route, args) }
    }
}

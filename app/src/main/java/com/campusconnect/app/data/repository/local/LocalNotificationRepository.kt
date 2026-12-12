package com.campusconnect.app.data.repository.local

import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.repository.NotificationRepository
import java.util.UUID
import org.json.JSONObject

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
        store.update { data ->
            val inbox = data.section(LocalStore.NOTIFICATIONS).section(toUid)
            inbox.put(UUID.randomUUID().toString(), JSONObject()
                .put("type", type)
                .put("title", title.take(AppNotification.MAX_TITLE_LENGTH))
                .put("body", body.take(AppNotification.MAX_BODY_LENGTH))
                .put("route", route)
                .put("args", JSONObject(args))
                .put("read", false)
                .put("createdAt", System.currentTimeMillis())
                .put("fromUid", fromUid))
        }
    }
}

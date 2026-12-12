package com.campusconnect.app.data.repository.local

import com.campusconnect.app.data.model.AppNotification
import java.util.UUID
import org.json.JSONObject

/** Adds notification items inside a [LocalStore.update], so they are saved with the action that caused them. */
internal object LocalNotifications {

    fun add(
        data: JSONObject,
        fromUid: String,
        toUid: String,
        type: String,
        title: String,
        body: String,
        route: String,
        args: Map<String, String>
    ) {
        data.section(LocalStore.NOTIFICATIONS).section(toUid).put(UUID.randomUUID().toString(), JSONObject()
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

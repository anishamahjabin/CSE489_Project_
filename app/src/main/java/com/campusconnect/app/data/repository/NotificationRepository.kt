package com.campusconnect.app.data.repository

/**
 * Writes items into another user's notification inbox (notifications/{toUid}/items).
 * Called when a message is sent, a claim is decided, an item is sold or rated.
 * Reading and showing the inbox is Feature 8 (Notifications).
 */
interface NotificationRepository {

    /**
     * Adds one notification for [toUid] from the signed-in user.
     * [route] + [args] name the screen to open when it is tapped (see ui/RouteResolver.kt).
     * Never throws: a lost notification must not undo the action that caused it.
     */
    suspend fun enqueue(
        toUid: String,
        type: String,
        title: String,
        body: String,
        route: String,
        args: Map<String, String> = emptyMap()
    )
}

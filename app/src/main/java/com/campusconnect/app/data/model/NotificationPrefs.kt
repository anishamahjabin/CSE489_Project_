package com.campusconnect.app.data.model

/**
 * Which kinds of SYSTEM notifications the user wants, stored in users/{uid}.notificationPrefs.
 * Missing values count as on. The notification center always lists every item; these switches
 * only decide whether the phone also shows a notification for it.
 */
data class NotificationPrefs(
    val messages: Boolean = true,
    val events: Boolean = true,
    val announcements: Boolean = true,
    val lostFound: Boolean = true
) {
    fun toMap(): Map<String, Boolean> = mapOf(
        KEY_MESSAGES to messages,
        KEY_EVENTS to events,
        KEY_ANNOUNCEMENTS to announcements,
        KEY_LOST_FOUND to lostFound
    )

    companion object {
        const val KEY_MESSAGES = "messages"
        const val KEY_EVENTS = "events"
        const val KEY_ANNOUNCEMENTS = "announcements"
        const val KEY_LOST_FOUND = "lostFound"

        /** Reads the stored map; anything missing or not a boolean is on. */
        fun fromMap(map: Map<*, *>?): NotificationPrefs = NotificationPrefs(
            messages = map?.get(KEY_MESSAGES) as? Boolean ?: true,
            events = map?.get(KEY_EVENTS) as? Boolean ?: true,
            announcements = map?.get(KEY_ANNOUNCEMENTS) as? Boolean ?: true,
            lostFound = map?.get(KEY_LOST_FOUND) as? Boolean ?: true
        )
    }
}

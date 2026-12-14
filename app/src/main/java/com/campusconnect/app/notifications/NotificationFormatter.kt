package com.campusconnect.app.notifications

import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.model.AppNotification.Types
import com.campusconnect.app.data.model.NotificationPrefs
import com.campusconnect.app.data.model.Routes

/** The four system notification channels; each one has a switch in Notification settings. */
enum class NotificationKind { MESSAGES, EVENTS, ANNOUNCEMENTS, LOST_FOUND }

/**
 * Pure rules about one notification item: which channel it belongs to, whether the user's
 * preferences allow a system notification for it, and its display text.
 * No Android classes, so it is unit-tested (NotificationFormatterTest).
 */
object NotificationFormatter {

    /** Shown on the badge when there are more than this many. */
    const val MAX_BADGE = 99

    /**
     * Channel of an item [type]. Claims and ratings use Lost & Found (the brief groups them);
     * warnings and report results are admin messages, so they use Announcements.
     */
    fun kindOf(type: String): NotificationKind = when (type) {
        Types.MESSAGE -> NotificationKind.MESSAGES
        Types.EVENT_UPDATE -> NotificationKind.EVENTS
        Types.CLAIM, Types.RATING -> NotificationKind.LOST_FOUND
        else -> NotificationKind.ANNOUNCEMENTS
    }

    /** True if the switch for [kind] is on. Preferences only control SYSTEM notifications. */
    fun isAllowed(kind: NotificationKind, prefs: NotificationPrefs): Boolean = when (kind) {
        NotificationKind.MESSAGES -> prefs.messages
        NotificationKind.EVENTS -> prefs.events
        NotificationKind.ANNOUNCEMENTS -> prefs.announcements
        NotificationKind.LOST_FOUND -> prefs.lostFound
    }

    fun isAllowed(item: AppNotification, prefs: NotificationPrefs): Boolean = isAllowed(kindOf(item.type), prefs)

    /** True if [item] is about the chat the user is looking at right now (then nothing is shown). */
    fun isForOpenChat(item: AppNotification, openChatId: String?): Boolean =
        openChatId != null && item.route == Routes.CHAT && item.args[Routes.ARG_ID] == openChatId

    /**
     * Tag of the system notification. Messages of one chat share a tag, so a new message
     * replaces the previous one instead of piling up; other items get their own.
     */
    fun systemTag(item: AppNotification): String =
        if (item.route == Routes.CHAT) chatTag(item.args[Routes.ARG_ID].orEmpty()) else "item:${item.id}"

    fun chatTag(chatId: String): String = "chat:$chatId"

    /** One line for the in-app banner: "Title: body", or just the title when there is no body. */
    fun bannerText(item: AppNotification): String {
        val title = item.title.trim()
        val body = item.body.trim()
        return when {
            body.isEmpty() -> title
            title.isEmpty() -> body
            else -> "$title: $body"
        }
    }

    /** Badge text: null when there is nothing to show, "99+" above [MAX_BADGE]. */
    fun badgeText(count: Long): String? = when {
        count <= 0 -> null
        count > MAX_BADGE -> "$MAX_BADGE+"
        else -> count.toString()
    }
}

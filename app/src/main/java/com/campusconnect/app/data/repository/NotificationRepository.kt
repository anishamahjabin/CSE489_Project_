package com.campusconnect.app.data.repository

import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.data.model.Page
import kotlinx.coroutines.flow.Flow

/**
 * The signed-in user's notification inbox (notifications/{uid}/items) and "new announcements"
 * (notices posted since users/{uid}.lastAnnouncementsSeenAt). Items are written by the action
 * that causes them (a message, a claim, a rating, an admin decision).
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

    /** My notifications, newest first, [pageSize] at a time. */
    suspend fun getPage(cursor: Any? = null, pageSize: Int = Page.DEFAULT_SIZE): Page<AppNotification>

    /** How many of my notifications are unread (a count query, not a download). */
    suspend fun unreadCount(): Long

    suspend fun markRead(id: String)

    /** Marks every unread notification read (at most [MAX_MARK_ALL] at once). */
    suspend fun markAllRead()

    /** Removes one notification (swipe to dismiss). */
    suspend fun delete(id: String)

    /**
     * Live: my unread notifications created after [sinceMillis], newest first (at most
     * [LIVE_LIMIT]). The only app-wide listener; it is stopped on logout.
     */
    fun newItems(sinceMillis: Long): Flow<List<AppNotification>>

    /** Notices posted since I last opened the notification center (at most [limit]). */
    suspend fun newAnnouncements(limit: Long = Page.DEFAULT_SIZE.toLong()): List<Notice>

    /** How many notices are new for me (a count query). */
    suspend fun newAnnouncementCount(): Long

    /** Remembers that I have seen the announcements up to now (users/{uid}.lastAnnouncementsSeenAt). */
    suspend fun markAnnouncementsSeen()

    companion object {
        const val LIVE_LIMIT = 20L
        const val MAX_MARK_ALL = 400
    }
}

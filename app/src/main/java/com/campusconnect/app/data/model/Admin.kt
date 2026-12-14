package com.campusconnect.app.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

/** One entry of adminLogs/{id}: what an admin did, to what, and why. Never changed. */
data class AdminLog(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val adminName: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val note: String = "",
    val createdAt: Timestamp? = null
) {
    /** Values of [action]. */
    object Actions {
        const val CREATE_NOTICE = "create_notice"
        const val EDIT_NOTICE = "edit_notice"
        const val PIN_NOTICE = "pin_notice"
        const val UNPIN_NOTICE = "unpin_notice"
        const val DELETE_NOTICE = "delete_notice"
        const val CREATE_EVENT = "create_event"
        const val EDIT_EVENT = "edit_event"
        const val DELETE_EVENT = "delete_event"
        const val DISMISS_REPORT = "dismiss_report"
        const val REMOVE_CONTENT = "remove_content"
        const val WARN_USER = "warn_user"
        const val SUSPEND_USER = "suspend_user"
        const val UNSUSPEND_USER = "unsuspend_user"
    }
}

/** The dashboard tiles, each from a count() query. */
data class AdminStats(
    val users: Long = 0,
    val openReports: Long = 0,
    val availableListings: Long = 0,
    val openLostFound: Long = 0,
    val upcomingEvents: Long = 0
)

/** What an admin types into the notice form. */
data class NoticeDraft(val title: String, val body: String, val category: String, val pinned: Boolean)

/** What an admin types into the event form. */
data class EventDraft(
    val title: String,
    val description: String,
    val venue: String,
    val category: String,
    val organizer: String,
    val startTime: Timestamp,
    val capacity: Int
)

/** Counts shown on an admin's user detail screen (count() queries). */
data class UserCounts(val listings: Long, val reportsAgainst: Long)

/** The four decisions on a report. [code] is stored in reports/{id}.action. */
enum class ModerationAction(val code: String) {
    DISMISS("dismiss"),
    REMOVE_CONTENT("remove"),
    WARN("warn"),
    SUSPEND("suspend");

    companion object {
        fun fromCode(code: String?): ModerationAction? = entries.firstOrNull { it.code == code }
    }
}

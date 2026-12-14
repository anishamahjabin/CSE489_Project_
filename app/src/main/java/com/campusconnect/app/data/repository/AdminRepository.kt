package com.campusconnect.app.data.repository

import com.campusconnect.app.data.model.AdminLog
import com.campusconnect.app.data.model.AdminStats
import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.model.EventDraft
import com.campusconnect.app.data.model.ModerationAction
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.data.model.NoticeDraft
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.data.model.Registration
import com.campusconnect.app.data.model.Report
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.model.UserCounts

/**
 * Everything the admin dashboard reads and writes. Every write also adds an adminLogs entry
 * (in the same batch). The security rules allow these calls only for active admins.
 */
interface AdminRepository {

    /** The five dashboard tiles (count() aggregate queries, nothing is downloaded). */
    suspend fun stats(): AdminStats

    /** The newest [limit] admin log entries (dashboard "Recent activity"). */
    suspend fun recentLogs(limit: Long = RECENT_LOGS): List<AdminLog>

    /** The admin log, newest first, 20 per page (Activity screen). */
    suspend fun getLogs(cursor: Any?, pageSize: Int = Page.DEFAULT_SIZE): Page<AdminLog>

    /** Creates ([id] null) or edits a notice. @return its id. */
    suspend fun saveNotice(id: String?, draft: NoticeDraft): String

    suspend fun setPinned(notice: Notice, pinned: Boolean)

    suspend fun deleteNotice(notice: Notice)

    /** Events by start time, latest first, past ones included (at most [limit]). */
    suspend fun getEvents(limit: Long = MAX_EVENTS): List<CampusEvent>

    /**
     * Creates ([id] null) or edits an event. A changed date/time or venue notifies the
     * registered students (at most [com.campusconnect.app.admin.AdminRules.MAX_EVENT_RECIPIENTS]).
     * @return how many students were notified.
     * @throws IllegalArgumentException if the capacity is below the number already registered.
     */
    suspend fun saveEvent(id: String?, draft: EventDraft): Int

    /** Deletes the event and its registrations and notifies the registered students. @return how many were notified. */
    suspend fun deleteEvent(event: CampusEvent): Int

    /** Who registered, oldest registration first (at most [MAX_ATTENDEES]). */
    suspend fun getAttendees(eventId: String): List<Registration>

    /** Reports, newest first, optionally only one [status] and/or target [type]. */
    suspend fun getReports(status: String?, type: String?, cursor: Any?, pageSize: Int = Page.DEFAULT_SIZE): Page<Report>

    suspend fun getReport(id: String): Report?

    /** Title and a second line for the reported thing, or null if it no longer exists. */
    suspend fun targetPreview(report: Report): TargetPreview?

    /**
     * Applies a moderation decision (see [com.campusconnect.app.admin.ModerationPlan]): updates the
     * report, removes content / suspends when chosen, notifies the owner and the reporter, logs it.
     */
    suspend fun handleReport(report: Report, action: ModerationAction, note: String)

    /** The newest [limit] accounts; the screen searches and pages inside this window. */
    suspend fun getUsers(limit: Long = USER_WINDOW): List<User>

    suspend fun getUserCounts(uid: String): UserCounts

    /** Suspends or restores [user] with a [reason] for the log. Not yourself, not another admin. */
    suspend fun setSuspended(user: User, suspended: Boolean, reason: String)

    data class TargetPreview(val title: String, val subtitle: String)

    companion object {
        const val RECENT_LOGS = 10L
        const val MAX_EVENTS = 100L
        const val MAX_ATTENDEES = 1000L
        const val USER_WINDOW = 200L
    }
}

package com.campusconnect.app.data.repository.local

import com.campusconnect.app.admin.AdminRules
import com.campusconnect.app.admin.ModerationPlan
import com.campusconnect.app.data.model.AdminLog
import com.campusconnect.app.data.model.AdminLog.Actions
import com.campusconnect.app.data.model.AdminStats
import com.campusconnect.app.data.model.AppNotification.Types
import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.model.EventDraft
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.data.model.ModerationAction
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.data.model.NoticeDraft
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.data.model.Registration
import com.campusconnect.app.data.model.Report
import com.campusconnect.app.data.model.ReportTarget
import com.campusconnect.app.data.model.Routes
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.model.UserCounts
import com.campusconnect.app.data.repository.AdminRepository
import com.campusconnect.app.data.repository.AdminRepository.TargetPreview
import com.campusconnect.app.data.repository.NotificationTexts
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * [AdminRepository] for the phone-only mode: the same decisions as Firestore, applied to the
 * JSON file in one [LocalStore.update] each (so every change and its log entry are atomic).
 */
class LocalAdminRepository(
    private val store: LocalStore,
    private val texts: NotificationTexts
) : AdminRepository {

    private fun adminUid(): String = store.sessionUid ?: throw IllegalStateException("Not signed in")

    override suspend fun stats(): AdminStats = store.read { data ->
        val now = System.currentTimeMillis()
        AdminStats(
            users = data.entries(LocalStore.USERS).size.toLong(),
            openReports = data.entries(LocalStore.REPORTS).count { it.second.optString("status") == Report.STATUS_OPEN }.toLong(),
            availableListings = data.entries(LocalStore.LISTINGS).count { it.second.optString("status") == Listing.STATUS_AVAILABLE }.toLong(),
            openLostFound = data.entries(LocalStore.LOST_FOUND).count { it.second.optString("status") == LostFoundPost.STATUS_OPEN }.toLong(),
            upcomingEvents = data.entries(LocalStore.EVENTS).count { it.second.optLong("startTime") >= now }.toLong()
        )
    }

    override suspend fun recentLogs(limit: Long): List<AdminLog> = allLogs().take(limit.toInt())

    override suspend fun getLogs(cursor: Any?, pageSize: Int): Page<AdminLog> = allLogs().page(cursor, pageSize)

    private suspend fun allLogs(): List<AdminLog> = store.read { data ->
        data.entries(ADMIN_LOGS).map { (id, json) ->
            AdminLog(
                id = id, adminUid = json.optString("adminUid"), adminName = json.optString("adminName"),
                action = json.optString("action"), targetType = json.optString("targetType"),
                targetId = json.optString("targetId"), note = json.optString("note"), createdAt = json.time("createdAt")
            )
        }
    }.sortedByDescending { it.createdAt }

    // ---------- Notices ----------

    override suspend fun saveNotice(id: String?, draft: NoticeDraft): String = store.update { data ->
        val noticeId = id ?: UUID.randomUUID().toString()
        val notices = data.section(LocalStore.NOTICES)
        val json = notices.optJSONObject(noticeId)
            ?: JSONObject().put("createdAt", System.currentTimeMillis()).put("postedBy", adminName(data))
        json.put("title", draft.title).put("body", draft.body).put("category", draft.category).put("pinned", draft.pinned)
        notices.put(noticeId, json)
        log(data, if (id == null) Actions.CREATE_NOTICE else Actions.EDIT_NOTICE, "notice", noticeId, draft.title)
        noticeId
    }

    override suspend fun setPinned(notice: Notice, pinned: Boolean) {
        store.update { data ->
            data.section(LocalStore.NOTICES).optJSONObject(notice.id)?.put("pinned", pinned)
            log(data, if (pinned) Actions.PIN_NOTICE else Actions.UNPIN_NOTICE, "notice", notice.id, notice.title)
        }
    }

    override suspend fun deleteNotice(notice: Notice) {
        store.update { data ->
            data.section(LocalStore.NOTICES).remove(notice.id)
            log(data, Actions.DELETE_NOTICE, "notice", notice.id, notice.title)
        }
    }

    // ---------- Events ----------

    override suspend fun getEvents(limit: Long): List<CampusEvent> = store.read { data ->
        data.entries(LocalStore.EVENTS).map { (id, json) -> json.toEvent(id) }
    }.sortedByDescending { it.startTime }.take(limit.toInt())

    override suspend fun saveEvent(id: String?, draft: EventDraft): Int = store.update { data ->
        val events = data.section(LocalStore.EVENTS)
        val eventId = id ?: UUID.randomUUID().toString()
        val existing = events.optJSONObject(eventId)
        val old = existing?.toEvent(eventId)
        if (old != null) require(draft.capacity >= old.registeredCount) { "Capacity below registrations" }
        val json = existing ?: JSONObject().put("registeredCount", 0).put("createdAt", System.currentTimeMillis())
        json.put("title", draft.title).put("description", draft.description).put("venue", draft.venue)
            .put("category", draft.category).put("organizer", draft.organizer).put("capacity", draft.capacity)
            .putTime("startTime", draft.startTime)
        events.put(eventId, json)
        val recipients = if (old != null && AdminRules.isSignificantChange(old, draft)) {
            registrants(data, eventId).take(AdminRules.MAX_EVENT_RECIPIENTS)
        } else {
            emptyList()
        }
        val text = texts.eventChanged(draft.title)
        recipients.forEach { uid ->
            LocalNotifications.add(data, adminUid(), uid, Types.EVENT_UPDATE, text.title, text.body, Routes.EVENT, mapOf(Routes.ARG_ID to eventId))
        }
        log(data, if (id == null) Actions.CREATE_EVENT else Actions.EDIT_EVENT, "event", eventId, draft.title)
        recipients.size
    }

    override suspend fun deleteEvent(event: CampusEvent): Int = store.update { data ->
        val recipients = registrants(data, event.id).take(AdminRules.MAX_EVENT_RECIPIENTS)
        val text = texts.eventCancelled(event.title)
        recipients.forEach { uid ->
            LocalNotifications.add(data, adminUid(), uid, Types.EVENT_UPDATE, text.title, text.body, "", emptyMap())
        }
        data.section(LocalStore.REGISTRATIONS).remove(event.id)
        data.section(LocalStore.EVENTS).remove(event.id)
        log(data, Actions.DELETE_EVENT, "event", event.id, event.title)
        recipients.size
    }

    override suspend fun getAttendees(eventId: String): List<Registration> = store.read { data ->
        data.optJSONObject(LocalStore.REGISTRATIONS)?.entries(eventId).orEmpty().map { (uid, json) ->
            Registration(uid = uid, name = json.optString("name"), studentId = json.optString("studentId"), registeredAt = json.time("registeredAt"))
        }
    }.sortedBy { it.registeredAt?.seconds ?: Long.MAX_VALUE }

    private fun registrants(data: JSONObject, eventId: String): List<String> =
        data.optJSONObject(LocalStore.REGISTRATIONS)?.optJSONObject(eventId)?.keys()?.asSequence()?.toList().orEmpty()

    // ---------- Reports ----------

    override suspend fun getReports(status: String?, type: String?, cursor: Any?, pageSize: Int): Page<Report> =
        store.read { data -> data.entries(LocalStore.REPORTS).map { (id, json) -> json.toReport(id) } }
            .filter { (status == null || it.status == status) && (type == null || it.targetType == type) }
            .sortedByDescending { it.createdAt }
            .page(cursor, pageSize)

    override suspend fun getReport(id: String): Report? = store.read { data ->
        data.optJSONObject(LocalStore.REPORTS)?.optJSONObject(id)?.toReport(id)
    }

    override suspend fun targetPreview(report: Report): TargetPreview? = store.read { data -> preview(data, report) }

    private fun preview(data: JSONObject, report: Report): TargetPreview? = when (ReportTarget.fromCode(report.targetType)) {
        ReportTarget.LISTING -> data.optJSONObject(LocalStore.LISTINGS)?.optJSONObject(report.targetId)
            ?.let { TargetPreview(it.optString("title"), it.optString("sellerName")) }
        ReportTarget.LOST_FOUND -> data.optJSONObject(LocalStore.LOST_FOUND)?.optJSONObject(report.targetId)
            ?.let { TargetPreview(it.optString("title"), it.optString("ownerName")) }
        ReportTarget.USER -> data.optJSONObject(LocalStore.USERS)?.optJSONObject(report.targetId)
            ?.let { TargetPreview(it.optString("name"), it.optString("department")) }
        ReportTarget.CHAT -> data.optJSONObject(LocalStore.USERS)?.optJSONObject(report.targetOwnerUid)
            ?.let { TargetPreview(it.optString("name"), it.optString("department")) }
        null -> null
    }

    override suspend fun handleReport(report: Report, action: ModerationAction, note: String) {
        val plan = ModerationPlan.of(report, action)
        val target = ReportTarget.fromCode(report.targetType)
        val cleanNote = note.trim().take(MAX_NOTE)
        store.update { data ->
            val subject = preview(data, report)?.title.orEmpty()
            val admin = adminUid()
            if (plan.removeContent) {
                // Photos and claims live inside the post here, so removing it removes them too.
                when (target) {
                    ReportTarget.LISTING -> data.section(LocalStore.LISTINGS).remove(report.targetId)
                    ReportTarget.LOST_FOUND -> data.section(LocalStore.LOST_FOUND).remove(report.targetId)
                    else -> Unit
                }
            }
            data.section(LocalStore.REPORTS).optJSONObject(report.id)
                ?.put("status", plan.status)?.put("action", action.code)?.put("handledBy", admin)
                ?.put("handledAt", System.currentTimeMillis())?.put("note", cleanNote)
            val owner = report.targetOwnerUid
            if (plan.suspendOwner && owner.isNotEmpty()) data.section(LocalStore.USERS).optJSONObject(owner)?.put("suspended", true)
            if (plan.warnOwner && owner.isNotEmpty()) {
                val text = when {
                    plan.suspendOwner -> texts.suspended(cleanNote)
                    plan.removeContent -> texts.contentRemoved(subject, cleanNote)
                    else -> texts.warned(subject, cleanNote)
                }
                val route = when {
                    plan.removeContent -> null
                    target == ReportTarget.LISTING -> Routes.LISTING
                    target == ReportTarget.LOST_FOUND -> Routes.LOST_FOUND
                    else -> null
                }
                LocalNotifications.add(
                    data, admin, owner, Types.WARNING, text.title, text.body,
                    route.orEmpty(), if (route != null) mapOf(Routes.ARG_ID to report.targetId) else emptyMap()
                )
            }
            if (report.reporterUid.isNotEmpty()) {
                val text = texts.reportHandled(action, subject)
                LocalNotifications.add(data, admin, report.reporterUid, Types.REPORT_RESOLVED, text.title, text.body, "", emptyMap())
            }
            log(data, logAction(action), report.targetType, report.targetId, cleanNote)
        }
    }

    // ---------- Users ----------

    override suspend fun getUsers(limit: Long): List<User> = store.read { data ->
        data.entries(LocalStore.USERS).map { (uid, json) -> json.toUser(uid) }
    }.sortedByDescending { it.createdAt }.take(limit.toInt())

    override suspend fun getUserCounts(uid: String): UserCounts = store.read { data ->
        UserCounts(
            listings = data.entries(LocalStore.LISTINGS).count { it.second.optString("sellerUid") == uid }.toLong(),
            reportsAgainst = data.entries(LocalStore.REPORTS).count { it.second.optString("targetOwnerUid") == uid }.toLong()
        )
    }

    override suspend fun setSuspended(user: User, suspended: Boolean, reason: String) {
        store.update { data ->
            val admin = adminUid()
            require(AdminRules.suspendBlock(admin, user) == null) { "Not allowed" }
            data.section(LocalStore.USERS).optJSONObject(user.uid)?.put("suspended", suspended)
            if (suspended) {
                val text = texts.suspended(reason.trim())
                LocalNotifications.add(data, admin, user.uid, Types.WARNING, text.title, text.body, "", emptyMap())
            }
            log(data, if (suspended) Actions.SUSPEND_USER else Actions.UNSUSPEND_USER, "user", user.uid, reason.trim())
        }
    }

    // ---------- Helpers ----------

    private fun adminName(data: JSONObject): String =
        data.optJSONObject(LocalStore.USERS)?.optJSONObject(adminUid())?.optString("name").orEmpty()

    private fun log(data: JSONObject, action: String, targetType: String, targetId: String, note: String) {
        data.section(ADMIN_LOGS).put(UUID.randomUUID().toString(), JSONObject()
            .put("adminUid", adminUid()).put("adminName", adminName(data)).put("action", action)
            .put("targetType", targetType).put("targetId", targetId).put("note", note.take(MAX_NOTE))
            .put("createdAt", System.currentTimeMillis()))
    }

    private fun JSONObject.toReport(id: String): Report {
        val evidence = optJSONArray("evidence") ?: JSONArray()
        return Report(
            id = id, targetType = optString("targetType"), targetId = optString("targetId"),
            targetOwnerUid = optString("targetOwnerUid"), reason = optString("reason"), details = optString("details"),
            reporterUid = optString("reporterUid"), status = optString("status", Report.STATUS_OPEN),
            createdAt = time("createdAt"), evidence = List(evidence.length()) { evidence.optString(it) },
            action = optString("action"), handledBy = optString("handledBy"), handledAt = time("handledAt"),
            note = optString("note")
        )
    }

    /** A position-based page (the phone-only cursor is the index of the next item). */
    private fun <T> List<T>.page(cursor: Any?, pageSize: Int): Page<T> {
        val start = cursor as? Int ?: 0
        val end = minOf(start + pageSize, size)
        return Page(subList(minOf(start, size), end), if (end < size) end else null)
    }

    private fun logAction(action: ModerationAction) = when (action) {
        ModerationAction.DISMISS -> Actions.DISMISS_REPORT
        ModerationAction.REMOVE_CONTENT -> Actions.REMOVE_CONTENT
        ModerationAction.WARN -> Actions.WARN_USER
        ModerationAction.SUSPEND -> Actions.SUSPEND_USER
    }

    private companion object {
        const val ADMIN_LOGS = "adminLogs"
        const val MAX_NOTE = 500
    }
}

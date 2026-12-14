package com.campusconnect.app.data.repository.firebase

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
import com.campusconnect.app.data.model.PublicProfile
import com.campusconnect.app.data.model.Registration
import com.campusconnect.app.data.model.Report
import com.campusconnect.app.data.model.ReportTarget
import com.campusconnect.app.data.model.Routes
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.model.UserCounts
import com.campusconnect.app.data.repository.AdminRepository
import com.campusconnect.app.data.repository.AdminRepository.TargetPreview
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.NotificationTexts
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.data.repository.firebase.NotificationWrites.addNotification
import com.campusconnect.app.util.Constants
import com.google.firebase.Timestamp
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.WriteBatch
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await

/**
 * [AdminRepository] on Firestore. Every change is one batch that also writes the adminLogs
 * entry and the notifications it causes; only deleting subcollections (photos, claims,
 * registrations) needs extra batches of at most [AdminRules.BATCH_SIZE] deletes, done first.
 */
class FirebaseAdminRepository(
    private val firestore: FirebaseFirestore,
    private val auth: AuthRepository,
    private val users: UserRepository,
    private val texts: NotificationTexts
) : AdminRepository {

    private val notices get() = firestore.collection(Constants.COLLECTION_NOTICES)
    private val events get() = firestore.collection(Constants.COLLECTION_EVENTS)
    private val reports get() = firestore.collection(Constants.COLLECTION_REPORTS)
    private val logs get() = firestore.collection(COLLECTION_ADMIN_LOGS)
    private val usersRef get() = firestore.collection(Constants.COLLECTION_USERS)

    private val adminUid: String get() = auth.currentUserId ?: throw IllegalStateException("Not signed in")

    /** The admin's name for log entries (read once). */
    private var adminName: String? = null

    private suspend fun name(): String =
        adminName ?: (users.getUser(adminUid)?.name ?: "").also { adminName = it }

    private suspend fun count(query: Query): Long = query.count().get(AggregateSource.SERVER).await().count

    override suspend fun stats(): AdminStats = coroutineScope {
        val usersCount = async { count(usersRef) }
        val openReports = async { count(reports.whereEqualTo(FIELD_STATUS, Report.STATUS_OPEN)) }
        val listings = async {
            count(firestore.collection(Constants.COLLECTION_LISTINGS).whereEqualTo(FIELD_STATUS, Listing.STATUS_AVAILABLE))
        }
        val lostFound = async {
            count(firestore.collection(Constants.COLLECTION_LOST_FOUND).whereEqualTo(FIELD_STATUS, LostFoundPost.STATUS_OPEN))
        }
        val upcoming = async { count(events.whereGreaterThanOrEqualTo(Constants.FIELD_START_TIME, Timestamp.now())) }
        AdminStats(usersCount.await(), openReports.await(), listings.await(), lostFound.await(), upcoming.await())
    }

    override suspend fun recentLogs(limit: Long): List<AdminLog> =
        logs.orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING).limit(limit)
            .get().await().toObjects(AdminLog::class.java)

    override suspend fun getLogs(cursor: Any?, pageSize: Int): Page<AdminLog> =
        page(logs.orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING), cursor, pageSize, AdminLog::class.java)

    // ---------- Notices ----------

    override suspend fun saveNotice(id: String?, draft: NoticeDraft): String {
        val ref = if (id == null) notices.document() else notices.document(id)
        val fields = mapOf(
            "title" to draft.title, "body" to draft.body, "category" to draft.category, Constants.FIELD_PINNED to draft.pinned
        )
        val batch = firestore.batch()
        if (id == null) {
            batch.set(ref, fields + mapOf(Constants.FIELD_CREATED_AT to FieldValue.serverTimestamp(), "postedBy" to name()))
        } else {
            batch.update(ref, fields)
        }
        batch.log(if (id == null) Actions.CREATE_NOTICE else Actions.EDIT_NOTICE, "notice", ref.id, draft.title)
        batch.commit().await()
        return ref.id
    }

    override suspend fun setPinned(notice: Notice, pinned: Boolean) {
        firestore.batch()
            .update(notices.document(notice.id), Constants.FIELD_PINNED, pinned)
            .log(if (pinned) Actions.PIN_NOTICE else Actions.UNPIN_NOTICE, "notice", notice.id, notice.title)
            .commit().await()
    }

    override suspend fun deleteNotice(notice: Notice) {
        firestore.batch()
            .delete(notices.document(notice.id))
            .log(Actions.DELETE_NOTICE, "notice", notice.id, notice.title)
            .commit().await()
    }

    // ---------- Events ----------

    override suspend fun getEvents(limit: Long): List<CampusEvent> =
        events.orderBy(Constants.FIELD_START_TIME, Query.Direction.DESCENDING).limit(limit)
            .get().await().toObjects(CampusEvent::class.java)

    override suspend fun saveEvent(id: String?, draft: EventDraft): Int {
        val fields = mapOf(
            "title" to draft.title, "description" to draft.description, "venue" to draft.venue,
            "category" to draft.category, "organizer" to draft.organizer,
            Constants.FIELD_START_TIME to draft.startTime, "capacity" to draft.capacity
        )
        if (id == null) {
            val ref = events.document()
            firestore.batch()
                .set(ref, fields + mapOf(Constants.FIELD_REGISTERED_COUNT to 0, Constants.FIELD_CREATED_AT to FieldValue.serverTimestamp()))
                .log(Actions.CREATE_EVENT, "event", ref.id, draft.title)
                .commit().await()
            return 0
        }
        val ref = events.document(id)
        val old = ref.get().await().toObject(CampusEvent::class.java) ?: throw NoSuchElementException("Event not found")
        require(draft.capacity >= old.registeredCount) { "Capacity below registrations" }
        val recipients = if (AdminRules.isSignificantChange(old, draft)) registrantIds(id, AdminRules.MAX_EVENT_RECIPIENTS.toLong()) else emptyList()
        val batch = firestore.batch().update(ref, fields)
        val text = texts.eventChanged(draft.title)
        recipients.forEach { uid ->
            batch.addNotification(firestore, adminUid, uid, Types.EVENT_UPDATE, text.title, text.body, Routes.EVENT, mapOf(Routes.ARG_ID to id))
        }
        batch.log(Actions.EDIT_EVENT, "event", id, draft.title).commit().await()
        return recipients.size
    }

    override suspend fun deleteEvent(event: CampusEvent): Int {
        val ref = events.document(event.id)
        val registrations = ref.collection(Constants.COLLECTION_REGISTRATIONS).get().await().documents
        val recipients = registrations.map { it.id }.take(AdminRules.MAX_EVENT_RECIPIENTS)
        val text = texts.eventCancelled(event.title)
        // 1) Tell the registrants (the event screen will be gone, so no route).
        val notify = firestore.batch()
        recipients.forEach { uid ->
            notify.addNotification(firestore, adminUid, uid, Types.EVENT_UPDATE, text.title, text.body, "", emptyMap())
        }
        notify.commit().await()
        // 2) Registrations, then the event itself with the log entry.
        deleteAll(registrations.map { it.reference })
        firestore.batch().delete(ref).log(Actions.DELETE_EVENT, "event", event.id, event.title).commit().await()
        return recipients.size
    }

    override suspend fun getAttendees(eventId: String): List<Registration> =
        events.document(eventId).collection(Constants.COLLECTION_REGISTRATIONS)
            .limit(AdminRepository.MAX_ATTENDEES).get().await()
            .toObjects(Registration::class.java)
            .sortedBy { it.registeredAt?.seconds ?: Long.MAX_VALUE }

    private suspend fun registrantIds(eventId: String, limit: Long): List<String> =
        events.document(eventId).collection(Constants.COLLECTION_REGISTRATIONS).limit(limit)
            .get().await().documents.map { it.id }

    // ---------- Reports ----------

    override suspend fun getReports(status: String?, type: String?, cursor: Any?, pageSize: Int): Page<Report> {
        var query: Query = reports
        if (status != null) query = query.whereEqualTo(FIELD_STATUS, status)
        if (type != null) query = query.whereEqualTo("targetType", type)
        return page(query.orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING), cursor, pageSize, Report::class.java)
    }

    override suspend fun getReport(id: String): Report? = reports.document(id).get().await().toObject(Report::class.java)

    override suspend fun targetPreview(report: Report): TargetPreview? = when (ReportTarget.fromCode(report.targetType)) {
        ReportTarget.LISTING -> firestore.collection(Constants.COLLECTION_LISTINGS).document(report.targetId).get().await()
            .toObject(Listing::class.java)?.let { TargetPreview(it.title, it.sellerName) }
        ReportTarget.LOST_FOUND -> firestore.collection(Constants.COLLECTION_LOST_FOUND).document(report.targetId).get().await()
            .toObject(LostFoundPost::class.java)?.let { TargetPreview(it.title, it.ownerName) }
        ReportTarget.USER -> users.getUser(report.targetId)?.let { TargetPreview(it.name, it.department) }
        // Admins cannot read chats: the preview is the other person; the evidence is in the report.
        ReportTarget.CHAT -> firestore.collection(Constants.COLLECTION_PUBLIC_PROFILES).document(report.targetOwnerUid).get().await()
            .toObject(PublicProfile::class.java)?.let { TargetPreview(it.name, it.department) }
        null -> null
    }

    override suspend fun handleReport(report: Report, action: ModerationAction, note: String) {
        val plan = ModerationPlan.of(report, action)
        val target = ReportTarget.fromCode(report.targetType)
        val subject = targetPreview(report)?.title.orEmpty()
        val cleanNote = note.trim().take(MAX_NOTE)

        // Removing content: photos and claims first (extra batches), the post itself below.
        var contentRef: DocumentReference? = null
        if (plan.removeContent) {
            contentRef = when (target) {
                ReportTarget.LISTING -> firestore.collection(Constants.COLLECTION_LISTINGS).document(report.targetId)
                ReportTarget.LOST_FOUND -> firestore.collection(Constants.COLLECTION_LOST_FOUND).document(report.targetId)
                else -> null
            }
            contentRef?.let { deleteChildren(it, target) }
        }

        val batch = firestore.batch()
        contentRef?.let { batch.delete(it) }
        batch.update(
            reports.document(report.id), mapOf(
                FIELD_STATUS to plan.status, "action" to action.code, "handledBy" to adminUid,
                "handledAt" to FieldValue.serverTimestamp(), "note" to cleanNote
            )
        )
        val owner = report.targetOwnerUid
        if (plan.suspendOwner && owner.isNotEmpty()) batch.update(usersRef.document(owner), "suspended", true)
        if (plan.warnOwner && owner.isNotEmpty()) {
            val text = when {
                plan.suspendOwner -> texts.suspended(cleanNote)
                plan.removeContent -> texts.contentRemoved(subject, cleanNote)
                else -> texts.warned(subject, cleanNote)
            }
            // The warning opens the item while it still exists.
            val route = if (!plan.removeContent) routeOf(target, report.targetId) else null
            batch.addNotification(
                firestore, adminUid, owner, Types.WARNING, text.title, text.body,
                route?.first.orEmpty(), route?.second.orEmpty()
            )
        }
        if (plan.notifyReporter && report.reporterUid.isNotEmpty()) {
            val text = texts.reportHandled(action, subject)
            batch.addNotification(firestore, adminUid, report.reporterUid, Types.REPORT_RESOLVED, text.title, text.body, "", emptyMap())
        }
        batch.log(logAction(action), report.targetType, report.targetId, cleanNote)
        batch.commit().await()
    }

    /** Deletes the subcollections of a listing (photos) or a Lost & Found post (photos, claims). */
    private suspend fun deleteChildren(parent: DocumentReference, target: ReportTarget?) {
        val children = if (target == ReportTarget.LOST_FOUND) {
            listOf(Constants.COLLECTION_PHOTOS, Constants.COLLECTION_CLAIMS)
        } else {
            listOf(Constants.COLLECTION_PHOTOS)
        }
        deleteAll(children.flatMap { parent.collection(it).get().await().documents.map(DocumentSnapshot::getReference) })
    }

    private suspend fun deleteAll(refs: List<DocumentReference>) {
        AdminRules.batches(refs).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().await()
        }
    }

    // ---------- Users ----------

    override suspend fun getUsers(limit: Long): List<User> =
        usersRef.orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING).limit(limit)
            .get().await().toObjects(User::class.java)

    override suspend fun getUserCounts(uid: String): UserCounts = coroutineScope {
        val listings = async { count(firestore.collection(Constants.COLLECTION_LISTINGS).whereEqualTo("sellerUid", uid)) }
        val reported = async { count(reports.whereEqualTo("targetOwnerUid", uid)) }
        UserCounts(listings.await(), reported.await())
    }

    override suspend fun setSuspended(user: User, suspended: Boolean, reason: String) {
        require(AdminRules.suspendBlock(adminUid, user) == null) { "Not allowed" }
        val batch = firestore.batch().update(usersRef.document(user.uid), "suspended", suspended)
        if (suspended) {
            val text = texts.suspended(reason.trim())
            batch.addNotification(firestore, adminUid, user.uid, Types.WARNING, text.title, text.body, "", emptyMap())
        }
        batch.log(if (suspended) Actions.SUSPEND_USER else Actions.UNSUSPEND_USER, "user", user.uid, reason.trim().take(MAX_NOTE))
            .commit().await()
    }

    // ---------- Helpers ----------

    /** Adds the adminLogs entry for this change to the batch. */
    private suspend fun WriteBatch.log(action: String, targetType: String, targetId: String, note: String): WriteBatch =
        set(
            logs.document(), mapOf(
                "adminUid" to adminUid, "adminName" to name(), "action" to action, "targetType" to targetType,
                "targetId" to targetId, "note" to note.take(MAX_NOTE), Constants.FIELD_CREATED_AT to FieldValue.serverTimestamp()
            )
        )

    /** One page of [query]; the cursor is the last document of the previous page. */
    private suspend fun <T : Any> page(query: Query, cursor: Any?, pageSize: Int, type: Class<T>): Page<T> {
        val paged = if (cursor is DocumentSnapshot) query.startAfter(cursor) else query
        val snapshot = paged.limit(pageSize.toLong()).get().await()
        val next = if (snapshot.size() == pageSize) snapshot.documents.last() else null
        return Page(snapshot.toObjects(type), next)
    }

    private fun routeOf(target: ReportTarget?, id: String): Pair<String, Map<String, String>>? = when (target) {
        ReportTarget.LISTING -> Routes.LISTING to mapOf(Routes.ARG_ID to id)
        ReportTarget.LOST_FOUND -> Routes.LOST_FOUND to mapOf(Routes.ARG_ID to id)
        else -> null
    }

    private fun logAction(action: ModerationAction) = when (action) {
        ModerationAction.DISMISS -> Actions.DISMISS_REPORT
        ModerationAction.REMOVE_CONTENT -> Actions.REMOVE_CONTENT
        ModerationAction.WARN -> Actions.WARN_USER
        ModerationAction.SUSPEND -> Actions.SUSPEND_USER
    }

    private companion object {
        const val COLLECTION_ADMIN_LOGS = "adminLogs"
        const val FIELD_STATUS = "status"
        const val MAX_NOTE = 500
    }
}

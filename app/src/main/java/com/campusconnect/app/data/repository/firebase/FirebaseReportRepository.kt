package com.campusconnect.app.data.repository.firebase

import com.campusconnect.app.data.model.Report
import com.campusconnect.app.data.model.ReportReason
import com.campusconnect.app.data.model.ReportTarget
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.ReportRepository
import com.campusconnect.app.util.Constants
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/** [ReportRepository] backed by the Firestore "reports" collection. */
class FirebaseReportRepository(
    private val firestore: FirebaseFirestore,
    private val authRepository: AuthRepository
) : ReportRepository {

    /**
     * Uses a transaction: read reports/{reporter}_{type}_{target}; create it only if it does
     * not exist yet. (The rules allow each user to read the ids that start with their uid.)
     */
    override suspend fun submit(
        target: ReportTarget,
        targetId: String,
        targetOwnerUid: String,
        reason: ReportReason,
        details: String,
        evidence: List<String>
    ): Boolean {
        val reporterUid = authRepository.currentUserId ?: throw IllegalStateException("Not signed in")
        val ref = firestore.collection(Constants.COLLECTION_REPORTS)
            .document(Report.idFor(reporterUid, target, targetId))
        // A map, not the Report class: the rules accept exactly these fields on create
        // (the admin-only fields such as handledBy are added later by an admin).
        val report = buildMap<String, Any> {
            put("targetType", target.code)
            put("targetId", targetId)
            put("targetOwnerUid", targetOwnerUid)
            put("reason", reason.code)
            put("details", details.trim().take(Report.MAX_DETAILS_LENGTH))
            put("reporterUid", reporterUid)
            put("status", Report.STATUS_OPEN)
            put("createdAt", FieldValue.serverTimestamp())
            if (evidence.isNotEmpty()) put("evidence", evidence.take(Report.MAX_EVIDENCE))
        }
        return firestore.runTransaction { tx ->
            if (tx.get(ref).exists()) {
                false
            } else {
                tx.set(ref, report)
                true
            }
        }.await()
    }
}

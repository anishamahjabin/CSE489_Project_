package com.campusconnect.app.data.repository.firebase

import com.campusconnect.app.data.model.Report
import com.campusconnect.app.data.model.ReportReason
import com.campusconnect.app.data.model.ReportTarget
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.ReportRepository
import com.campusconnect.app.util.Constants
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
        details: String
    ): Boolean {
        val reporterUid = authRepository.currentUserId ?: throw IllegalStateException("Not signed in")
        val ref = firestore.collection(Constants.COLLECTION_REPORTS)
            .document(Report.idFor(reporterUid, target, targetId))
        val report = Report(
            targetType = target.code,
            targetId = targetId,
            targetOwnerUid = targetOwnerUid,
            reason = reason.code,
            details = details.trim().take(Report.MAX_DETAILS_LENGTH),
            reporterUid = reporterUid
        )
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

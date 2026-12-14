package com.campusconnect.app.data.repository.local

import com.campusconnect.app.data.model.Report
import com.campusconnect.app.data.model.ReportReason
import com.campusconnect.app.data.model.ReportTarget
import com.campusconnect.app.data.repository.ReportRepository
import org.json.JSONArray
import org.json.JSONObject

/** Phone-only [ReportRepository]: reports are kept in [LocalStore] for the local admin account. */
class LocalReportRepository(private val store: LocalStore) : ReportRepository {

    override suspend fun submit(
        target: ReportTarget,
        targetId: String,
        targetOwnerUid: String,
        reason: ReportReason,
        details: String,
        evidence: List<String>
    ): Boolean {
        val reporterUid = store.sessionUid ?: throw IllegalStateException("Not signed in")
        val id = Report.idFor(reporterUid, target, targetId)
        return store.update { data ->
            val reports = data.section(LocalStore.REPORTS)
            if (reports.has(id)) return@update false
            reports.put(id, JSONObject()
                .put("targetType", target.code)
                .put("targetId", targetId)
                .put("targetOwnerUid", targetOwnerUid)
                .put("reason", reason.code)
                .put("details", details.trim().take(Report.MAX_DETAILS_LENGTH))
                .put("reporterUid", reporterUid)
                .put("status", Report.STATUS_OPEN)
                .put("createdAt", System.currentTimeMillis())
                .put("evidence", JSONArray(evidence.take(Report.MAX_EVIDENCE))))
            true
        }
    }
}

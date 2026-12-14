package com.campusconnect.app.data.repository

import com.campusconnect.app.data.model.ReportReason
import com.campusconnect.app.data.model.ReportTarget

/** Sends reports to the admins (reports collection). */
interface ReportRepository {

    /**
     * Reports [targetId] (owned by [targetOwnerUid]) for [reason], with optional [details] and, for a
     * chat, the last messages as [evidence] (see util/ChatEvidence).
     * @return true if the report was created; false if the signed-in user had already
     *         reported this target (each user can report a target once).
     */
    suspend fun submit(
        target: ReportTarget,
        targetId: String,
        targetOwnerUid: String,
        reason: ReportReason,
        details: String,
        evidence: List<String> = emptyList()
    ): Boolean
}

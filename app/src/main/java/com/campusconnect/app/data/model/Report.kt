package com.campusconnect.app.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

/**
 * A report sent to the admins, stored at reports/{reporterUid}_{targetType}_{targetId}.
 * The id is built from the reporter and the target, so one student can report the same
 * thing only once (see [Report.idFor]).
 */
data class Report(
    @DocumentId val id: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val targetOwnerUid: String = "",
    val reason: String = "",
    val details: String = "",
    val reporterUid: String = "",
    val status: String = STATUS_OPEN,
    @ServerTimestamp val createdAt: Timestamp? = null,
    /** Chat reports only: the last text messages, copied by the reporter's app (admins cannot read chats). */
    val evidence: List<String> = emptyList(),
    /** Set by the admin who handled it: [ModerationAction.code], who, when and an optional note. */
    val action: String = "",
    val handledBy: String = "",
    val handledAt: Timestamp? = null,
    val note: String = ""
) {
    companion object {
        const val STATUS_OPEN = "open"
        const val STATUS_DISMISSED = "dismissed"
        const val STATUS_RESOLVED = "resolved"
        const val MAX_EVIDENCE = 20
        const val MAX_DETAILS_LENGTH = 500

        /** Deterministic document id: one report per reporter and target. */
        fun idFor(reporterUid: String, target: ReportTarget, targetId: String) =
            "${reporterUid}_${target.code}_$targetId"
    }
}

/** What is being reported. [code] is the value stored in Firestore. */
enum class ReportTarget(val code: String) {
    LISTING("listing"),
    LOST_FOUND("lostFound"),
    USER("user"),
    CHAT("chat");

    companion object {
        fun fromCode(code: String?): ReportTarget? = entries.firstOrNull { it.code == code }
    }
}

/** Why it is being reported. [code] is the value stored in Firestore. */
enum class ReportReason(val code: String) {
    SPAM("spam"),
    SCAM("scam"),
    PROHIBITED("prohibited"),
    OFFENSIVE("offensive"),
    OTHER("other");

    companion object {
        fun fromCode(code: String?): ReportReason? = entries.firstOrNull { it.code == code }
    }
}

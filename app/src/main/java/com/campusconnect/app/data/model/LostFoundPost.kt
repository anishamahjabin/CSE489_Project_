package com.campusconnect.app.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

/**
 * A Lost & Found post, stored at lostFound/{id}.
 * Full photos live in lostFound/{id}/photos/{0..2}; claims in lostFound/{id}/claims/{claimantUid}.
 *
 * - [type]: [TYPE_LOST] (I lost this) or [TYPE_FOUND] (I found this).
 * - [status]: [STATUS_OPEN] → [STATUS_CLAIM_PENDING] (someone said "This is mine") → [STATUS_RETURNED].
 * - [proofQuestion]: found posts only; a claimant must answer it (e.g. "What is inside?").
 * - [eventDate]: when the item was lost or found.
 */
data class LostFoundPost(
    @DocumentId val id: String = "",
    val type: String = TYPE_LOST,
    val title: String = "",
    val description: String = "",
    val category: String = "",
    val locationName: String = "",
    val eventDate: Timestamp? = null,
    val ownerUid: String = "",
    val ownerName: String = "",
    val status: String = STATUS_OPEN,
    val proofQuestion: String = "",
    val thumbBase64: String = "",
    val photoCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isFound: Boolean get() = type == TYPE_FOUND
    val isReturned: Boolean get() = status == STATUS_RETURNED

    companion object {
        const val TYPE_LOST = "lost"
        const val TYPE_FOUND = "found"
        const val STATUS_OPEN = "open"
        const val STATUS_CLAIM_PENDING = "claim_pending"
        const val STATUS_RETURNED = "returned"
    }
}

/**
 * "This is mine": a claim on a found post, stored at lostFound/{postId}/claims/{claimantUid}.
 * Only the post owner and the claimant can read it (security rules).
 */
data class Claim(
    val claimantUid: String = "",
    val claimantName: String = "",
    val answer: String = "",
    val status: String = STATUS_PENDING,
    @ServerTimestamp val createdAt: Timestamp? = null,
    val decidedAt: Timestamp? = null
) {
    companion object {
        const val STATUS_PENDING = "pending"
        const val STATUS_APPROVED = "approved"
        const val STATUS_REJECTED = "rejected"
    }
}

/** The fields a student fills in on the create / edit screen. */
data class LostFoundDraft(
    val type: String,
    val title: String,
    val description: String,
    val category: String,
    val locationName: String,
    val eventDate: Timestamp,
    val proofQuestion: String
)

/** List filters. Null = any. */
data class LostFoundFilter(
    val type: String = LostFoundPost.TYPE_LOST,
    val category: String? = null,
    val locationName: String? = null
)

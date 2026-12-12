package com.campusconnect.app.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

/**
 * One item in a user's notification inbox, stored at notifications/{uid}/items/{id}.
 *
 * [route] + [args] say which screen to open when it is tapped (see ui/RouteResolver.kt).
 * [title] and [body] are written by the sender's app; [type] and [args] carry the same
 * facts in a structured way so the receiving app can format its own text later.
 */
data class AppNotification(
    @DocumentId val id: String = "",
    val type: String = "",
    val title: String = "",
    val body: String = "",
    val route: String = "",
    val args: Map<String, String> = emptyMap(),
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    val fromUid: String = ""
) {
    /** Values of [type]. */
    object Types {
        const val MESSAGE = "message"
        const val CLAIM_RECEIVED = "claim_received"
        const val CLAIM_APPROVED = "claim_approved"
        const val CLAIM_REJECTED = "claim_rejected"
        const val LISTING_SOLD = "listing_sold"
        const val RATING_RECEIVED = "rating_received"
    }

    companion object {
        const val MAX_TITLE_LENGTH = 120
        const val MAX_BODY_LENGTH = 500
    }
}

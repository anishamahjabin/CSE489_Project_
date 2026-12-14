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
    /**
     * Values of [type]. Students may send only [MESSAGE], [CLAIM] and [RATING] (security rules);
     * the other types come from admins.
     */
    object Types {
        /** A chat message or a meetup answer. */
        const val MESSAGE = "message"
        /** A claim was made on my found post, or my claim was approved or rejected. */
        const val CLAIM = "claim"
        /** I bought something and can rate the seller, or someone rated me. */
        const val RATING = "rating"
        /** An event I registered for was changed or cancelled (admin). */
        const val EVENT_UPDATE = "event_update"
        /** An admin warned me about content I posted. */
        const val WARNING = "warning"
        /** An admin handled a report I sent. */
        const val REPORT_RESOLVED = "report_resolved"

        /** The types any student may create in another user's inbox. */
        val STUDENT_TYPES = setOf(MESSAGE, CLAIM, RATING)
    }

    companion object {
        const val MAX_TITLE_LENGTH = 120
        const val MAX_BODY_LENGTH = 500
    }
}

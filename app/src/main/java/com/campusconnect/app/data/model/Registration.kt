package com.campusconnect.app.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

/**
 * A student's registration for an event, stored at events/{eventId}/registrations/{uid}.
 * Using the uid as the document id means a student can register at most once.
 */
data class Registration(
    val uid: String = "",
    val name: String = "",
    val studentId: String = "",
    @ServerTimestamp val registeredAt: Timestamp? = null // set by the server when written
)

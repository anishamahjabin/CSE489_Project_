package com.campusconnect.app.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

/**
 * What other students may see about a user, stored at publicProfiles/{uid}.
 *
 * Firestore rules cannot hide single fields of a document, so the private fields
 * (email, student ID, role, suspended) stay in users/{uid} and these public ones are kept here.
 * Never put contact details (email, phone) in this class.
 *
 * - [verified]: true only if the account's email is verified (the rules check the sign-in token).
 * - [ratingSum] / [ratingCount]: changed only by a buyer's rating transaction (see the rules).
 * - [lastRatingId]: the rating document written in that same transaction (lets the rules check it).
 */
data class PublicProfile(
    @DocumentId val uid: String = "",
    val name: String = "",
    val department: String = "",
    val verified: Boolean = false,
    val ratingSum: Long = 0,
    val ratingCount: Long = 0,
    val lastRatingId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

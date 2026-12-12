package com.campusconnect.app.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

/**
 * The PRIVATE part of a student profile, stored at users/{uid}: readable only by the student
 * and by admins. The fields other students may see live in [PublicProfile].
 * Default values give Firestore the empty constructor it needs to build the object.
 */
data class User(
    @DocumentId val uid: String = "",       // filled from the document id, never written as a field
    val name: String = "",
    val studentId: String = "",
    val department: String = "",
    val email: String = "",
    val role: String = "student",
    val suspended: Boolean = false,         // set by admins only (security rules)
    @ServerTimestamp val createdAt: Timestamp? = null  // null = "let the server set the time"
)

package com.campusconnect.app.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

/**
 * A student profile stored at users/{uid}.
 * Default values give Firestore the empty constructor it needs to build the object.
 */
data class User(
    @DocumentId val uid: String = "",       // filled from the document id, never written as a field
    val name: String = "",
    val studentId: String = "",
    val department: String = "",
    val email: String = "",
    val role: String = "student",
    @ServerTimestamp val createdAt: Timestamp? = null  // null = "let the server set the time"
)

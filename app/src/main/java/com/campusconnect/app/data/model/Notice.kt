package com.campusconnect.app.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

/** A campus notice stored at notices/{id}. Students can only read notices. */
data class Notice(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "",        // "Academic" | "Administrative" | "Club" | "General"
    val pinned: Boolean = false,      // pinned notices are shown at the top
    val createdAt: Timestamp? = null,
    val postedBy: String = ""
)

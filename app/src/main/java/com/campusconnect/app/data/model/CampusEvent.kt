package com.campusconnect.app.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude

/**
 * A campus event stored at events/{id}.
 * (Named CampusEvent to avoid confusion with Android's own "Event" classes.)
 */
data class CampusEvent(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val venue: String = "",
    val category: String = "",
    val organizer: String = "",
    val startTime: Timestamp? = null,
    val capacity: Int = 0,
    val registeredCount: Int = 0,
    val createdAt: Timestamp? = null
) {
    /** Seats still free. @Exclude = calculated in the app, never stored in Firestore. */
    @get:Exclude
    val seatsLeft: Int
        get() = (capacity - registeredCount).coerceAtLeast(0)

    @get:Exclude
    val isFull: Boolean
        get() = registeredCount >= capacity
}

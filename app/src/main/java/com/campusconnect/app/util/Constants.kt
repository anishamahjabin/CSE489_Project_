package com.campusconnect.app.util

/**
 * App-wide constants. Pure Kotlin (no Android imports) so unit tests can use them.
 */
object Constants {

    /**
     * Only emails ending in "@<this domain>" may register, e.g. "university.edu".
     * Leave EMPTY ("") to accept any valid email address.
     */
    const val ALLOWED_EMAIL_DOMAIN = ""

    // Firestore collection and field names, kept in one place to avoid typos.
    const val COLLECTION_USERS = "users"
    const val COLLECTION_NOTICES = "notices"
    const val COLLECTION_EVENTS = "events"
    const val COLLECTION_REGISTRATIONS = "registrations"

    const val FIELD_CREATED_AT = "createdAt"
    const val FIELD_START_TIME = "startTime"
    const val FIELD_PINNED = "pinned"
    const val FIELD_REGISTERED_COUNT = "registeredCount"
    const val FIELD_NAME = "name"
    const val FIELD_DEPARTMENT = "department"

    const val ROLE_STUDENT = "student"
    const val ROLE_ADMIN = "admin"

    /** Category values stored in Firestore for notices (also used as filter chip labels). */
    val NOTICE_CATEGORIES = listOf("Academic", "Administrative", "Club", "General")

    /** Category values stored in Firestore for events (also used as filter chip labels). */
    val EVENT_CATEGORIES = listOf("Academic", "Club", "Sports", "Cultural", "Career")
}

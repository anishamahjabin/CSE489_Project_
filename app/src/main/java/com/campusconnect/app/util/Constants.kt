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
    const val COLLECTION_PUBLIC_PROFILES = "publicProfiles"
    const val COLLECTION_LOST_FOUND = "lostFound"
    const val COLLECTION_LISTINGS = "listings"
    const val COLLECTION_CHATS = "chats"
    const val COLLECTION_MESSAGES = "messages"
    const val COLLECTION_NOTIFICATIONS = "notifications"
    const val COLLECTION_ITEMS = "items"
    const val COLLECTION_REPORTS = "reports"
    const val COLLECTION_FAVORITES = "favorites"
    const val COLLECTION_RATINGS = "ratings"
    const val COLLECTION_PHOTOS = "photos"
    const val COLLECTION_CLAIMS = "claims"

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

    /** Public places on campus: where items were lost/found and where buyers and sellers meet. */
    val CAMPUS_LOCATIONS = listOf("Library", "Cafeteria", "Main Gate", "Reception Lobby", "Auditorium", "Study Area")

    /** Category values stored for Lost & Found posts (also used as chip labels). */
    val LOST_FOUND_CATEGORIES =
        listOf("Wallet", "ID Card", "Phone", "Keys", "Bag", "Books", "Electronics", "Clothing", "Other")

    /** Category values stored for Marketplace listings (also used as chip labels). */
    val LISTING_CATEGORIES = listOf("Books", "Electronics", "Furniture", "Clothing", "Stationery", "Other")

    /**
     * When true, students whose email is not verified see a "verify your email" banner and
     * cannot post. Set at build time (-PrequireVerifiedEmail=true); off by default because
     * sign-up has no email verification step (see README "Decisions").
     */
    val REQUIRE_VERIFIED_EMAIL_TO_POST: Boolean get() = com.campusconnect.app.BuildConfig.REQUIRE_VERIFIED_EMAIL_TO_POST
}

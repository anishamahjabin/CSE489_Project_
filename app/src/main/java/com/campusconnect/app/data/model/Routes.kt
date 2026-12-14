package com.campusconnect.app.data.model

/**
 * Screen addresses that can be stored as plain text (in notification documents, and later in
 * notification taps): a route name plus string arguments, e.g. route "notice", args {id: "n1"}.
 * Pure Kotlin; ui/RouteResolver.kt turns a route into a screen.
 */
object Routes {
    const val NOTICE = "notice"
    const val EVENT = "event"
    const val PROFILE = "profile"
    const val LOST_FOUND = "lostFound"
    const val LISTING = "listing"
    const val CHAT = "chat"

    /** The id of the thing to open (notice id, event id, user id, ...). */
    const val ARG_ID = "id"
}

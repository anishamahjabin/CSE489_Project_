package com.campusconnect.app.ui

/**
 * Screen addresses that can be stored as plain text (in notification documents, and later in
 * notification taps): a route name plus string arguments, e.g. route "notice", args {id: "n1"}.
 * Pure Kotlin so it is unit-tested (RouteResolverTest); [Router.open] does the navigating.
 */
object Routes {
    const val NOTICE = "notice"
    const val EVENT = "event"
    const val PROFILE = "profile"

    /** The id of the thing to open (notice id, event id, user id, ...). */
    const val ARG_ID = "id"
}

/** A screen the app can open, resolved from a route. */
sealed interface Destination {
    data class Notice(val id: String) : Destination
    data class Event(val id: String) : Destination
    data class PublicProfile(val uid: String) : Destination
}

object RouteResolver {

    /** Returns the screen for [route] + [args], or null if the route is unknown or an argument is missing. */
    fun resolve(route: String?, args: Map<String, String>): Destination? {
        val id = args[Routes.ARG_ID]?.trim()?.takeIf { it.isNotEmpty() }
        return when (route) {
            Routes.NOTICE -> id?.let { Destination.Notice(it) }
            Routes.EVENT -> id?.let { Destination.Event(it) }
            Routes.PROFILE -> id?.let { Destination.PublicProfile(it) }
            else -> null
        }
    }
}

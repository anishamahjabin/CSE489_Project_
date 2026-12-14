package com.campusconnect.app.ui

import com.campusconnect.app.data.model.Routes

/** A screen the app can open, resolved from a route. */
sealed interface Destination {
    data class Notice(val id: String) : Destination
    data class Event(val id: String) : Destination
    data class PublicProfile(val uid: String) : Destination
    data class LostFound(val id: String) : Destination
    data class Listing(val id: String) : Destination
    data class Chat(val id: String) : Destination
}

/**
 * Turns a stored route ([Routes] name + string arguments) into a screen.
 * Pure Kotlin so it is unit-tested (RouteResolverTest); [Router.open] does the navigating.
 */
object RouteResolver {

    /** Returns the screen for [route] + [args], or null if the route is unknown or an argument is missing. */
    fun resolve(route: String?, args: Map<String, String>): Destination? {
        val id = args[Routes.ARG_ID]?.trim()?.takeIf { it.isNotEmpty() }
        return when (route) {
            Routes.NOTICE -> id?.let { Destination.Notice(it) }
            Routes.EVENT -> id?.let { Destination.Event(it) }
            Routes.PROFILE -> id?.let { Destination.PublicProfile(it) }
            Routes.LOST_FOUND -> id?.let { Destination.LostFound(it) }
            Routes.LISTING -> id?.let { Destination.Listing(it) }
            Routes.CHAT -> id?.let { Destination.Chat(it) }
            else -> null
        }
    }
}

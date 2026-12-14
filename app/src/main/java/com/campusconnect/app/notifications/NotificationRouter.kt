package com.campusconnect.app.notifications

import androidx.annotation.IdRes
import com.campusconnect.app.R
import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.model.Routes
import com.campusconnect.app.ui.Destination
import com.campusconnect.app.ui.RouteResolver

/**
 * Where a notification leads. A system notification carries its route as plain strings in
 * the Intent ([toExtras]); MainActivity reads them back ([fromExtras]) and opens the screen
 * on top of the right bottom-bar tab ([tabFor]), so Back returns to a sensible place.
 * Pure Kotlin (NotificationRouterTest).
 */
object NotificationRouter {

    /** Every extra this class writes starts with this. */
    const val EXTRA_PREFIX = "notification."
    const val EXTRA_ROUTE = EXTRA_PREFIX + "route"
    private const val ARG_PREFIX = EXTRA_PREFIX + "arg."

    /** The screen [item] opens, or null when it has no (valid) route, e.g. a plain warning. */
    fun destinationFor(item: AppNotification): Destination? = RouteResolver.resolve(item.route, item.args)

    /** Flattens a route into Intent extras (all strings, so they survive process death). */
    fun toExtras(route: String, args: Map<String, String>): Map<String, String> =
        args.mapKeys { ARG_PREFIX + it.key } + (EXTRA_ROUTE to route)

    /** Reads a route back from Intent extras; null if the Intent did not come from a notification. */
    fun fromExtras(extras: Map<String, String>): Pair<String, Map<String, String>>? {
        val route = extras[EXTRA_ROUTE]?.takeIf { it.isNotBlank() } ?: return null
        val args = extras.filterKeys { it.startsWith(ARG_PREFIX) }.mapKeys { it.key.removePrefix(ARG_PREFIX) }
        return route to args
    }

    /** Route of a notice (announcements and FCM pushes). */
    fun noticeRoute(noticeId: String): Pair<String, Map<String, String>> = Routes.NOTICE to mapOf(Routes.ARG_ID to noticeId)

    /** Route of an event (reminders and event changes). */
    fun eventRoute(eventId: String): Pair<String, Map<String, String>> = Routes.EVENT to mapOf(Routes.ARG_ID to eventId)

    /** The bottom-bar tab under [destination]: chats sit on Inbox, listings on Market, and so on. */
    @IdRes
    fun tabFor(destination: Destination): Int = when (destination) {
        is Destination.Chat -> R.id.inbox_graph
        is Destination.Listing -> R.id.market_graph
        is Destination.LostFound -> R.id.lost_found_graph
        is Destination.PublicProfile -> R.id.profile_graph
        is Destination.Notice, is Destination.Event -> R.id.home_graph
    }
}

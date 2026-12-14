package com.campusconnect.app.ui

import android.os.Bundle
import android.view.View
import androidx.annotation.IdRes
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.navigation.NavController
import androidx.navigation.fragment.FragmentNavigatorExtras
import androidx.navigation.fragment.findNavController
import com.campusconnect.app.R
import com.campusconnect.app.data.model.SearchScope
import com.campusconnect.app.ui.common.prepareListExit
import com.campusconnect.app.util.animationsEnabled

/**
 * One place that knows how to open each screen, so fragments never build
 * navigation bundles by hand (and argument names cannot drift apart).
 *
 * Detail screens live at the root of main_nav_graph and are opened by destination id,
 * so any tab (Home, Campus, Search, Inbox) can open them.
 */
object Router {

    const val ARG_NOTICE_ID = "noticeId"
    const val ARG_EVENT_ID = "eventId"
    const val ARG_CAMPUS_TAB = "initialTab"
    const val ARG_USER_ID = "uid"
    const val ARG_POST_ID = "postId"
    const val ARG_LOST_FOUND_TYPE = "lostFoundType"
    const val ARG_LISTING_ID = "listingId"
    const val ARG_COLLECTION = "collection"
    const val ARG_CHAT_ID = "chatId"
    const val ARG_CONTEXT_TYPE = "contextType"
    const val ARG_CONTEXT_ID = "contextId"
    const val ARG_SEARCH_SCOPE = "scope"
    const val ARG_REPORT_ID = "reportId"

    /** Values of [ARG_COLLECTION]. */
    const val COLLECTION_MINE = "mine"
    const val COLLECTION_SAVED = "saved"

    const val CAMPUS_TAB_NOTICES = 0
    const val CAMPUS_TAB_EVENTS = 1

    /** Opens a notice. [card] (optional) is the list card that "grows" into the detail screen. */
    fun openNotice(from: Fragment, noticeId: String, card: View? = null) =
        navigate(from, R.id.noticeDetailFragment, bundleOf(ARG_NOTICE_ID to noticeId), card)

    /** Opens an event. [card] (optional) is the list card that "grows" into the detail screen. */
    fun openEvent(from: Fragment, eventId: String, card: View? = null) =
        navigate(from, R.id.eventDetailFragment, bundleOf(ARG_EVENT_ID to eventId), card)

    /** Opens the Campus screen (Notices | Events tabs) on the given tab. */
    fun openCampus(from: Fragment, tab: Int) =
        navigate(from, R.id.campusFragment, bundleOf(ARG_CAMPUS_TAB to tab), null)

    /** Opens global search, on [scope] (Home: everything; the Market and Lost & Found tabs: their own content). */
    fun openSearch(from: Fragment, scope: SearchScope = SearchScope.ALL) =
        navigate(from, R.id.searchFragment, bundleOf(ARG_SEARCH_SCOPE to scope.name), null)

    /** Opens what other students see about a user: name, department, verified badge, rating. */
    fun openPublicProfile(from: Fragment, uid: String) =
        navigate(from, R.id.publicProfileFragment, bundleOf(ARG_USER_ID to uid), null)

    /** Opens a Lost & Found post. [card] (optional) is the list card that grows into the detail. */
    fun openLostFound(from: Fragment, postId: String, card: View? = null) =
        navigate(from, R.id.lostFoundDetailFragment, bundleOf(ARG_POST_ID to postId), card)

    /** Opens the Lost & Found form: [postId] null = new post of [type]; otherwise edit that post. */
    fun openLostFoundEditor(from: Fragment, postId: String?, type: String) =
        navigate(from, R.id.lostFoundEditFragment, bundleOf(ARG_POST_ID to postId, ARG_LOST_FOUND_TYPE to type), null)

    /** Opens a Marketplace listing. [card] (optional) is the grid card that grows into the detail. */
    fun openListing(from: Fragment, listingId: String, card: View? = null) =
        navigate(from, R.id.listingDetailFragment, bundleOf(ARG_LISTING_ID to listingId), card)

    /** Opens the listing form: [listingId] null = new listing; otherwise edit that listing. */
    fun openListingEditor(from: Fragment, listingId: String?) =
        navigate(from, R.id.listingEditFragment, bundleOf(ARG_LISTING_ID to listingId), null)

    /** "My listings" ([COLLECTION_MINE]) or "Saved" ([COLLECTION_SAVED]). */
    fun openListingCollection(from: Fragment, collection: String) =
        navigate(from, R.id.listingCollectionFragment, bundleOf(ARG_COLLECTION to collection), null)

    /** Opens an existing conversation (Inbox, notifications). */
    fun openChat(from: Fragment, chatId: String) =
        navigate(from, R.id.chatFragment, bundleOf(ARG_CHAT_ID to chatId), null)

    /**
     * "Message seller" / "Message": opens the signed-in student's conversation about an item
     * (contextType "listing" or "lostFound"); it is created with the first message.
     */
    fun openChatAbout(from: Fragment, contextType: String, contextId: String) =
        navigate(from, R.id.chatFragment, bundleOf(ARG_CONTEXT_TYPE to contextType, ARG_CONTEXT_ID to contextId), null)

    /**
     * Opens the screen named by a stored route (see [RouteResolver]), e.g. from a notification.
     * @return false if the route is unknown or incomplete (nothing happens).
     */
    fun open(from: Fragment, route: String?, args: Map<String, String>): Boolean {
        val destination = RouteResolver.resolve(route, args) ?: return false
        val (id, bundle) = target(destination)
        navigate(from, id, bundle, null)
        return true
    }

    /** Opens [destination] from the activity (a tapped system notification or in-app banner). */
    fun open(navController: NavController, destination: Destination) {
        val (id, bundle) = target(destination)
        navController.navigate(id, bundle)
    }

    /** The notification center (Home bell). */
    fun openNotifications(from: Fragment) = navigate(from, R.id.notificationsFragment, Bundle(), null)

    /** Notification switches (Profile, and the notification center's menu). */
    fun openNotificationSettings(from: Fragment) = navigate(from, R.id.notificationSettingsFragment, Bundle(), null)

    // ---------- Admin (Feature 9); every admin screen also checks the role itself ----------

    fun openAdminDashboard(from: Fragment) = navigate(from, R.id.adminDashboardFragment, Bundle(), null)

    fun openAdminNotices(from: Fragment) = navigate(from, R.id.adminNoticesFragment, Bundle(), null)

    /** [noticeId] null = write a new notice. */
    fun openAdminNoticeEditor(from: Fragment, noticeId: String?) =
        navigate(from, R.id.adminNoticeEditFragment, bundleOf(ARG_NOTICE_ID to noticeId), null)

    fun openAdminEvents(from: Fragment) = navigate(from, R.id.adminEventsFragment, Bundle(), null)

    /** [eventId] null = create a new event. */
    fun openAdminEventEditor(from: Fragment, eventId: String?) =
        navigate(from, R.id.adminEventEditFragment, bundleOf(ARG_EVENT_ID to eventId), null)

    fun openAdminAttendees(from: Fragment, eventId: String) =
        navigate(from, R.id.adminAttendeesFragment, bundleOf(ARG_EVENT_ID to eventId), null)

    fun openModeration(from: Fragment) = navigate(from, R.id.moderationFragment, Bundle(), null)

    fun openReport(from: Fragment, reportId: String) =
        navigate(from, R.id.reportDetailFragment, bundleOf(ARG_REPORT_ID to reportId), null)

    fun openAdminUsers(from: Fragment) = navigate(from, R.id.adminUsersFragment, Bundle(), null)

    fun openAdminUser(from: Fragment, uid: String) =
        navigate(from, R.id.adminUserDetailFragment, bundleOf(ARG_USER_ID to uid), null)

    fun openAdminActivity(from: Fragment) = navigate(from, R.id.adminActivityFragment, Bundle(), null)

    private fun target(destination: Destination): Pair<Int, Bundle> = when (destination) {
        is Destination.Notice -> R.id.noticeDetailFragment to bundleOf(ARG_NOTICE_ID to destination.id)
        is Destination.Event -> R.id.eventDetailFragment to bundleOf(ARG_EVENT_ID to destination.id)
        is Destination.PublicProfile -> R.id.publicProfileFragment to bundleOf(ARG_USER_ID to destination.uid)
        is Destination.LostFound -> R.id.lostFoundDetailFragment to bundleOf(ARG_POST_ID to destination.id)
        is Destination.Listing -> R.id.listingDetailFragment to bundleOf(ARG_LISTING_ID to destination.id)
        is Destination.Chat -> R.id.chatFragment to bundleOf(ARG_CHAT_ID to destination.id)
    }

    /** Switches bottom-bar tab, e.g. a Home quick action that opens Market. */
    fun openTab(from: Fragment, @IdRes tabGraphId: Int) {
        (from.activity as? MainActivity)?.selectTab(tabGraphId)
    }

    private fun navigate(from: Fragment, @IdRes destinationId: Int, args: Bundle, card: View?) {
        val navController = from.findNavController()
        // Ignore a second tap that arrives after the first one already opened the same screen
        // (same destination AND same arguments; a match on a detail screen opens another post).
        val current = navController.currentBackStackEntry
        if (current?.destination?.id == destinationId && sameArguments(current.arguments, args)) return
        val extras = if (card != null && card.transitionName != null && from.requireContext().animationsEnabled()) {
            FragmentNavigatorExtras(card to card.transitionName)
        } else {
            null
        }
        if (extras != null) prepareListExit(from)
        navController.navigate(destinationId, args, null, extras)
    }

    /** True if every argument in [wanted] has the same value in [current]. */
    @Suppress("DEPRECATION") // Bundle.get(key): only used to compare values
    private fun sameArguments(current: Bundle?, wanted: Bundle): Boolean =
        wanted.keySet().all { key -> current?.get(key) == wanted.get(key) }
}

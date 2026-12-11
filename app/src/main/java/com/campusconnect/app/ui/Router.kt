package com.campusconnect.app.ui

import android.os.Bundle
import android.view.View
import androidx.annotation.IdRes
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.FragmentNavigatorExtras
import androidx.navigation.fragment.findNavController
import com.campusconnect.app.R
import com.campusconnect.app.ui.common.prepareListExit
import com.campusconnect.app.util.animationsEnabled

/**
 * One place that knows how to open each screen, so fragments never build
 * navigation bundles by hand (and argument names cannot drift apart).
 *
 * Detail screens live at the root of main_nav_graph and are opened by destination id,
 * so any tab (Home, Campus, later Search and Inbox) can open them.
 */
object Router {

    const val ARG_NOTICE_ID = "noticeId"
    const val ARG_EVENT_ID = "eventId"
    const val ARG_CAMPUS_TAB = "initialTab"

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

    /** Switches bottom-bar tab, e.g. a Home quick action that opens Market. */
    fun openTab(from: Fragment, @IdRes tabGraphId: Int) {
        (from.activity as? MainActivity)?.selectTab(tabGraphId)
    }

    private fun navigate(from: Fragment, @IdRes destinationId: Int, args: Bundle, card: View?) {
        val navController = from.findNavController()
        // Ignore a second tap that arrives while the first navigation is already done.
        if (navController.currentDestination?.id == destinationId) return
        val extras = if (card != null && card.transitionName != null && from.requireContext().animationsEnabled()) {
            FragmentNavigatorExtras(card to card.transitionName)
        } else {
            null
        }
        if (extras != null) prepareListExit(from)
        navController.navigate(destinationId, args, null, extras)
    }
}

package com.campusconnect.app.ui.common

import android.graphics.Color
import android.view.View
import androidx.core.view.doOnPreDraw
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.NavHostFragment
import com.campusconnect.app.R
import com.campusconnect.app.util.CONTAINER_TRANSFORM_MS
import com.campusconnect.app.util.animationsEnabled
import com.google.android.material.color.MaterialColors
import com.google.android.material.transition.MaterialContainerTransform
import com.google.android.material.transition.MaterialElevationScale

/*
 * Material motion for list -> detail: the tapped card grows into the detail screen
 * (container transform) while the list gently scales back. Everything here is skipped
 * when the system "Remove animations" setting is on.
 */

/** Call in a detail fragment's onCreate: the tapped card grows into this screen. */
fun Fragment.useContainerTransformEnter() {
    if (!requireContext().animationsEnabled()) return
    sharedElementEnterTransition = MaterialContainerTransform().apply {
        drawingViewId = R.id.nav_host_fragment
        duration = CONTAINER_TRANSFORM_MS
        scrimColor = Color.TRANSPARENT
        setAllContainerColors(
            MaterialColors.getColor(requireContext(), com.google.android.material.R.attr.colorSurface, Color.WHITE)
        )
    }
}

/**
 * Called by Router before opening a detail screen from [from]. The fragment that is
 * actually replaced is the navigation destination (e.g. Campus, not the Notices page
 * inside its ViewPager), so the exit/re-enter transitions are set on that one.
 */
internal fun prepareListExit(from: Fragment) {
    if (!from.requireContext().animationsEnabled()) return
    var destination = from
    while (true) {
        val parent = destination.parentFragment ?: break
        if (parent is NavHostFragment) break
        destination = parent
    }
    destination.exitTransition = MaterialElevationScale(false).apply { duration = CONTAINER_TRANSFORM_MS }
    destination.reenterTransition = MaterialElevationScale(true).apply { duration = CONTAINER_TRANSFORM_MS }
}

/**
 * Call in a list screen's onViewCreated: waits until the list is drawn, so that on
 * "Back" the detail screen can shrink into the right card.
 */
fun Fragment.postponeUntilDrawn(view: View) {
    postponeEnterTransition()
    view.doOnPreDraw { startPostponedEnterTransition() }
}

package com.campusconnect.app.ui.common

import android.view.View
import androidx.core.view.isVisible
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.color.MaterialColors

/**
 * Brand-coloured pull-to-refresh.
 *
 * [scrollingChild] is the list inside the layout: the gesture only starts when that
 * list is scrolled to the top (the direct child is a FrameLayout, which never scrolls,
 * so without this SwipeRefreshLayout would trigger in the middle of the list).
 */
fun SwipeRefreshLayout.setupStyled(scrollingChild: View, onRefresh: () -> Unit) {
    setColorSchemeColors(MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary))
    setProgressBackgroundColorSchemeColor(
        MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceContainerHigh)
    )
    setOnChildScrollUpCallback { _, _ ->
        scrollingChild.isVisible && scrollingChild.canScrollVertically(-1)
    }
    setOnRefreshListener(onRefresh)
}

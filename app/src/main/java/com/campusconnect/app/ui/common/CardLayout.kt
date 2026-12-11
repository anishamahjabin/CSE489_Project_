package com.campusconnect.app.ui.common

import android.view.View
import android.view.ViewGroup
import com.campusconnect.app.R

/**
 * Turns a full-width list card into a fixed-width card for a horizontal "carousel"
 * row (Home screen). The RecyclerView's own padding provides the outer margins.
 */
fun View.useCarouselLayout() {
    val res = resources
    layoutParams = (layoutParams as ViewGroup.MarginLayoutParams).apply {
        width = res.getDimensionPixelSize(R.dimen.carousel_card_width)
        marginStart = 0
        marginEnd = res.getDimensionPixelSize(R.dimen.carousel_gap)
        bottomMargin = res.getDimensionPixelSize(R.dimen.space_xs)
    }
}

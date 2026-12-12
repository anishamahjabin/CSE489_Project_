package com.campusconnect.app.ui.market

import android.content.Context
import android.os.Bundle
import android.widget.TextView
import androidx.lifecycle.SavedStateHandle
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.ListingFilter
import com.campusconnect.app.data.model.ListingSort
import com.google.android.material.color.MaterialColors

/** Shared labels, colours and filter storage for the Marketplace screens. */
object MarketUi {

    fun conditionLabel(context: Context, condition: String): String = context.getString(
        when (condition) {
            Listing.CONDITION_NEW -> R.string.condition_new
            Listing.CONDITION_LIKE_NEW -> R.string.condition_like_new
            Listing.CONDITION_FAIR -> R.string.condition_fair
            else -> R.string.condition_good
        }
    )

    fun statusLabel(context: Context, status: String): String = context.getString(
        when (status) {
            Listing.STATUS_RESERVED -> R.string.listing_status_reserved
            Listing.STATUS_SOLD -> R.string.listing_status_sold
            else -> R.string.listing_status_available
        }
    )

    fun sortLabel(context: Context, sort: ListingSort): String = context.getString(
        when (sort) {
            ListingSort.NEWEST -> R.string.sort_newest
            ListingSort.PRICE_LOW_HIGH -> R.string.sort_price_low_high
            ListingSort.PRICE_HIGH_LOW -> R.string.sort_price_high_low
        }
    )

    /** Status tag: reserved = tertiary, sold = neutral, available = primary. Text, not colour alone. */
    fun styleStatus(tag: TextView, status: String) {
        tag.text = statusLabel(tag.context, status)
        val (background, textColor) = when (status) {
            Listing.STATUS_RESERVED -> R.drawable.bg_tag_tertiary to com.google.android.material.R.attr.colorOnTertiaryContainer
            Listing.STATUS_SOLD -> R.drawable.bg_tag_neutral to com.google.android.material.R.attr.colorOnSurfaceVariant
            else -> R.drawable.bg_tag_primary to com.google.android.material.R.attr.colorOnPrimaryContainer
        }
        tag.setBackgroundResource(background)
        tag.setTextColor(MaterialColors.getColor(tag, textColor))
    }

    // ----- Filters in a Bundle (fragment results) and in SavedStateHandle (ViewModels) -----

    private const val KEY_CATEGORY = "filter_category"
    private const val KEY_CONDITION = "filter_condition"
    private const val KEY_MIN = "filter_min"
    private const val KEY_MAX = "filter_max"
    private const val KEY_UNAVAILABLE = "filter_unavailable"
    private const val KEY_SORT = "filter_sort"

    fun toBundle(filter: ListingFilter) = Bundle().apply {
        putString(KEY_CATEGORY, filter.category)
        putString(KEY_CONDITION, filter.condition)
        putLong(KEY_MIN, filter.minPrice ?: -1)
        putLong(KEY_MAX, filter.maxPrice ?: -1)
        putBoolean(KEY_UNAVAILABLE, filter.includeUnavailable)
        putString(KEY_SORT, filter.sort.name)
    }

    fun fromBundle(bundle: Bundle?): ListingFilter {
        if (bundle == null) return ListingFilter()
        return ListingFilter(
            category = bundle.getString(KEY_CATEGORY),
            condition = bundle.getString(KEY_CONDITION),
            minPrice = bundle.getLong(KEY_MIN, -1).takeIf { it >= 0 },
            maxPrice = bundle.getLong(KEY_MAX, -1).takeIf { it >= 0 },
            includeUnavailable = bundle.getBoolean(KEY_UNAVAILABLE),
            sort = sortOf(bundle.getString(KEY_SORT))
        )
    }

    /** The filter saved by [saveFilter], or the defaults. */
    fun loadFilter(state: SavedStateHandle): ListingFilter = ListingFilter(
        category = state[KEY_CATEGORY],
        condition = state[KEY_CONDITION],
        minPrice = state[KEY_MIN],
        maxPrice = state[KEY_MAX],
        includeUnavailable = state[KEY_UNAVAILABLE] ?: false,
        sort = sortOf(state[KEY_SORT])
    )

    fun saveFilter(state: SavedStateHandle, filter: ListingFilter) {
        state[KEY_CATEGORY] = filter.category
        state[KEY_CONDITION] = filter.condition
        state[KEY_MIN] = filter.minPrice
        state[KEY_MAX] = filter.maxPrice
        state[KEY_UNAVAILABLE] = filter.includeUnavailable
        state[KEY_SORT] = filter.sort.name
    }

    private fun sortOf(name: String?): ListingSort =
        ListingSort.entries.firstOrNull { it.name == name } ?: ListingSort.NEWEST
}

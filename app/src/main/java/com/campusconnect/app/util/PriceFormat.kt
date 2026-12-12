package com.campusconnect.app.util

import java.text.NumberFormat
import java.util.Locale

/** Prices in Bangladeshi taka (৳), always whole taka. Pure Kotlin for unit tests (PriceFormatTest). */
object PriceFormat {
    const val CURRENCY = "৳"

    /** Example: "৳1,200" (grouping in the user's number format). 0 shows as "৳0". */
    fun format(priceBdt: Long, locale: Locale = Locale.getDefault()): String =
        CURRENCY + NumberFormat.getIntegerInstance(locale).format(priceBdt)

    /**
     * The label of a price filter: "৳500 – ৳2,000", "From ৳500", "Up to ৳2,000" or null (no bound).
     * [from] / [upTo] are the localized templates with one %s placeholder.
     */
    fun range(min: Long?, max: Long?, from: String, upTo: String, locale: Locale = Locale.getDefault()): String? = when {
        min != null && max != null -> "${format(min, locale)} – ${format(max, locale)}"
        min != null -> String.format(locale, from, format(min, locale))
        max != null -> String.format(locale, upTo, format(max, locale))
        else -> null
    }
}

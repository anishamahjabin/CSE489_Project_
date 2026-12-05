package com.campusconnect.app.util

import java.util.Locale

/**
 * Client-side search and category filtering (pure Kotlin, unit-tested).
 *
 * We filter the list that is already loaded instead of querying Firestore again:
 * Firestore has no "contains" text search, and the lists are small.
 */
object SearchFilter {

    /**
     * True if every word of [query] appears in at least one of [fields]
     * (case-insensitive). A blank query matches everything.
     */
    fun matchesQuery(query: String, vararg fields: String): Boolean {
        val words = query.trim().lowercase(Locale.ROOT).split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return true
        val haystack = fields.joinToString(" ").lowercase(Locale.ROOT)
        return words.all { it in haystack }
    }

    /** True if no category is selected ("All"), or [category] equals the selected one. */
    fun matchesCategory(selected: String?, category: String): Boolean =
        selected == null || selected.equals(category, ignoreCase = true)
}

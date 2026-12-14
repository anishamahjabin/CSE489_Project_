package com.campusconnect.app.util

import java.util.Locale

/** The rules for the "Recent searches" list (pure Kotlin, unit-tested). */
object RecentSearches {

    const val MAX_ITEMS = 8
    /** Longer queries are not remembered (they are unlikely to be searched again). */
    const val MAX_QUERY_LENGTH = 100

    private val SPACES = Regex("""\s+""")

    /** [query] with single spaces and no spaces at the ends. */
    fun clean(query: String): String = query.trim().replace(SPACES, " ")

    /**
     * [recent] with [query] moved or added to the top. The same query in other letter case
     * replaces the older one. Blank or very long queries are not added. At most [max] items.
     */
    fun add(recent: List<String>, query: String, max: Int = MAX_ITEMS): List<String> {
        val cleaned = clean(query)
        if (cleaned.isEmpty() || cleaned.length > MAX_QUERY_LENGTH) return recent.take(max)
        val key = cleaned.lowercase(Locale.ROOT)
        return (listOf(cleaned) + recent.filterNot { it.lowercase(Locale.ROOT) == key }).take(max)
    }
}

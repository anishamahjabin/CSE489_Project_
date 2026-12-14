package com.campusconnect.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentSearchesTest {

    @Test fun newQueryGoesFirst() {
        assertEquals(listOf("lamp", "keys"), RecentSearches.add(listOf("keys"), "lamp"))
    }

    @Test fun repeatedQueryMovesToTheTopIgnoringCase() {
        assertEquals(listOf("Lamp", "keys"), RecentSearches.add(listOf("keys", "lamp"), "Lamp"))
    }

    @Test fun spacesAreTidied() {
        assertEquals(listOf("desk lamp"), RecentSearches.add(emptyList(), "  desk    lamp "))
    }

    @Test fun blankAndVeryLongQueriesAreNotKept() {
        assertEquals(listOf("keys"), RecentSearches.add(listOf("keys"), "   "))
        assertEquals(listOf("keys"), RecentSearches.add(listOf("keys"), "x".repeat(RecentSearches.MAX_QUERY_LENGTH + 1)))
    }

    @Test fun listIsCapped() {
        val full = (1..RecentSearches.MAX_ITEMS).map { "q$it" }
        val updated = RecentSearches.add(full, "new")
        assertEquals(RecentSearches.MAX_ITEMS, updated.size)
        assertEquals("new", updated.first())
        assertEquals("q${RecentSearches.MAX_ITEMS - 1}", updated.last())
    }
}

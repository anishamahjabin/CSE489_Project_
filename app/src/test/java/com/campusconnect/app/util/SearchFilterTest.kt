package com.campusconnect.app.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchFilterTest {

    @Test fun blankQuery_matchesEverything() {
        assertTrue(SearchFilter.matchesQuery("", "Mid-term exams"))
        assertTrue(SearchFilter.matchesQuery("   ", "Mid-term exams"))
    }

    @Test fun query_isCaseInsensitive() {
        assertTrue(SearchFilter.matchesQuery("MIDTERM", "Midterm schedule"))
    }

    @Test fun query_matchesAnyField() {
        assertTrue(SearchFilter.matchesQuery("library", "Title", "The library opens late"))
    }

    @Test fun query_allWordsMustMatch() {
        assertTrue(SearchFilter.matchesQuery("kotlin lab", "Android with Kotlin", "Lab 3"))
        assertFalse(SearchFilter.matchesQuery("kotlin football", "Android with Kotlin", "Lab 3"))
    }

    @Test fun query_noMatch() {
        assertFalse(SearchFilter.matchesQuery("cricket", "Mid-term exams", "Room 101"))
    }

    @Test fun category_nullMeansAll() {
        assertTrue(SearchFilter.matchesCategory(null, "Club"))
    }

    @Test fun category_mustBeEqual() {
        assertTrue(SearchFilter.matchesCategory("Club", "club"))
        assertFalse(SearchFilter.matchesCategory("Club", "Sports"))
    }
}

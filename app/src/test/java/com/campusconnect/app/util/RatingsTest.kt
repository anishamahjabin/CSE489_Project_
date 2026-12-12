package com.campusconnect.app.util

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RatingsTest {

    @Test
    fun average_noRatings_isZero() {
        assertEquals(0.0, Ratings.average(0, 0), 0.0)
    }

    @Test
    fun average_dividesSumByCount() {
        assertEquals(4.5, Ratings.average(9, 2), 1e-9)
    }

    @Test
    fun starsForBar_roundsToNearestHalf() {
        assertEquals(4.5f, Ratings.starsForBar(4.4))
        assertEquals(4.0f, Ratings.starsForBar(4.2))
        assertEquals(5.0f, Ratings.starsForBar(4.8))
    }

    @Test
    fun formatAverage_usesOneDecimalInTheGivenLocale() {
        assertEquals("4.3", Ratings.formatAverage(4.333, Locale.US))
        assertEquals("4,3", Ratings.formatAverage(4.333, Locale.GERMANY))
    }

    @Test
    fun validStars_areOneToFive() {
        assertTrue(Ratings.isValidStars(1))
        assertTrue(Ratings.isValidStars(5))
        assertFalse(Ratings.isValidStars(0))
        assertFalse(Ratings.isValidStars(6))
    }
}

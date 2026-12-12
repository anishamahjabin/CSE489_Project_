package com.campusconnect.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PostValidatorsTest {

    @Test fun title() {
        assertEquals(FieldError.Required, PostValidators.title("   "))
        assertEquals(FieldError.TooShort(3), PostValidators.title("ab"))
        assertEquals(FieldError.TooLong(80), PostValidators.title("x".repeat(81)))
        assertNull(PostValidators.title("  Blue bag  "))
    }

    @Test fun title_isTrimmedBeforeCounting() =
        assertEquals(FieldError.TooShort(3), PostValidators.title("  ab   "))

    @Test fun description() {
        assertEquals(FieldError.TooShort(10), PostValidators.description("too short"))
        assertEquals(FieldError.TooLong(1000), PostValidators.description("x".repeat(1001)))
        assertNull(PostValidators.description("Left on the second floor."))
    }

    @Test fun proofQuestion_onlyRequiredForFoundPosts() {
        assertNull(PostValidators.proofQuestion("", isFound = false))
        assertEquals(FieldError.Required, PostValidators.proofQuestion("", isFound = true))
        assertEquals(FieldError.TooShort(5), PostValidators.proofQuestion("Why", isFound = true))
        assertNull(PostValidators.proofQuestion("What colour is it?", isFound = true))
    }

    @Test fun claimAnswer() {
        assertEquals(FieldError.Required, PostValidators.claimAnswer(" "))
        assertEquals(FieldError.TooLong(300), PostValidators.claimAnswer("x".repeat(301)))
        assertNull(PostValidators.claimAnswer("A red heart"))
    }

    @Test fun choice() {
        val allowed = listOf("Library", "Cafeteria")
        assertEquals(FieldError.Required, PostValidators.choice(null, allowed))
        assertEquals(FieldError.Required, PostValidators.choice("Moon", allowed))
        assertNull(PostValidators.choice("Library", allowed))
    }

    @Test fun pastDate() {
        assertEquals(FieldError.Required, PostValidators.pastDate(null, 100))
        assertEquals(FieldError.DateInFuture, PostValidators.pastDate(101, 100))
        assertNull(PostValidators.pastDate(100, 100))
        assertNull(PostValidators.pastDate(90, 100))
    }

    @Test fun price_acceptsWholeTakaWithGrouping() {
        assertEquals(1_200L to null, PostValidators.price("1,200"))
        assertEquals(0L to null, PostValidators.price(" 0 "))
        assertEquals(1_000_000L to null, PostValidators.price("10 00 000"))
    }

    @Test fun price_rejectsEmptyDecimalsNegativeAndTooHigh() {
        assertEquals(null to FieldError.Required, PostValidators.price("  "))
        assertEquals(null to FieldError.InvalidPrice, PostValidators.price("12.50"))
        assertEquals(null to FieldError.InvalidPrice, PostValidators.price("-5"))
        assertEquals(null to FieldError.InvalidPrice, PostValidators.price("1000001"))
        assertEquals(null to FieldError.InvalidPrice, PostValidators.price("9".repeat(30)))
    }

    @Test fun meetupSpots_needAtLeastOneKnownPlace() {
        val allowed = Constants.CAMPUS_LOCATIONS
        assertEquals(FieldError.Required, PostValidators.meetupSpots(emptyList(), allowed))
        assertEquals(FieldError.Required, PostValidators.meetupSpots(listOf("My dorm room"), allowed))
        assertNull(PostValidators.meetupSpots(listOf("Library", "Cafeteria"), allowed))
    }

    @Test fun ratingComment_isOptionalButLimited() {
        assertNull(PostValidators.ratingComment(""))
        assertNull(PostValidators.ratingComment("x".repeat(300)))
        assertEquals(FieldError.TooLong(300), PostValidators.ratingComment("x".repeat(301)))
    }
}

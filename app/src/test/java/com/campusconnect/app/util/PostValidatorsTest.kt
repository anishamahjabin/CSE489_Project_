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
}

package com.campusconnect.app.admin

import com.campusconnect.app.admin.AdminForms.Field
import com.campusconnect.app.util.FieldError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminFormsTest {

    @Test
    fun `a complete notice has no errors`() {
        assertTrue(AdminForms.noticeErrors("Exam schedule", "The mid-term schedule is out.", "Academic").isEmpty())
    }

    @Test
    fun `notice needs a title, text and category`() {
        val errors = AdminForms.noticeErrors(" ", "short", null)
        assertEquals(FieldError.Required, errors[Field.TITLE])
        assertEquals(FieldError.TooShort(AdminForms.BODY_MIN), errors[Field.BODY])
        assertEquals(FieldError.Required, errors[Field.CATEGORY])
    }

    private fun eventErrors(startMillis: Long = 2_000, startChanged: Boolean = true, capacity: String = "50", registered: Int = 0) =
        AdminForms.eventErrors(
            "Career fair", "Meet twenty employers.", "Auditorium", "Career office", "Career",
            startMillis, startChanged, capacity, registered, nowMillis = 1_000
        )

    @Test
    fun `a complete event has no errors`() {
        assertTrue(eventErrors().isEmpty())
    }

    @Test
    fun `a new or moved event must start in the future`() {
        assertEquals(FieldError.TimeInPast, eventErrors(startMillis = 500)[Field.START])
        // An unchanged past event can still get its text fixed.
        assertNull(eventErrors(startMillis = 500, startChanged = false)[Field.START])
    }

    @Test
    fun `capacity must be a sensible number`() {
        assertEquals(FieldError.Required, AdminForms.capacityError("", 0))
        assertEquals(FieldError.CapacityRange(AdminForms.CAPACITY_MAX), AdminForms.capacityError("0", 0))
        assertEquals(FieldError.CapacityRange(AdminForms.CAPACITY_MAX), AdminForms.capacityError("abc", 0))
        assertEquals(FieldError.CapacityRange(AdminForms.CAPACITY_MAX), AdminForms.capacityError("10001", 0))
    }

    @Test
    fun `capacity cannot drop below the students already registered`() {
        assertEquals(FieldError.BelowRegistered(30), eventErrors(capacity = "20", registered = 30)[Field.CAPACITY])
        assertNull(eventErrors(capacity = "30", registered = 30)[Field.CAPACITY])
    }
}

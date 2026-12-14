package com.campusconnect.app.admin

import com.campusconnect.app.data.model.Registration
import com.google.firebase.Timestamp
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class AttendeeCsvTest {

    private val dhaka = ZoneId.of("Asia/Dhaka")

    @Test
    fun `header then oldest registration first, in the phone's time zone`() {
        val csv = AttendeeCsv.build(
            listOf(
                Registration("u2", "Arif Hossain", "2021-1-60-002", Timestamp(1_700_000_600, 0)),
                Registration("u1", "Nadia Rahman", "2021-1-60-001", Timestamp(1_700_000_000, 0))
            ),
            dhaka
        )
        assertEquals(
            "Name,Student ID,Registered at\r\n" +
                "Nadia Rahman,2021-1-60-001,2023-11-15 04:13\r\n" +
                "Arif Hossain,2021-1-60-002,2023-11-15 04:23\r\n",
            csv
        )
    }

    @Test
    fun `commas and quotes are quoted`() {
        assertEquals("\"Rahman, Nadia\"", AttendeeCsv.escape("Rahman, Nadia"))
        assertEquals("\"Say \"\"hi\"\"\"", AttendeeCsv.escape("Say \"hi\""))
    }

    @Test
    fun `formulas are neutralised`() {
        assertEquals("'=SUM(A1)", AttendeeCsv.escape("=SUM(A1)"))
        assertEquals("'@cmd", AttendeeCsv.escape("@cmd"))
    }

    @Test
    fun `file name is a short slug`() {
        assertEquals("attendees-career-fair-2026.csv", AttendeeCsv.fileName("Career Fair 2026!"))
        assertEquals("attendees.csv", AttendeeCsv.fileName("!!!"))
    }
}

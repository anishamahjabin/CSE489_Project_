package com.campusconnect.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReportTest {

    @Test
    fun idFor_isReporterTypeAndTarget() {
        assertEquals("u1_listing_abc", Report.idFor("u1", ReportTarget.LISTING, "abc"))
        assertEquals("u1_lostFound_abc", Report.idFor("u1", ReportTarget.LOST_FOUND, "abc"))
    }

    @Test
    fun idFor_sameInput_givesSameId_soAUserCanReportOnce() {
        assertEquals(Report.idFor("u1", ReportTarget.CHAT, "c1"), Report.idFor("u1", ReportTarget.CHAT, "c1"))
    }

    @Test
    fun codes_roundTrip() {
        ReportTarget.entries.forEach { assertEquals(it, ReportTarget.fromCode(it.code)) }
        ReportReason.entries.forEach { assertEquals(it, ReportReason.fromCode(it.code)) }
        assertNull(ReportTarget.fromCode("nope"))
        assertNull(ReportReason.fromCode(null))
    }
}

package com.campusconnect.app.util

import com.google.firebase.Timestamp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class DateFormatsTest {

    private val dhaka = ZoneId.of("Asia/Dhaka")
    private lateinit var previousLocale: Locale

    /** Sat 5 Dec 2026, 15:30 in Dhaka (UTC+6) = 09:30 UTC. */
    private val timestamp = Timestamp(ZonedDateTime.of(2026, 12, 5, 15, 30, 0, 0, dhaka).toEpochSecond(), 0)

    @Before fun setUp() {
        previousLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @After fun tearDown() = Locale.setDefault(previousLocale)

    @Test fun dateTime_usesGivenZone() =
        assertEquals("Sat, 5 Dec 2026 • 3:30 PM", DateFormats.dateTime(timestamp, dhaka))

    @Test fun dateTime_otherZoneShiftsTime() =
        assertEquals("Sat, 5 Dec 2026 • 9:30 AM", DateFormats.dateTime(timestamp, ZoneId.of("UTC")))

    @Test fun badgeParts() {
        assertEquals("DEC", DateFormats.monthShort(timestamp, dhaka))
        assertEquals("5", DateFormats.dayOfMonth(timestamp, dhaka))
    }

    @Test fun weekdayTime() = assertEquals("Sat • 3:30 PM", DateFormats.weekdayTime(timestamp, dhaka))

    @Test fun fullDate() = assertEquals("Saturday, 5 December 2026", DateFormats.fullDate(timestamp, dhaka))

    @Test fun longDate() = assertEquals("Friday, 11 December", DateFormats.longDate(LocalDate.of(2026, 12, 11)))

    @Test fun nullTimestampIsEmpty() = assertEquals("", DateFormats.dateTime(null, dhaka))

    @Test fun partOfDay_boundaries() {
        assertEquals(PartOfDay.EVENING, PartOfDay.of(4))
        assertEquals(PartOfDay.MORNING, PartOfDay.of(5))
        assertEquals(PartOfDay.MORNING, PartOfDay.of(11))
        assertEquals(PartOfDay.AFTERNOON, PartOfDay.of(12))
        assertEquals(PartOfDay.AFTERNOON, PartOfDay.of(16))
        assertEquals(PartOfDay.EVENING, PartOfDay.of(17))
        assertEquals(PartOfDay.EVENING, PartOfDay.of(0))
    }

    @Test fun shortDate() = assertEquals("Sat, 5 Dec", DateFormats.shortDate(timestamp, dhaka))

    @Test fun shortDate_nullIsEmpty() = assertEquals("", DateFormats.shortDate(null, dhaka))

    @Test fun mediumDate() = assertEquals("Sat, 5 Dec 2026", DateFormats.mediumDate(LocalDate.of(2026, 12, 5)))

    @Test fun startOfDay_isMidnightInZone() {
        val start = DateFormats.startOfDay(LocalDate.of(2026, 12, 5), dhaka)
        // Midnight in Dhaka (UTC+6) is 18:00 UTC the day before.
        assertEquals(ZonedDateTime.of(2026, 12, 4, 18, 0, 0, 0, ZoneId.of("UTC")).toEpochSecond(), start.seconds)
    }

    @Test fun localDate_roundTripsStartOfDay() {
        val date = LocalDate.of(2026, 3, 1)
        assertEquals(date, DateFormats.localDate(DateFormats.startOfDay(date, dhaka), dhaka))
    }

    @Test fun localDate_dependsOnZone() {
        // 15:30 in Dhaka on 5 Dec is still 5 Dec in UTC, but 01:00 in Dhaka is the 4th in UTC.
        val earlyMorning = Timestamp(ZonedDateTime.of(2026, 12, 5, 1, 0, 0, 0, dhaka).toEpochSecond(), 0)
        assertEquals(LocalDate.of(2026, 12, 5), DateFormats.localDate(earlyMorning, dhaka))
        assertEquals(LocalDate.of(2026, 12, 4), DateFormats.localDate(earlyMorning, ZoneId.of("UTC")))
    }
}

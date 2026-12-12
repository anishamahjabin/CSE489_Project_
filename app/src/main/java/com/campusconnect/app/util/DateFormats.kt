package com.campusconnect.app.util

import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Formats dates for display, always in the DEVICE's time zone (Firestore stores UTC).
 * Functions take a [zone] parameter only so unit tests can pin the time zone.
 */
object DateFormats {

    /** Example: "Sat, 5 Dec 2026 • 3:30 PM" */
    fun dateTime(timestamp: Timestamp?, zone: ZoneId = ZoneId.systemDefault()): String =
        format(timestamp, "EEE, d MMM yyyy '•' h:mm a", zone)

    /** Example: "3:30 PM" */
    fun time(timestamp: Timestamp?, zone: ZoneId = ZoneId.systemDefault()): String =
        format(timestamp, "h:mm a", zone)

    /** Example: "Tue • 2:30 PM" (the date itself is on the event's date badge). */
    fun weekdayTime(timestamp: Timestamp?, zone: ZoneId = ZoneId.systemDefault()): String =
        format(timestamp, "EEE '•' h:mm a", zone)

    /** Example: "DEC", for the month line of an event's date badge. */
    fun monthShort(timestamp: Timestamp?, zone: ZoneId = ZoneId.systemDefault()): String =
        format(timestamp, "MMM", zone).uppercase(Locale.getDefault())

    /** Example: "5", for the day line of an event's date badge. */
    fun dayOfMonth(timestamp: Timestamp?, zone: ZoneId = ZoneId.systemDefault()): String =
        format(timestamp, "d", zone)

    /** Example: "Saturday, 5 December 2026" (event detail screen). */
    fun fullDate(timestamp: Timestamp?, zone: ZoneId = ZoneId.systemDefault()): String =
        format(timestamp, "EEEE, d MMMM yyyy", zone)

    /** Example: "Sat, 5 Dec" (Lost & Found cards: when the item was lost or found). */
    fun shortDate(timestamp: Timestamp?, zone: ZoneId = ZoneId.systemDefault()): String =
        format(timestamp, "EEE, d MMM", zone)

    /** Example: "Sat, 5 Dec 2026" (a picked date on a form). */
    fun mediumDate(date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault()))

    /** The start of [date] in [zone], as a Firestore Timestamp (dates picked on forms). */
    fun startOfDay(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Timestamp =
        Timestamp(java.util.Date.from(date.atStartOfDay(zone).toInstant()))

    /** The calendar date of [timestamp] in [zone]. */
    fun localDate(timestamp: Timestamp, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        timestamp.toDate().toInstant().atZone(zone).toLocalDate()

    /** Example: "Friday, 11 December", the date line under the Home greeting. */
    fun longDate(date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))

    private fun format(timestamp: Timestamp?, pattern: String, zone: ZoneId): String {
        if (timestamp == null) return ""
        val formatter = DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
        return timestamp.toDate().toInstant().atZone(zone).format(formatter)
    }
}

/** Morning / afternoon / evening, for the Home greeting ("Good morning, Ayesha"). */
enum class PartOfDay {
    MORNING, AFTERNOON, EVENING;

    companion object {
        /** 05:00–11:59 morning, 12:00–16:59 afternoon, otherwise evening. */
        fun of(hour: Int): PartOfDay = when (hour) {
            in 5..11 -> MORNING
            in 12..16 -> AFTERNOON
            else -> EVENING
        }

        fun now(zone: ZoneId = ZoneId.systemDefault()): PartOfDay = of(ZonedDateTime.now(zone).hour)
    }
}

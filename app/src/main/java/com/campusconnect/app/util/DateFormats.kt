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

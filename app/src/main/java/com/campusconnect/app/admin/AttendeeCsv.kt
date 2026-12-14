package com.campusconnect.app.admin

import com.campusconnect.app.data.model.Registration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Builds the attendee list as CSV (RFC 4180): a header, then one line per registration,
 * oldest registration first. Values with commas, quotes or line breaks are quoted.
 * Times use the phone's time zone. Pure Kotlin (AttendeeCsvTest).
 */
object AttendeeCsv {

    private val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun build(attendees: List<Registration>, zone: ZoneId = ZoneId.systemDefault()): String = buildString {
        append("Name,Student ID,Registered at\r\n")
        attendees.sortedBy { it.registeredAt?.seconds ?: Long.MAX_VALUE }.forEach { r ->
            val time = r.registeredAt?.let {
                formatter.format(Instant.ofEpochSecond(it.seconds).atZone(zone))
            }.orEmpty()
            append(listOf(r.name, r.studentId, time).joinToString(",") { escape(it) })
            append("\r\n")
        }
    }

    /** A safe file name for the event, e.g. "attendees-career-fair.csv". */
    fun fileName(eventTitle: String): String {
        val slug = eventTitle.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(40)
        return if (slug.isEmpty()) "attendees.csv" else "attendees-$slug.csv"
    }

    /** Quotes a value when needed; a leading = + - @ is prefixed with ' so spreadsheets do not run it as a formula. */
    fun escape(value: String): String {
        val safe = if (value.isNotEmpty() && value[0] in "=+-@") "'$value" else value
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + safe.replace("\"", "\"\"") + "\""
        } else {
            safe
        }
    }
}

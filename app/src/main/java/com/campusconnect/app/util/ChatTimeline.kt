package com.campusconnect.app.util

import com.campusconnect.app.data.model.ChatMessage
import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** One row of the chat screen: a date separator or a message. */
sealed interface ChatRow {
    /** Stable id for DiffUtil. */
    val key: String

    data class DateHeader(val date: LocalDate) : ChatRow {
        override val key: String get() = "date_$date"
    }

    data class Message(val message: ChatMessage, val mine: Boolean) : ChatRow {
        override val key: String get() = "msg_${message.id}"
    }
}

/** How a day is named on a date separator or in the Inbox. */
sealed interface DayLabel {
    data object Today : DayLabel
    data object Yesterday : DayLabel
    /** Within the last week: the weekday name is enough. */
    data class Weekday(val date: LocalDate) : DayLabel
    data class Date(val date: LocalDate, val sameYear: Boolean) : DayLabel
}

/**
 * Turns messages into chat rows with a date separator before each new day, and names days
 * ("Today", "Yesterday", "Monday", "5 Dec"). Pure Kotlin, in the device's time zone; [zone]
 * is a parameter only so unit tests can pin it (ChatTimelineTest).
 */
object ChatTimeline {

    fun build(messages: List<ChatMessage>, myUid: String, zone: ZoneId = ZoneId.systemDefault()): List<ChatRow> {
        val rows = ArrayList<ChatRow>(messages.size + 4)
        var lastDay: LocalDate? = null
        for (message in messages) {
            val day = message.createdAt?.let { DateFormats.localDate(it, zone) }
            if (day != null && day != lastDay) {
                rows += ChatRow.DateHeader(day)
                lastDay = day
            }
            rows += ChatRow.Message(message, mine = message.senderUid == myUid)
        }
        return rows
    }

    fun dayLabel(date: LocalDate, today: LocalDate): DayLabel {
        val daysAgo = ChronoUnit.DAYS.between(date, today)
        return when {
            daysAgo == 0L -> DayLabel.Today
            daysAgo == 1L -> DayLabel.Yesterday
            daysAgo in 2..6 -> DayLabel.Weekday(date)
            else -> DayLabel.Date(date, sameYear = date.year == today.year)
        }
    }

    /** The Inbox time column: the time for today's messages, otherwise the day. */
    fun inboxLabel(time: Timestamp, now: Timestamp, zone: ZoneId = ZoneId.systemDefault()): DayLabel =
        dayLabel(DateFormats.localDate(time, zone), DateFormats.localDate(now, zone))
}

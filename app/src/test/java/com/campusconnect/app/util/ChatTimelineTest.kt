package com.campusconnect.app.util

import com.campusconnect.app.data.model.Chat
import com.campusconnect.app.data.model.ChatMessage
import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatTimelineTest {

    private val dhaka = ZoneId.of("Asia/Dhaka")

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0, zone: ZoneId = dhaka) =
        Timestamp(Date.from(LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant()))

    private fun message(id: String, from: String, time: Timestamp?) =
        ChatMessage(id = id, senderUid = from, text = "text $id", createdAt = time)

    @Test fun build_addsADateSeparatorBeforeEachNewDay_andMarksMyMessages() {
        val rows = ChatTimeline.build(
            listOf(
                message("1", "me", at(2026, 12, 12, 21)),
                message("2", "arif", at(2026, 12, 12, 22)),
                message("3", "me", at(2026, 12, 13, 9))
            ),
            myUid = "me", zone = dhaka
        )
        assertEquals(
            listOf("date_2026-12-12", "msg_1", "msg_2", "date_2026-12-13", "msg_3"),
            rows.map { it.key }
        )
        val mine = rows.filterIsInstance<ChatRow.Message>().map { it.mine }
        assertEquals(listOf(true, false, true), mine)
    }

    @Test fun build_usesTheDeviceTimeZoneForTheDay() {
        // 23:30 in Dhaka is still 17:30 UTC on the same day; 00:30 in Dhaka is the next day.
        val late = message("1", "me", at(2026, 12, 12, 23, 30))
        val afterMidnight = message("2", "me", at(2026, 12, 13, 0, 30))
        assertEquals(2, ChatTimeline.build(listOf(late, afterMidnight), "me", dhaka).count { it is ChatRow.DateHeader })
        assertEquals(1, ChatTimeline.build(listOf(late, afterMidnight), "me", ZoneId.of("UTC")).count { it is ChatRow.DateHeader })
    }

    @Test fun build_messageWithoutTimeYet_getsNoSeparator() {
        val rows = ChatTimeline.build(listOf(message("1", "me", null)), "me", dhaka)
        assertEquals(listOf("msg_1"), rows.map { it.key })
    }

    @Test fun dayLabel_todayYesterdayWeekdayOrDate() {
        val today = LocalDate.of(2026, 12, 13)
        assertEquals(DayLabel.Today, ChatTimeline.dayLabel(today, today))
        assertEquals(DayLabel.Yesterday, ChatTimeline.dayLabel(today.minusDays(1), today))
        assertEquals(DayLabel.Weekday(today.minusDays(2)), ChatTimeline.dayLabel(today.minusDays(2), today))
        assertEquals(DayLabel.Weekday(today.minusDays(6)), ChatTimeline.dayLabel(today.minusDays(6), today))
        assertEquals(DayLabel.Date(today.minusDays(7), sameYear = true), ChatTimeline.dayLabel(today.minusDays(7), today))
        val lastYear = LocalDate.of(2025, 12, 1)
        assertEquals(DayLabel.Date(lastYear, sameYear = false), ChatTimeline.dayLabel(lastYear, today))
    }

    @Test fun inboxLabel_comparesDaysInTheGivenZone() {
        val now = at(2026, 12, 13, 0, 30)
        assertEquals(DayLabel.Yesterday, ChatTimeline.inboxLabel(at(2026, 12, 12, 23, 0), now, dhaka))
        assertEquals(DayLabel.Today, ChatTimeline.inboxLabel(at(2026, 12, 12, 23, 0), now, ZoneId.of("UTC")))
    }

    @Test fun chat_idOtherPersonAndUnread() {
        assertEquals("listing_l1_nadia", Chat.idFor(Chat.CONTEXT_LISTING, "l1", "nadia"))
        val chat = Chat(
            participantIds = listOf("nadia", "arif"),
            participantNames = mapOf("nadia" to "Nadia", "arif" to "Arif"),
            unread = mapOf("nadia" to 2L)
        )
        assertEquals("nadia", chat.requesterUid)
        assertEquals("arif", chat.ownerUid)
        assertEquals("arif", chat.otherUid("nadia"))
        assertEquals("Nadia", chat.otherName("arif"))
        assertEquals(2, chat.unreadFor("nadia"))
        assertEquals(0, chat.unreadFor("arif"))
    }

    @Test fun chat_isViewing_onlyWhileFresh() {
        val since = 1_000_000L
        val chat = Chat(viewing = mapOf("arif" to Timestamp(Date(since))))
        assertTrue(chat.isViewing("arif", since + 60_000))
        assertFalse(chat.isViewing("arif", since + Chat.VIEWING_FRESH_MS + 1))
        assertFalse(chat.isViewing("nadia", since))
    }
}

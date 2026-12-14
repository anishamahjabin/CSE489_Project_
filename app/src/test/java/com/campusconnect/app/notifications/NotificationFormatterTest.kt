package com.campusconnect.app.notifications

import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.model.AppNotification.Types
import com.campusconnect.app.data.model.NotificationPrefs
import com.campusconnect.app.data.model.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationFormatterTest {

    private fun item(type: String, route: String = "", id: String = "", title: String = "T", body: String = "B") =
        AppNotification(id = "n1", type = type, title = title, body = body, route = route, args = mapOf(Routes.ARG_ID to id))

    @Test
    fun `each type has its channel`() {
        assertEquals(NotificationKind.MESSAGES, NotificationFormatter.kindOf(Types.MESSAGE))
        assertEquals(NotificationKind.LOST_FOUND, NotificationFormatter.kindOf(Types.CLAIM))
        assertEquals(NotificationKind.LOST_FOUND, NotificationFormatter.kindOf(Types.RATING))
        assertEquals(NotificationKind.EVENTS, NotificationFormatter.kindOf(Types.EVENT_UPDATE))
        assertEquals(NotificationKind.ANNOUNCEMENTS, NotificationFormatter.kindOf(Types.WARNING))
        assertEquals(NotificationKind.ANNOUNCEMENTS, NotificationFormatter.kindOf(Types.REPORT_RESOLVED))
        assertEquals(NotificationKind.ANNOUNCEMENTS, NotificationFormatter.kindOf("something-new"))
    }

    @Test
    fun `preferences turn off only their own channel`() {
        val prefs = NotificationPrefs(messages = false, lostFound = false)
        assertFalse(NotificationFormatter.isAllowed(item(Types.MESSAGE), prefs))
        assertFalse(NotificationFormatter.isAllowed(item(Types.CLAIM), prefs))
        assertFalse(NotificationFormatter.isAllowed(item(Types.RATING), prefs))
        assertTrue(NotificationFormatter.isAllowed(item(Types.EVENT_UPDATE), prefs))
        assertTrue(NotificationFormatter.isAllowed(item(Types.WARNING), prefs))
    }

    @Test
    fun `everything is allowed by default`() {
        Types.STUDENT_TYPES.plus(listOf(Types.EVENT_UPDATE, Types.WARNING, Types.REPORT_RESOLVED)).forEach {
            assertTrue(it, NotificationFormatter.isAllowed(item(it), NotificationPrefs()))
        }
    }

    @Test
    fun `missing or invalid stored switches count as on`() {
        val prefs = NotificationPrefs.fromMap(mapOf("messages" to false, "events" to "no"))
        assertEquals(NotificationPrefs(messages = false), prefs)
        assertEquals(NotificationPrefs(), NotificationPrefs.fromMap(null))
        assertEquals(prefs, NotificationPrefs.fromMap(prefs.toMap()))
    }

    @Test
    fun `nothing is shown for the chat on screen`() {
        val message = item(Types.MESSAGE, route = Routes.CHAT, id = "c1")
        assertTrue(NotificationFormatter.isForOpenChat(message, "c1"))
        assertFalse(NotificationFormatter.isForOpenChat(message, "c2"))
        assertFalse(NotificationFormatter.isForOpenChat(message, null))
        assertFalse(NotificationFormatter.isForOpenChat(item(Types.CLAIM, route = Routes.LOST_FOUND, id = "c1"), "c1"))
    }

    @Test
    fun `messages of one chat share a system tag`() {
        val first = item(Types.MESSAGE, route = Routes.CHAT, id = "c1")
        val second = first.copy(id = "n2")
        assertEquals(NotificationFormatter.systemTag(first), NotificationFormatter.systemTag(second))
        assertEquals("item:n1", NotificationFormatter.systemTag(item(Types.CLAIM, route = Routes.LOST_FOUND, id = "p1")))
    }

    @Test
    fun `banner joins title and body and copes with blanks`() {
        assertEquals("Arif: Hi", NotificationFormatter.bannerText(item(Types.MESSAGE, title = "Arif", body = "Hi")))
        assertEquals("Arif", NotificationFormatter.bannerText(item(Types.MESSAGE, title = "Arif", body = " ")))
        assertEquals("Hi", NotificationFormatter.bannerText(item(Types.MESSAGE, title = "", body = "Hi")))
    }

    @Test
    fun `badge text hides zero and caps at 99`() {
        assertNull(NotificationFormatter.badgeText(0))
        assertNull(NotificationFormatter.badgeText(-1))
        assertEquals("7", NotificationFormatter.badgeText(7))
        assertEquals("99", NotificationFormatter.badgeText(99))
        assertEquals("99+", NotificationFormatter.badgeText(100))
    }
}

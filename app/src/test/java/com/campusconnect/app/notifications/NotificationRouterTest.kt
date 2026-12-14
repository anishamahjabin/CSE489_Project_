package com.campusconnect.app.notifications

import com.campusconnect.app.R
import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.model.Routes
import com.campusconnect.app.ui.Destination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationRouterTest {

    @Test
    fun `an item opens the screen of its route`() {
        val item = AppNotification(route = Routes.CHAT, args = mapOf(Routes.ARG_ID to "c1"))
        assertEquals(Destination.Chat("c1"), NotificationRouter.destinationFor(item))
    }

    @Test
    fun `an item without a usable route opens nothing`() {
        assertNull(NotificationRouter.destinationFor(AppNotification(route = "")))
        assertNull(NotificationRouter.destinationFor(AppNotification(route = Routes.LISTING)))
        assertNull(NotificationRouter.destinationFor(AppNotification(route = "admin", args = mapOf(Routes.ARG_ID to "x"))))
    }

    @Test
    fun `routes survive the trip through intent extras`() {
        val extras = NotificationRouter.toExtras(Routes.LOST_FOUND, mapOf(Routes.ARG_ID to "p1"))
        assertEquals(Routes.LOST_FOUND to mapOf(Routes.ARG_ID to "p1"), NotificationRouter.fromExtras(extras))
    }

    @Test
    fun `intents that did not come from a notification are ignored`() {
        assertNull(NotificationRouter.fromExtras(emptyMap()))
        assertNull(NotificationRouter.fromExtras(mapOf("other" to "x", NotificationRouter.EXTRA_ROUTE to " ")))
    }

    @Test
    fun `reminders and announcements open their event and notice`() {
        assertEquals(Routes.EVENT to mapOf(Routes.ARG_ID to "e1"), NotificationRouter.eventRoute("e1"))
        assertEquals(Routes.NOTICE to mapOf(Routes.ARG_ID to "n1"), NotificationRouter.noticeRoute("n1"))
    }

    @Test
    fun `each screen sits on top of a sensible tab`() {
        assertEquals(R.id.inbox_graph, NotificationRouter.tabFor(Destination.Chat("c")))
        assertEquals(R.id.market_graph, NotificationRouter.tabFor(Destination.Listing("l")))
        assertEquals(R.id.lost_found_graph, NotificationRouter.tabFor(Destination.LostFound("p")))
        assertEquals(R.id.home_graph, NotificationRouter.tabFor(Destination.Event("e")))
        assertEquals(R.id.home_graph, NotificationRouter.tabFor(Destination.Notice("n")))
        assertEquals(R.id.profile_graph, NotificationRouter.tabFor(Destination.PublicProfile("u")))
    }
}

package com.campusconnect.app.ui.notifications

import com.campusconnect.app.R
import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.testutil.FakeNotificationRepository
import com.campusconnect.app.testutil.MainDispatcherRule
import com.campusconnect.app.ui.common.FooterState
import com.campusconnect.app.util.UiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NotificationsViewModelTest {

    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val repo = FakeNotificationRepository()

    private fun items(count: Int, read: Boolean = false) =
        (1..count).map { AppNotification(id = "n$it", title = "Title $it", read = read) }

    private fun rows(vm: NotificationsViewModel) = (vm.state.value as UiState.Success).data

    @Test
    fun `announcements come first with headers, then my items`() {
        repo.announcements = listOf(Notice(id = "a1", title = "Exam week"))
        repo.items += items(2)
        val vm = NotificationsViewModel(repo)

        val keys = rows(vm).map { it.key }
        assertEquals(
            listOf(
                "header:${R.string.notifications_section_announcements}", "notice:a1",
                "header:${R.string.notifications_section_activity}", "item:n1", "item:n2"
            ),
            keys
        )
        assertEquals(1, repo.seenCalls) // the badge drops...
        assertTrue((rows(vm)[1] as NotificationRow.Announcement).isNew) // ...but they stay "new" for this visit
    }

    @Test
    fun `only items means no headers`() {
        repo.items += items(1)
        val vm = NotificationsViewModel(repo)
        assertEquals(listOf("item:n1"), rows(vm).map { it.key })
        assertEquals(0, repo.seenCalls)
    }

    @Test
    fun `nothing at all is the empty state`() {
        val vm = NotificationsViewModel(repo)
        assertEquals(UiState.Empty(R.string.notifications_empty), vm.state.value)
    }

    @Test
    fun `a load error shows the error state`() {
        repo.failNext = IllegalStateException("boom")
        val vm = NotificationsViewModel(repo)
        assertTrue(vm.state.value is UiState.Error)
    }

    @Test
    fun `pages of 20 are appended`() {
        repo.items += items(25)
        val vm = NotificationsViewModel(repo)
        assertEquals(20, rows(vm).size)
        vm.loadMore()
        assertEquals(25, rows(vm).size)
        assertEquals(FooterState.HIDDEN, vm.footer.value)
    }

    @Test
    fun `opening an item marks it read`() {
        repo.items += items(1)
        val vm = NotificationsViewModel(repo)
        vm.onItemOpened(repo.items[0])
        assertTrue((rows(vm)[0] as NotificationRow.Item).item.read)
        assertTrue(repo.items[0].read)
    }

    @Test
    fun `dismiss removes the item here and in the repository`() {
        repo.items += items(2)
        val vm = NotificationsViewModel(repo)
        vm.dismiss("n1")
        assertEquals(listOf("item:n2"), rows(vm).map { it.key })
        assertEquals(listOf("n2"), repo.items.map { it.id })
        assertEquals(R.string.notification_dismissed, vm.message.value?.getContentIfNotHandled())
    }

    @Test
    fun `mark all as read clears items and announcements`() {
        repo.announcements = listOf(Notice(id = "a1"))
        repo.items += items(3)
        val vm = NotificationsViewModel(repo)
        vm.markAllRead()
        assertTrue(repo.items.all { it.read })
        assertFalse(rows(vm).filterIsInstance<NotificationRow.Announcement>().any { it.isNew })
    }

    @Test
    fun `mark all when everything is read only says so`() {
        repo.items += items(1, read = true)
        val vm = NotificationsViewModel(repo)
        vm.markAllRead()
        assertEquals(R.string.notifications_all_read_already, vm.message.value?.getContentIfNotHandled())
    }

    @Test
    fun `a failed save reloads the real state`() {
        repo.items += items(1)
        val vm = NotificationsViewModel(repo)
        repo.failNext = IllegalStateException("offline")
        vm.dismiss("n1")
        assertEquals(listOf("item:n1"), rows(vm).map { it.key }) // reloaded: still there
    }
}

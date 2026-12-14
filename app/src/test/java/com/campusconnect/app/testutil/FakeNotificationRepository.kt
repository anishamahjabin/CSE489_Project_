package com.campusconnect.app.testutil

import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.data.repository.NotificationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [NotificationRepository]: [items] newest first, [announcements] = new notices. */
class FakeNotificationRepository : NotificationRepository {
    val items = mutableListOf<AppNotification>()
    var announcements = listOf<Notice>()
    var seenCalls = 0
    var failNext: Exception? = null
    val sent = mutableListOf<AppNotification>()
    val live = MutableStateFlow<List<AppNotification>>(emptyList())

    private fun maybeFail() {
        failNext?.let { failNext = null; throw it }
    }

    override suspend fun enqueue(toUid: String, type: String, title: String, body: String, route: String, args: Map<String, String>) {
        sent += AppNotification(id = "sent${sent.size}", type = type, title = title, body = body, route = route, args = args)
    }

    override suspend fun getPage(cursor: Any?, pageSize: Int): Page<AppNotification> {
        maybeFail()
        val start = cursor as? Int ?: 0
        val end = minOf(start + pageSize, items.size)
        return Page(items.subList(start, end).toList(), if (end < items.size) end else null)
    }

    override suspend fun unreadCount(): Long = items.count { !it.read }.toLong()

    override suspend fun markRead(id: String) {
        maybeFail()
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0) items[i] = items[i].copy(read = true)
    }

    override suspend fun markAllRead() {
        maybeFail()
        items.replaceAll { it.copy(read = true) }
    }

    override suspend fun delete(id: String) {
        maybeFail()
        items.removeAll { it.id == id }
    }

    override fun newItems(sinceMillis: Long): Flow<List<AppNotification>> = live

    override suspend fun newAnnouncements(limit: Long): List<Notice> = announcements.take(limit.toInt())

    override suspend fun newAnnouncementCount(): Long = announcements.size.toLong()

    override suspend fun markAnnouncementsSeen() {
        seenCalls++
        announcements = emptyList()
    }
}

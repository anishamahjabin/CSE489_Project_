package com.campusconnect.app.data.repository.local

import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.data.repository.NotificationRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import org.json.JSONObject

/**
 * Phone-only [NotificationRepository]: items are kept per user in [LocalStore]. On one phone
 * only one person is signed in, so items for them appear when they sign in again; the "live"
 * flow simply checks the store every few seconds.
 */
class LocalNotificationRepository(private val store: LocalStore) : NotificationRepository {

    private fun uid(): String = checkNotNull(store.sessionUid) { "Not signed in" }

    override suspend fun enqueue(
        toUid: String,
        type: String,
        title: String,
        body: String,
        route: String,
        args: Map<String, String>
    ) {
        val fromUid = store.sessionUid ?: return
        store.update { data -> LocalNotifications.add(data, fromUid, toUid, type, title, body, route, args) }
    }

    private suspend fun all(): List<AppNotification> {
        val uid = uid()
        return store.read { data -> data.section(LocalStore.NOTIFICATIONS).entries(uid).map { (id, json) -> json.toItem(id) } }
            .sortedByDescending { it.createdAt }
    }

    override suspend fun getPage(cursor: Any?, pageSize: Int): Page<AppNotification> {
        val all = all()
        val start = cursor as? Int ?: 0
        val items = all.drop(start).take(pageSize)
        val next = start + items.size
        return Page(items, if (next < all.size) next else null)
    }

    override suspend fun unreadCount(): Long = all().count { !it.read }.toLong()

    override suspend fun markRead(id: String) = setRead { it == id }

    override suspend fun markAllRead() = setRead { true }

    private suspend fun setRead(which: (String) -> Boolean) {
        val uid = uid()
        store.update { data ->
            val mine = data.section(LocalStore.NOTIFICATIONS).section(uid)
            mine.keys().asSequence().toList().filter(which).forEach { mine.getJSONObject(it).put("read", true) }
        }
    }

    override suspend fun delete(id: String) {
        val uid = uid()
        store.update { data -> data.section(LocalStore.NOTIFICATIONS).section(uid).remove(id) }
    }

    override fun newItems(sinceMillis: Long): Flow<List<AppNotification>> = flow {
        while (true) {
            emit(all().filter { !it.read && (it.createdAt?.toDate()?.time ?: 0) > sinceMillis }
                .take(NotificationRepository.LIVE_LIMIT.toInt()))
            delay(POLL_MS)
        }
    }.distinctUntilChanged()

    override suspend fun newAnnouncements(limit: Long): List<Notice> {
        val seenAt = seenAt()
        return store.read { data -> data.entries(LocalStore.NOTICES).map { (id, json) -> json.toNotice(id) } }
            .filter { (it.createdAt?.toDate()?.time ?: 0) > seenAt }
            .sortedByDescending { it.createdAt }
            .take(limit.toInt())
    }

    override suspend fun newAnnouncementCount(): Long = newAnnouncements(Long.MAX_VALUE).size.toLong()

    override suspend fun markAnnouncementsSeen() {
        val uid = uid()
        store.update { data -> data.section(LocalStore.USERS).optJSONObject(uid)?.put(KEY_SEEN, System.currentTimeMillis()) }
    }

    /** Never opened: the account's creation time. */
    private suspend fun seenAt(): Long {
        val uid = uid()
        return store.read { data ->
            val user = data.section(LocalStore.USERS).optJSONObject(uid)
            user?.optLong(KEY_SEEN, 0L)?.takeIf { it > 0 } ?: user?.optLong("createdAt", 0L) ?: 0L
        }
    }

    private fun JSONObject.toItem(id: String): AppNotification {
        val argsJson = optJSONObject("args") ?: JSONObject()
        return AppNotification(
            id = id,
            type = optString("type"),
            title = optString("title"),
            body = optString("body"),
            route = optString("route"),
            args = argsJson.keys().asSequence().associateWith { argsJson.optString(it) },
            read = optBoolean("read"),
            createdAt = time("createdAt"),
            fromUid = optString("fromUid")
        )
    }

    private companion object {
        const val KEY_SEEN = "lastAnnouncementsSeenAt"
        const val POLL_MS = 5_000L
    }
}

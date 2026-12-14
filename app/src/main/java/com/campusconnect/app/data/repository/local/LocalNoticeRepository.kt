package com.campusconnect.app.data.repository.local

import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.data.repository.NoticeRepository
import com.campusconnect.app.data.repository.pinnedFirst

/** Phone-only [NoticeRepository]: notices live in [LocalStore]. */
class LocalNoticeRepository(private val store: LocalStore) : NoticeRepository {

    override suspend fun getNotices(): List<Notice> = store.read { data ->
        data.entries(LocalStore.NOTICES).map { (id, n) -> n.toNotice(id) }
    }.sortedByDescending { it.createdAt }.pinnedFirst()

    override suspend fun getLatestNotices(limit: Long): List<Notice> = store.read { data ->
        data.entries(LocalStore.NOTICES).map { (id, n) -> n.toNotice(id) }
    }.sortedByDescending { it.createdAt }.take(limit.toInt())

    override suspend fun getPinnedNotices(limit: Long): List<Notice> =
        getNotices().filter { it.pinned }.take(limit.toInt())

    override suspend fun getNotice(id: String): Notice? = store.read { data ->
        data.optJSONObject(LocalStore.NOTICES)?.optJSONObject(id)?.toNotice(id)
    }
}

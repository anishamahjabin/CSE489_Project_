package com.campusconnect.app.data.repository

import com.campusconnect.app.data.model.Notice

/** Reads notices (read-only for students). */
interface NoticeRepository {

    /** All notices: pinned ones first, then newest first. */
    suspend fun getNotices(): List<Notice>

    /** One notice, or null if it was deleted. */
    suspend fun getNotice(id: String): Notice?
}

/** Pinned first; within each group keep newest first (sortedByDescending is stable). */
fun List<Notice>.pinnedFirst(): List<Notice> = sortedByDescending { it.pinned }

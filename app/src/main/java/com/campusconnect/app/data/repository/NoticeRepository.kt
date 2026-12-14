package com.campusconnect.app.data.repository

import com.campusconnect.app.data.model.Notice

/** Reads notices (read-only for students). */
interface NoticeRepository {

    /** All notices: pinned ones first, then newest first. */
    suspend fun getNotices(): List<Notice>

    /** The [limit] newest notices, newest first, pinned or not (the window that Search ranks). */
    suspend fun getLatestNotices(limit: Long): List<Notice>

    /** Up to [limit] pinned notices, newest first (Home screen carousel). */
    suspend fun getPinnedNotices(limit: Long): List<Notice>

    /** One notice, or null if it was deleted. */
    suspend fun getNotice(id: String): Notice?
}

/** Pinned first; within each group keep newest first (sortedByDescending is stable). */
fun List<Notice>.pinnedFirst(): List<Notice> = sortedByDescending { it.pinned }

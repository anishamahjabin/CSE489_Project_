package com.campusconnect.app.data.repository

import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.util.Constants
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

/**
 * Reads notices from the Firestore "notices" collection (read-only for students).
 *
 * When the device is offline, Firestore automatically returns the copy it cached
 * the last time; if nothing is cached yet it throws an UNAVAILABLE error.
 */
class NoticeRepository(private val firestore: FirebaseFirestore) {

    private val notices get() = firestore.collection(Constants.COLLECTION_NOTICES)

    /**
     * All notices: pinned ones first, then newest first.
     *
     * Firestore sorts by date (a single-field sort needs no extra index).
     * Pinned-first is done here on the device: sorting by two fields in Firestore
     * would require creating a composite index.
     */
    suspend fun getNotices(): List<Notice> {
        val newestFirst = notices
            .orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING)
            .get().await()
            .toObjects(Notice::class.java)
        // sortedByDescending is "stable": notices keep their date order within each group.
        return newestFirst.sortedByDescending { it.pinned }
    }

    /** One notice, or null if it was deleted. */
    suspend fun getNotice(id: String): Notice? =
        notices.document(id).get().await().toObject(Notice::class.java)
}

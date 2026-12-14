package com.campusconnect.app.data.repository.firebase

import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.data.repository.NoticeRepository
import com.campusconnect.app.data.repository.pinnedFirst
import com.campusconnect.app.util.Constants
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

/**
 * [NoticeRepository] backed by the Firestore "notices" collection.
 *
 * When the device is offline, Firestore automatically returns the copy it cached
 * the last time; if nothing is cached yet it throws an UNAVAILABLE error.
 */
class FirebaseNoticeRepository(private val firestore: FirebaseFirestore) : NoticeRepository {

    private val notices get() = firestore.collection(Constants.COLLECTION_NOTICES)

    /**
     * Firestore sorts by date (a single-field sort needs no extra index).
     * Pinned-first is done on the device: sorting by two fields in Firestore
     * would require creating a composite index.
     */
    override suspend fun getNotices(): List<Notice> =
        notices
            .orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING)
            .get().await()
            .requireServerOrCache()
            .toObjects(Notice::class.java)
            .pinnedFirst()

    override suspend fun getLatestNotices(limit: Long): List<Notice> =
        notices
            .orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING)
            .limit(limit)
            .get().await()
            .requireServerOrCache()
            .toObjects(Notice::class.java)

    /** Needs the composite index (pinned ASC, createdAt DESC) in firestore.indexes.json. */
    override suspend fun getPinnedNotices(limit: Long): List<Notice> =
        notices
            .whereEqualTo(Constants.FIELD_PINNED, true)
            .orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING)
            .limit(limit)
            .get().await()
            .requireServerOrCache()
            .toObjects(Notice::class.java)

    override suspend fun getNotice(id: String): Notice? =
        notices.document(id).get().await().toObject(Notice::class.java)
}

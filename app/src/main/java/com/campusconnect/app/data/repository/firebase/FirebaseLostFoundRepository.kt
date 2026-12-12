package com.campusconnect.app.data.repository.firebase

import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.model.Claim
import com.campusconnect.app.data.model.LostFoundDraft
import com.campusconnect.app.data.model.LostFoundFilter
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.data.model.Routes
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.LostFoundRepository
import com.campusconnect.app.data.repository.NotificationTexts
import com.campusconnect.app.data.repository.SaveResult
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.data.repository.firebase.NotificationWrites.addNotification
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.image.ImageLimits
import com.campusconnect.app.util.image.PreparedImages
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.WriteBatch
import kotlinx.coroutines.tasks.await

/**
 * [LostFoundRepository] backed by Firestore (lostFound + photos/claims subcollections).
 * Writes wait at most 10 s for the server (awaitOrQueuedOffline): offline they stay queued,
 * show at once from the local cache and sync when the phone is back online.
 */
class FirebaseLostFoundRepository(
    private val firestore: FirebaseFirestore,
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val texts: NotificationTexts
) : LostFoundRepository {

    private val posts get() = firestore.collection(Constants.COLLECTION_LOST_FOUND)
    private fun photos(postId: String) = posts.document(postId).collection(Constants.COLLECTION_PHOTOS)
    private fun claims(postId: String) = posts.document(postId).collection(Constants.COLLECTION_CLAIMS)

    private fun requireUid(): String = authRepository.currentUserId ?: throw IllegalStateException("Not signed in")

    /** Composite indexes for these queries are in firestore.indexes.json. */
    override suspend fun getPosts(filter: LostFoundFilter, cursor: Any?, pageSize: Int): Page<LostFoundPost> {
        var query: Query = posts.whereEqualTo(FIELD_TYPE, filter.type)
        filter.category?.let { query = query.whereEqualTo(FIELD_CATEGORY, it) }
        filter.locationName?.let { query = query.whereEqualTo(FIELD_LOCATION, it) }
        query = query.orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING).limit(pageSize.toLong())
        if (cursor is DocumentSnapshot) query = query.startAfter(cursor)

        val snapshot = query.get().await()
        if (cursor == null) snapshot.requireServerOrCache()
        val items = snapshot.documents.mapNotNull { it.toObject(LostFoundPost::class.java) }
        val next = if (snapshot.size() < pageSize) null else snapshot.documents.last()
        return Page(items, next)
    }

    override suspend fun getPost(id: String): LostFoundPost? =
        posts.document(id).get().await().toObject(LostFoundPost::class.java)

    override suspend fun getPhotos(postId: String): List<String> =
        photos(postId).orderBy(FIELD_INDEX).get().await().documents.mapNotNull { it.getString(FIELD_DATA) }

    override suspend fun getMatchCandidates(post: LostFoundPost, limit: Int): List<LostFoundPost> {
        val otherType = if (post.isFound) LostFoundPost.TYPE_LOST else LostFoundPost.TYPE_FOUND
        return posts.whereEqualTo(FIELD_TYPE, otherType)
            .whereIn(FIELD_STATUS, listOf(LostFoundPost.STATUS_OPEN, LostFoundPost.STATUS_CLAIM_PENDING))
            .orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING)
            .limit(limit.toLong())
            .get().await()
            .documents.mapNotNull { it.toObject(LostFoundPost::class.java) }
    }

    override suspend fun createPost(draft: LostFoundDraft, images: PreparedImages): SaveResult {
        val uid = requireUid()
        val ownerName = userRepository.getUser(uid)?.name.orEmpty()
        val ref = posts.document()
        val batch = firestore.batch()
        batch.set(ref, draftFields(draft) + mapOf(
            FIELD_TYPE to draft.type,
            "ownerUid" to uid,
            "ownerName" to ownerName,
            FIELD_STATUS to LostFoundPost.STATUS_OPEN,
            "thumbBase64" to images.thumbBase64,
            "photoCount" to images.photoCount,
            Constants.FIELD_CREATED_AT to FieldValue.serverTimestamp(),
            FIELD_UPDATED_AT to FieldValue.serverTimestamp()
        ))
        writePhotos(batch, ref, images, previousCount = 0)
        return SaveResult(ref.id, batch.commit().awaitOrQueuedOffline())
    }

    override suspend fun updatePost(id: String, draft: LostFoundDraft, images: PreparedImages?): SaveResult {
        val ref = posts.document(id)
        val previousCount = if (images != null) getPost(id)?.photoCount ?: ImageLimits.MAX_PHOTOS else 0
        val batch = firestore.batch()
        val fields = draftFields(draft).toMutableMap<String, Any>()
        fields[FIELD_UPDATED_AT] = FieldValue.serverTimestamp()
        if (images != null) {
            fields["thumbBase64"] = images.thumbBase64
            fields["photoCount"] = images.photoCount
            writePhotos(batch, ref, images, previousCount)
        }
        batch.update(ref, fields)
        return SaveResult(id, batch.commit().awaitOrQueuedOffline())
    }

    override suspend fun markReturned(post: LostFoundPost) {
        val uid = requireUid()
        val pending = if (post.isFound) getClaims(post.id).filter { it.status == Claim.STATUS_PENDING } else emptyList()
        val batch = firestore.batch()
        pending.forEach { decide(batch, uid, post, it.claimantUid, approve = false) }
        batch.update(posts.document(post.id), FIELD_STATUS, LostFoundPost.STATUS_RETURNED,
            FIELD_UPDATED_AT, FieldValue.serverTimestamp())
        batch.commit().awaitOrQueuedOffline()
    }

    override suspend fun deletePost(id: String) {
        val ref = posts.document(id)
        val photoDocs = photos(id).get().await().documents
        val claimDocs = claims(id).get().await().documents
        val batch = firestore.batch()
        (photoDocs + claimDocs).forEach { batch.delete(it.reference) }
        batch.delete(ref)
        batch.commit().awaitOrQueuedOffline()
    }

    override suspend fun getMyClaim(postId: String): Claim? =
        claims(postId).document(requireUid()).get().await().toObject(Claim::class.java)

    override suspend fun getClaims(postId: String): List<Claim> =
        claims(postId).orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING)
            .get().await().documents.mapNotNull { it.toObject(Claim::class.java) }

    override suspend fun submitClaim(post: LostFoundPost, answer: String) {
        val uid = requireUid()
        val name = userRepository.getUser(uid)?.name.orEmpty()
        val text = texts.claimReceived(post.title, name)
        firestore.batch()
            .set(claims(post.id).document(uid), mapOf(
                "claimantUid" to uid,
                "claimantName" to name,
                "answer" to answer.trim(),
                FIELD_STATUS to Claim.STATUS_PENDING,
                Constants.FIELD_CREATED_AT to FieldValue.serverTimestamp()
            ))
            .update(posts.document(post.id), mapOf(
                FIELD_STATUS to LostFoundPost.STATUS_CLAIM_PENDING,
                FIELD_UPDATED_AT to FieldValue.serverTimestamp()
            ))
            .addNotification(firestore, uid, post.ownerUid, AppNotification.Types.CLAIM_RECEIVED,
                text.title, text.body, Routes.LOST_FOUND, mapOf(Routes.ARG_ID to post.id))
            .commit().awaitOrQueuedOffline()
    }

    override suspend fun decideClaim(post: LostFoundPost, claimantUid: String, approve: Boolean) {
        val uid = requireUid()
        val all = getClaims(post.id)
        val batch = firestore.batch()
        decide(batch, uid, post, claimantUid, approve)
        val otherPending = all.filter { it.claimantUid != claimantUid && it.status == Claim.STATUS_PENDING }
        val postRef = posts.document(post.id)
        if (approve) {
            // The item is back with its owner: close the post and turn the other claims down.
            otherPending.forEach { decide(batch, uid, post, it.claimantUid, approve = false) }
            batch.update(postRef, FIELD_STATUS, LostFoundPost.STATUS_RETURNED, FIELD_UPDATED_AT, FieldValue.serverTimestamp())
        } else if (otherPending.isEmpty()) {
            batch.update(postRef, FIELD_STATUS, LostFoundPost.STATUS_OPEN, FIELD_UPDATED_AT, FieldValue.serverTimestamp())
        }
        batch.commit().awaitOrQueuedOffline()
    }

    private fun decide(batch: WriteBatch, ownerUid: String, post: LostFoundPost, claimantUid: String, approve: Boolean) {
        batch.update(claims(post.id).document(claimantUid), mapOf(
            FIELD_STATUS to if (approve) Claim.STATUS_APPROVED else Claim.STATUS_REJECTED,
            "decidedAt" to FieldValue.serverTimestamp()
        ))
        val text = if (approve) texts.claimApproved(post.title) else texts.claimRejected(post.title)
        val type = if (approve) AppNotification.Types.CLAIM_APPROVED else AppNotification.Types.CLAIM_REJECTED
        batch.addNotification(firestore, ownerUid, claimantUid, type, text.title, text.body,
            Routes.LOST_FOUND, mapOf(Routes.ARG_ID to post.id))
    }

    /** The fields the owner can edit. The proof question only exists on found posts. */
    private fun draftFields(draft: LostFoundDraft): Map<String, Any> = mapOf(
        "title" to draft.title.trim(),
        "description" to draft.description.trim(),
        FIELD_CATEGORY to draft.category,
        FIELD_LOCATION to draft.locationName,
        "eventDate" to draft.eventDate,
        "proofQuestion" to if (draft.type == LostFoundPost.TYPE_FOUND) draft.proofQuestion.trim() else ""
    )

    /** Photo n goes to photos/{n}; photos that are no longer used are deleted. */
    private fun writePhotos(batch: WriteBatch, post: DocumentReference, images: PreparedImages, previousCount: Int) {
        images.photosBase64.forEachIndexed { index, data ->
            batch.set(post.collection(Constants.COLLECTION_PHOTOS).document(index.toString()),
                mapOf(FIELD_DATA to data, FIELD_INDEX to index))
        }
        for (index in images.photoCount until maxOf(previousCount, images.photoCount)) {
            batch.delete(post.collection(Constants.COLLECTION_PHOTOS).document(index.toString()))
        }
    }

    private companion object {
        const val FIELD_TYPE = "type"
        const val FIELD_STATUS = "status"
        const val FIELD_CATEGORY = "category"
        const val FIELD_LOCATION = "locationName"
        const val FIELD_UPDATED_AT = "updatedAt"
        const val FIELD_DATA = "data"
        const val FIELD_INDEX = "index"
    }
}

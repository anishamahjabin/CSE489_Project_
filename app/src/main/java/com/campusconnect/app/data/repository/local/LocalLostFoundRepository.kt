package com.campusconnect.app.data.repository.local

import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.model.Claim
import com.campusconnect.app.data.model.LostFoundDraft
import com.campusconnect.app.data.model.LostFoundFilter
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.data.model.Routes
import com.campusconnect.app.data.repository.LostFoundRepository
import com.campusconnect.app.data.repository.NotificationTexts
import com.campusconnect.app.data.repository.SaveResult
import com.campusconnect.app.util.image.PreparedImages
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * Phone-only [LostFoundRepository]. Each post is one JSON object in [LocalStore] with its
 * photos ("photos" array) and claims ("claims" object) inside, so a delete removes everything.
 */
class LocalLostFoundRepository(
    private val store: LocalStore,
    private val texts: NotificationTexts
) : LostFoundRepository {

    private fun requireUid(): String = store.sessionUid ?: throw IllegalStateException("Not signed in")

    override suspend fun getPosts(filter: LostFoundFilter, cursor: Any?, pageSize: Int): Page<LostFoundPost> =
        store.read { data ->
            val all = data.entries(LocalStore.LOST_FOUND).map { (id, json) -> json.toLostFoundPost(id) }
                .filter { it.type == filter.type }
                .filter { filter.category == null || it.category == filter.category }
                .filter { filter.locationName == null || it.locationName == filter.locationName }
                .sortedByDescending { it.createdAt }
            pageOf(all, cursor, pageSize)
        }

    override suspend fun getPost(id: String): LostFoundPost? = store.read { data ->
        data.optJSONObject(LocalStore.LOST_FOUND)?.optJSONObject(id)?.toLostFoundPost(id)
    }

    override suspend fun getRecentPosts(limit: Int): List<LostFoundPost> = store.read { data ->
        data.entries(LocalStore.LOST_FOUND).map { (id, json) -> json.toLostFoundPost(id) }
            .sortedByDescending { it.createdAt }.take(limit)
    }

    override suspend fun getPhotos(postId: String): List<String> = store.read { data ->
        val photos = data.optJSONObject(LocalStore.LOST_FOUND)?.optJSONObject(postId)?.optJSONArray(PHOTOS)
            ?: return@read emptyList()
        (0 until photos.length()).map { photos.getString(it) }
    }

    override suspend fun getMatchCandidates(post: LostFoundPost, limit: Int): List<LostFoundPost> =
        store.read { data ->
            data.entries(LocalStore.LOST_FOUND).map { (id, json) -> json.toLostFoundPost(id) }
                .filter { it.type != post.type && !it.isReturned }
                .sortedByDescending { it.createdAt }
                .take(limit)
        }

    override suspend fun createPost(draft: LostFoundDraft, images: PreparedImages): SaveResult {
        val uid = requireUid()
        val id = UUID.randomUUID().toString()
        store.update { data ->
            val ownerName = data.optJSONObject(LocalStore.USERS)?.optJSONObject(uid)?.optString("name").orEmpty()
            val now = System.currentTimeMillis()
            val json = JSONObject()
                .put("type", draft.type)
                .put("ownerUid", uid)
                .put("ownerName", ownerName)
                .put("status", LostFoundPost.STATUS_OPEN)
                .put("createdAt", now)
            applyDraft(json, draft, now)
            applyImages(json, images)
            data.section(LocalStore.LOST_FOUND).put(id, json)
        }
        return SaveResult(id, confirmed = true)
    }

    override suspend fun updatePost(id: String, draft: LostFoundDraft, images: PreparedImages?): SaveResult {
        store.update { data ->
            val json = ownPost(data, id)
            applyDraft(json, draft, System.currentTimeMillis())
            if (images != null) applyImages(json, images)
        }
        return SaveResult(id, confirmed = true)
    }

    override suspend fun markReturned(post: LostFoundPost) {
        val uid = requireUid()
        store.update { data ->
            val json = ownPost(data, post.id)
            val claims = json.section(CLAIMS)
            claims.keys().asSequence().toList()
                .filter { claims.getJSONObject(it).optString("status") == Claim.STATUS_PENDING }
                .forEach { claimant -> rejectClaim(data, claims, uid, post, claimant) }
            json.put("status", LostFoundPost.STATUS_RETURNED).put("updatedAt", System.currentTimeMillis())
        }
    }

    /** Turns down [claimant]'s claim and notifies them. */
    private fun rejectClaim(data: JSONObject, claims: JSONObject, ownerUid: String, post: LostFoundPost, claimant: String) {
        claims.optJSONObject(claimant)
            ?.put("status", Claim.STATUS_REJECTED)
            ?.put("decidedAt", System.currentTimeMillis()) ?: return
        val text = texts.claimRejected(post.title)
        LocalNotifications.add(data, ownerUid, claimant, AppNotification.Types.CLAIM_REJECTED, text.title, text.body,
            Routes.LOST_FOUND, mapOf(Routes.ARG_ID to post.id))
    }

    override suspend fun deletePost(id: String) {
        store.update { data ->
            ownPost(data, id)
            data.section(LocalStore.LOST_FOUND).remove(id)
        }
    }

    override suspend fun getMyClaim(postId: String): Claim? {
        val uid = requireUid()
        return store.read { data ->
            data.optJSONObject(LocalStore.LOST_FOUND)?.optJSONObject(postId)
                ?.optJSONObject(CLAIMS)?.optJSONObject(uid)?.toClaim(uid)
        }
    }

    override suspend fun getClaims(postId: String): List<Claim> = store.read { data ->
        val post = data.optJSONObject(LocalStore.LOST_FOUND)?.optJSONObject(postId) ?: return@read emptyList()
        post.entries(CLAIMS).map { (uid, json) -> json.toClaim(uid) }.sortedByDescending { it.createdAt }
    }

    override suspend fun submitClaim(post: LostFoundPost, answer: String) {
        val uid = requireUid()
        store.update { data ->
            val json = data.section(LocalStore.LOST_FOUND).optJSONObject(post.id)
                ?: throw NoSuchElementException("Post not found")
            val claims = json.section(CLAIMS)
            check(!claims.has(uid)) { "Already claimed" }
            val name = data.optJSONObject(LocalStore.USERS)?.optJSONObject(uid)?.optString("name").orEmpty()
            claims.put(uid, JSONObject()
                .put("claimantName", name)
                .put("answer", answer.trim())
                .put("status", Claim.STATUS_PENDING)
                .put("createdAt", System.currentTimeMillis()))
            json.put("status", LostFoundPost.STATUS_CLAIM_PENDING).put("updatedAt", System.currentTimeMillis())
            val text = texts.claimReceived(post.title, name)
            LocalNotifications.add(data, uid, post.ownerUid, AppNotification.Types.CLAIM_RECEIVED,
                text.title, text.body, Routes.LOST_FOUND, mapOf(Routes.ARG_ID to post.id))
        }
    }

    override suspend fun decideClaim(post: LostFoundPost, claimantUid: String, approve: Boolean) {
        val uid = requireUid()
        store.update { data ->
            val json = ownPost(data, post.id)
            val claims = json.section(CLAIMS)
            fun decide(claimant: String, approved: Boolean) {
                claims.optJSONObject(claimant)
                    ?.put("status", if (approved) Claim.STATUS_APPROVED else Claim.STATUS_REJECTED)
                    ?.put("decidedAt", System.currentTimeMillis()) ?: return
                val text = if (approved) texts.claimApproved(post.title) else texts.claimRejected(post.title)
                val type = if (approved) AppNotification.Types.CLAIM_APPROVED else AppNotification.Types.CLAIM_REJECTED
                LocalNotifications.add(data, uid, claimant, type, text.title, text.body,
                    Routes.LOST_FOUND, mapOf(Routes.ARG_ID to post.id))
            }
            decide(claimantUid, approve)
            val otherPending = claims.keys().asSequence()
                .filter { it != claimantUid && claims.getJSONObject(it).optString("status") == Claim.STATUS_PENDING }
                .toList()
            if (approve) {
                otherPending.forEach { decide(it, false) }
                json.put("status", LostFoundPost.STATUS_RETURNED)
            } else if (otherPending.isEmpty()) {
                json.put("status", LostFoundPost.STATUS_OPEN)
            }
            json.put("updatedAt", System.currentTimeMillis())
        }
    }

    /** The signed-in user's post [id] (throws if it does not exist or belongs to someone else). */
    private fun ownPost(data: JSONObject, id: String): JSONObject {
        val json = data.section(LocalStore.LOST_FOUND).optJSONObject(id) ?: throw NoSuchElementException("Post not found")
        check(json.optString("ownerUid") == requireUid()) { "Not your post" }
        return json
    }

    private fun applyDraft(json: JSONObject, draft: LostFoundDraft, now: Long) {
        json.put("title", draft.title.trim())
            .put("description", draft.description.trim())
            .put("category", draft.category)
            .put("locationName", draft.locationName)
            .putTime("eventDate", draft.eventDate)
            .put("proofQuestion", if (json.optString("type", draft.type) == LostFoundPost.TYPE_FOUND) draft.proofQuestion.trim() else "")
            .put("updatedAt", now)
    }

    private fun applyImages(json: JSONObject, images: PreparedImages) {
        json.put("thumbBase64", images.thumbBase64)
            .put("photoCount", images.photoCount)
            .put(PHOTOS, JSONArray(images.photosBase64))
    }

    private companion object {
        const val PHOTOS = "photos"
        const val CLAIMS = "claims"
    }
}

internal fun JSONObject.toLostFoundPost(id: String) = LostFoundPost(
    id = id, type = optString("type"), title = optString("title"), description = optString("description"),
    category = optString("category"), locationName = optString("locationName"), eventDate = time("eventDate"),
    ownerUid = optString("ownerUid"), ownerName = optString("ownerName"), status = optString("status"),
    proofQuestion = optString("proofQuestion"), thumbBase64 = optString("thumbBase64"),
    photoCount = optInt("photoCount"), createdAt = time("createdAt"), updatedAt = time("updatedAt")
)

internal fun JSONObject.toClaim(uid: String) = Claim(
    claimantUid = uid, claimantName = optString("claimantName"), answer = optString("answer"),
    status = optString("status"), createdAt = time("createdAt"), decidedAt = time("decidedAt")
)

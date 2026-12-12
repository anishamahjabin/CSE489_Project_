package com.campusconnect.app.testutil

import com.campusconnect.app.data.model.Claim
import com.campusconnect.app.data.model.LostFoundDraft
import com.campusconnect.app.data.model.LostFoundFilter
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.data.repository.LostFoundRepository
import com.campusconnect.app.data.repository.SaveResult
import com.campusconnect.app.util.image.PreparedImages
import com.google.firebase.Timestamp
import kotlinx.coroutines.CompletableDeferred

/** In-memory [LostFoundRepository] for ViewModel tests. [currentUid] plays the signed-in user. */
class FakeLostFoundRepository(var currentUid: String = "me") : LostFoundRepository {

    val posts = linkedMapOf<String, LostFoundPost>()
    val photos = mutableMapOf<String, List<String>>()
    val claims = mutableMapOf<String, MutableMap<String, Claim>>()

    /** Set to make the next calls fail. */
    var failWith: Exception? = null
    /** Set to make only the claim reads fail (offline, not cached). */
    var failClaimReadsWith: Exception? = null
    /** When set, getPosts waits for it (to test a filter change during a load). */
    var gate: CompletableDeferred<Unit>? = null

    val requestedFilters = mutableListOf<LostFoundFilter>()
    var created: Pair<LostFoundDraft, PreparedImages>? = null
    var updated: Triple<String, LostFoundDraft, PreparedImages?>? = null
    var confirmSaves = true

    private fun maybeFail() {
        failWith?.let { throw it }
    }

    override suspend fun getPosts(filter: LostFoundFilter, cursor: Any?, pageSize: Int): Page<LostFoundPost> {
        requestedFilters += filter
        gate?.await()
        maybeFail()
        val all = posts.values
            .filter { it.type == filter.type }
            .filter { filter.category == null || it.category == filter.category }
            .filter { filter.locationName == null || it.locationName == filter.locationName }
        val start = cursor as? Int ?: 0
        val items = all.drop(start).take(pageSize)
        val next = start + items.size
        return Page(items, if (next < all.size) next else null)
    }

    override suspend fun getPost(id: String): LostFoundPost? {
        maybeFail()
        return posts[id]
    }

    override suspend fun getRecentPosts(limit: Int): List<LostFoundPost> =
        posts.values.sortedByDescending { it.createdAt }.take(limit)

    override suspend fun getPhotos(postId: String): List<String> = photos[postId].orEmpty()

    override suspend fun getMatchCandidates(post: LostFoundPost, limit: Int): List<LostFoundPost> =
        posts.values.filter { it.type != post.type && !it.isReturned }.take(limit)

    override suspend fun createPost(draft: LostFoundDraft, images: PreparedImages): SaveResult {
        maybeFail()
        created = draft to images
        val id = "new-${posts.size + 1}"
        posts[id] = LostFoundPost(id = id, type = draft.type, title = draft.title, ownerUid = currentUid)
        return SaveResult(id, confirmSaves)
    }

    override suspend fun updatePost(id: String, draft: LostFoundDraft, images: PreparedImages?): SaveResult {
        maybeFail()
        updated = Triple(id, draft, images)
        return SaveResult(id, confirmSaves)
    }

    override suspend fun markReturned(post: LostFoundPost) {
        maybeFail()
        claims[post.id]?.replaceAll { _, claim ->
            if (claim.status == Claim.STATUS_PENDING) claim.copy(status = Claim.STATUS_REJECTED) else claim
        }
        posts[post.id] = posts.getValue(post.id).copy(status = LostFoundPost.STATUS_RETURNED)
    }

    override suspend fun deletePost(id: String) {
        maybeFail()
        posts.remove(id)
    }

    override suspend fun getMyClaim(postId: String): Claim? {
        failClaimReadsWith?.let { throw it }
        return claims[postId]?.get(currentUid)
    }

    override suspend fun getClaims(postId: String): List<Claim> {
        failClaimReadsWith?.let { throw it }
        return claims[postId]?.values?.toList().orEmpty()
    }

    override suspend fun submitClaim(post: LostFoundPost, answer: String) {
        maybeFail()
        claims.getOrPut(post.id) { mutableMapOf() }[currentUid] =
            Claim(claimantUid = currentUid, claimantName = "Me", answer = answer, status = Claim.STATUS_PENDING, createdAt = Timestamp.now())
        posts[post.id] = posts.getValue(post.id).copy(status = LostFoundPost.STATUS_CLAIM_PENDING)
    }

    override suspend fun decideClaim(post: LostFoundPost, claimantUid: String, approve: Boolean) {
        maybeFail()
        val postClaims = claims.getValue(post.id)
        postClaims[claimantUid] = postClaims.getValue(claimantUid)
            .copy(status = if (approve) Claim.STATUS_APPROVED else Claim.STATUS_REJECTED)
        if (approve) posts[post.id] = posts.getValue(post.id).copy(status = LostFoundPost.STATUS_RETURNED)
    }
}

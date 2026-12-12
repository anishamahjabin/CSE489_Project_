package com.campusconnect.app.data.repository

import com.campusconnect.app.data.model.Claim
import com.campusconnect.app.data.model.LostFoundDraft
import com.campusconnect.app.data.model.LostFoundFilter
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.util.image.PreparedImages

/** Lost & Found posts, their photos and claims. All functions throw on failure. */
interface LostFoundRepository {

    /** Newest first, [Page.DEFAULT_SIZE] at a time. Pass the previous page's cursor for the next one. */
    suspend fun getPosts(filter: LostFoundFilter, cursor: Any? = null, pageSize: Int = Page.DEFAULT_SIZE): Page<LostFoundPost>

    suspend fun getPost(id: String): LostFoundPost?

    /** The newest posts of both types (Home), any status. */
    suspend fun getRecentPosts(limit: Int): List<LostFoundPost>

    /** The full photos (Base64 JPEG), in order. */
    suspend fun getPhotos(postId: String): List<String>

    /**
     * Recent posts of the OTHER type that are not returned yet (match candidates for [post]),
     * newest first.
     */
    suspend fun getMatchCandidates(post: LostFoundPost, limit: Int = MATCH_CANDIDATES): List<LostFoundPost>

    /**
     * Creates a post with its photos in one batch. Returns the new id and whether the server
     * confirmed it (false = saved offline, uploads later).
     */
    suspend fun createPost(draft: LostFoundDraft, images: PreparedImages): SaveResult

    /** Updates the owner's post. [images] null = keep the current photos. */
    suspend fun updatePost(id: String, draft: LostFoundDraft, images: PreparedImages?): SaveResult

    /** The owner closes the post. Pending claims are turned down (and their claimants notified). */
    suspend fun markReturned(post: LostFoundPost)

    /** Deletes the post, its photos and its claims. */
    suspend fun deletePost(id: String)

    /** The signed-in user's claim on [postId], or null. */
    suspend fun getMyClaim(postId: String): Claim?

    /** All claims on the owner's post, newest first. */
    suspend fun getClaims(postId: String): List<Claim>

    /** "This is mine": creates the claim and sets the post to claim_pending; notifies the owner. */
    suspend fun submitClaim(post: LostFoundPost, answer: String)

    /**
     * The owner approves or rejects a claim. Approving marks the post returned and rejects the
     * other pending claims; rejecting the last pending claim reopens the post. Claimants are notified.
     */
    suspend fun decideClaim(post: LostFoundPost, claimantUid: String, approve: Boolean)

    companion object {
        const val MATCH_CANDIDATES = 50
    }
}

/** Result of a save: the document id, and false in [confirmed] when it was queued offline. */
data class SaveResult(val id: String, val confirmed: Boolean)

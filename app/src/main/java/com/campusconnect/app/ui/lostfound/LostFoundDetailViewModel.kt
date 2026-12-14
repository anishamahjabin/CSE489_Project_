package com.campusconnect.app.ui.lostfound

import androidx.annotation.StringRes
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Chat
import com.campusconnect.app.data.model.ChatStart
import com.campusconnect.app.data.model.Claim
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.data.model.PublicProfile
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.ChatRepository
import com.campusconnect.app.data.repository.LostFoundRepository
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.ui.Router
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.MatchScorer
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.PostValidators
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/**
 * One Lost & Found post: details, photos, the poster's card, claims and match suggestions,
 * plus the actions (claim, approve/reject, mark returned, delete).
 */
class LostFoundDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: LostFoundRepository,
    private val userRepository: UserRepository,
    authRepository: AuthRepository,
    private val chats: ChatRepository
) : ViewModel() {

    val postId: String = savedStateHandle[Router.ARG_POST_ID] ?: ""
    private val myUid: String? = authRepository.currentUserId

    /** Everything the screen needs except the slower extras (photos, owner card, matches). */
    data class Detail(
        val post: LostFoundPost,
        val isOwner: Boolean,
        /** The signed-in user's claim (non-owners, found posts). */
        val myClaim: Claim?,
        /** All claims (owner only, found posts). */
        val claims: List<Claim>,
        /**
         * False when the claims could not be loaded (offline, never cached). The post is still
         * shown, but nobody can claim until it is known whether they already did.
         */
        val claimsKnown: Boolean = true
    ) {
        /** "This is mine" is offered to others on found posts that are not returned and not claimed by them yet. */
        val canClaim: Boolean get() = claimsKnown && !isOwner && post.isFound && !post.isReturned && myClaim == null
    }

    private val _state = MutableLiveData<UiState<Detail>>()
    val state: LiveData<UiState<Detail>> = _state

    private val _photos = MutableLiveData<List<String>>()
    /** Full photos (Base64). Until they arrive the screen shows the thumbnail. */
    val photos: LiveData<List<String>> = _photos

    private val _owner = MutableLiveData<PublicProfile?>()
    val owner: LiveData<PublicProfile?> = _owner

    private val _matches = MutableLiveData<List<MatchScorer.Match<LostFoundPost>>>(emptyList())
    val matches: LiveData<List<MatchScorer.Match<LostFoundPost>>> = _matches

    private val _busy = MutableLiveData(false)
    /** True while an action (claim, decision, delete...) is running. */
    val busy: LiveData<Boolean> = _busy

    private val _message = MutableLiveData<OneShot<Int>>()
    val message: LiveData<OneShot<Int>> = _message

    private val _closed = MutableLiveData<OneShot<Unit>>()
    /** Fires after the post was deleted: the screen closes. */
    val closed: LiveData<OneShot<Unit>> = _closed

    private val current: Detail? get() = (_state.value as? UiState.Success)?.data
    private var extrasLoaded = false

    init {
        load()
    }

    /** Loads (or reloads after an action) the post. [quiet] keeps the current content on screen. */
    fun load(quiet: Boolean = false) {
        if (!quiet) _state.value = UiState.Loading
        viewModelScope.launch {
            try {
                val post = repository.getPost(postId)
                if (post == null) {
                    _state.value = UiState.Error(R.string.error_not_found)
                    return@launch
                }
                val isOwner = post.ownerUid == myUid
                // Offline, a claim document that was never cached cannot be read: show the post anyway.
                val myClaim = if (!isOwner && post.isFound) attempt { repository.getMyClaim(post.id) } else Result.success(null)
                val claims = if (isOwner && post.isFound) attempt { repository.getClaims(post.id) } else Result.success(emptyList())
                _state.value = UiState.Success(Detail(
                    post, isOwner, myClaim.getOrNull(), claims.getOrDefault(emptyList()),
                    claimsKnown = myClaim.isSuccess && claims.isSuccess
                ))
                if (!extrasLoaded) {
                    extrasLoaded = true
                    loadExtras(post)
                } else {
                    loadMatches(post)
                }
            } catch (e: Exception) {
                if (quiet && current != null) _message.value = OneShot(ErrorMessages.forData(e))
                else _state.value = UiState.Error(ErrorMessages.forData(e))
            }
        }
    }

    /** Like runCatching, but never swallows coroutine cancellation. */
    private suspend fun <T> attempt(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Photos, the owner's public profile and match suggestions; each may fail on its own. */
    private fun loadExtras(post: LostFoundPost) {
        if (post.photoCount > 0) viewModelScope.launch {
            runCatching { repository.getPhotos(post.id) }.onSuccess { _photos.value = it }
        }
        viewModelScope.launch {
            _owner.value = runCatching { userRepository.getPublicProfile(post.ownerUid) }.getOrNull()
        }
        loadMatches(post)
    }

    private fun loadMatches(post: LostFoundPost) {
        if (post.isReturned) {
            _matches.value = emptyList()
            return
        }
        viewModelScope.launch {
            val candidates = runCatching { repository.getMatchCandidates(post) }.getOrDefault(emptyList())
            _matches.value = MatchScorer.topMatches(post.toMatchCandidate(), candidates) { it.toMatchCandidate() }
        }
    }

    /** "This is mine" with the answer to the proof question. */
    fun submitClaim(answer: String) {
        val detail = current ?: return
        if (!detail.canClaim || PostValidators.claimAnswer(answer) != null) return
        runAction(R.string.lf_claim_sent) { repository.submitClaim(detail.post, answer) }
    }

    fun decideClaim(claimantUid: String, approve: Boolean) {
        val detail = current ?: return
        if (!detail.isOwner) return
        runAction(if (approve) R.string.lf_claim_approved_message else R.string.lf_claim_rejected_message) {
            repository.decideClaim(detail.post, claimantUid, approve)
            if (approve) postClaimApprovedMessage(detail, claimantUid)
        }
    }

    /**
     * Approved: a system message in the conversation with the claimant ("Claim approved for …"),
     * so the two can arrange the hand-over. Best effort: the approval itself already succeeded.
     */
    private suspend fun postClaimApprovedMessage(detail: Detail, claimantUid: String) {
        val post = detail.post
        val claimantName = detail.claims.firstOrNull { it.claimantUid == claimantUid }?.claimantName.orEmpty()
        val start = ChatStart(
            Chat.CONTEXT_LOST_FOUND, post.id, post.title, post.thumbBase64,
            post.ownerUid, post.ownerName, claimantUid, claimantName
        )
        try {
            chats.postClaimApproved(start)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Offline or not allowed: the claimant still gets the "claim approved" notification.
        }
    }

    fun markReturned() {
        val detail = current ?: return
        if (!detail.isOwner || detail.post.isReturned) return
        runAction(R.string.lf_marked_returned) { repository.markReturned(detail.post) }
    }

    fun delete() {
        val detail = current ?: return
        if (!detail.isOwner || _busy.value == true) return
        _busy.value = true
        viewModelScope.launch {
            try {
                repository.deletePost(detail.post.id)
                ContentChanges.bump(ContentChanges.Topic.LOST_FOUND)
                _closed.value = OneShot(Unit)
            } catch (e: Exception) {
                _message.value = OneShot(ErrorMessages.forData(e))
            } finally {
                _busy.value = false
            }
        }
    }

    /** Runs [action], then shows [successMessage] and reloads the post quietly. */
    private fun runAction(@StringRes successMessage: Int, action: suspend () -> Unit) {
        if (_busy.value == true) return
        _busy.value = true
        viewModelScope.launch {
            try {
                action()
                ContentChanges.bump(ContentChanges.Topic.LOST_FOUND)
                _message.value = OneShot(successMessage)
                load(quiet = true)
            } catch (e: Exception) {
                _message.value = OneShot(ErrorMessages.forData(e))
            } finally {
                _busy.value = false
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                LostFoundDetailViewModel(
                    createSavedStateHandle(), container.lostFoundRepository,
                    container.userRepository, container.authRepository, container.chatRepository
                )
            }
        }
    }
}

package com.campusconnect.app.ui.chat

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Chat
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.ChatRepository
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.transformLatest

/**
 * The Inbox: the signed-in user's conversations, live, most recent first, 20 more at a time.
 * Scoped to MainActivity so the tab badge (total unread) and the Inbox list share ONE listener,
 * which stops 5 s after neither is visible.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class InboxViewModel(
    private val repository: ChatRepository,
    authRepository: AuthRepository,
    private val offlineWaitMs: Long = OFFLINE_WAIT_MS
) : ViewModel() {

    val myUid: String = authRepository.currentUserId.orEmpty()

    private val limit = MutableStateFlow(ChatRepository.PAGE_SIZE)
    private val attempt = MutableStateFlow(0)

    private val shared = combine(limit, attempt) { size, _ -> size }
        .flatMapLatest { size ->
            repository.inbox(size)
                .transformLatest { live ->
                    when {
                        live.value.isNotEmpty() -> emit(UiState.Success(live.value))
                        !live.fromCache -> emit(UiState.Empty(R.string.empty_inbox))
                        else -> {
                            // Nothing cached yet: wait for the server, but not forever when offline.
                            emit(UiState.Loading)
                            delay(offlineWaitMs)
                            emit(UiState.Error(R.string.error_offline))
                        }
                    }
                }
                .catch { emit(UiState.Error(ErrorMessages.forData(it))) }
        }
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), replay = 1)

    val state: LiveData<UiState<List<Chat>>> = shared.asLiveData()

    /** Unread messages over the loaded conversations, for the Inbox tab badge. */
    val unreadTotal: LiveData<Int> = shared
        .map { state -> (state as? UiState.Success)?.data?.sumOf { it.unreadFor(myUid) } ?: 0 }
        .distinctUntilChanged()
        .asLiveData()

    /** Shows 20 more conversations when the list was full. */
    fun loadMore() {
        val shown = (state.value as? UiState.Success)?.data?.size ?: return
        if (shown >= limit.value) limit.value += ChatRepository.PAGE_SIZE
    }

    fun retry() {
        attempt.value += 1
    }

    companion object {
        const val OFFLINE_WAIT_MS = 10_000L
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                InboxViewModel(container.chatRepository, container.authRepository)
            }
        }
    }
}

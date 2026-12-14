package com.campusconnect.app.ui.chat

import androidx.annotation.StringRes
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Chat
import com.campusconnect.app.data.model.ChatMessage
import com.campusconnect.app.data.model.ChatStart
import com.campusconnect.app.data.model.Live
import com.campusconnect.app.data.model.Meetup
import com.campusconnect.app.data.model.OutgoingMessage
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.ChatRepository
import com.campusconnect.app.data.repository.LostFoundRepository
import com.campusconnect.app.data.repository.MarketplaceRepository
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.ui.Router
import com.campusconnect.app.util.ChatRow
import com.campusconnect.app.util.ChatTimeline
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import com.google.firebase.Timestamp
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.runningReduce
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

/**
 * One conversation, live: the item header, messages (latest 50, older on scroll up) with date
 * separators, sending text and meetup proposals, and answering a proposal.
 *
 * Opened either with a chat id (Inbox, notification) or with the item it is about ("Message
 * seller"): then the id is `{type}_{item}_{me}` and, if the chat does not exist yet, it is
 * created with the first message. While the screen is visible the unread count stays 0.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    savedState: SavedStateHandle,
    private val chats: ChatRepository,
    private val marketplace: MarketplaceRepository,
    private val lostFound: LostFoundRepository,
    private val users: UserRepository,
    authRepository: AuthRepository,
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val offlineWaitMs: Long = InboxViewModel.OFFLINE_WAIT_MS
) : ViewModel() {

    /** What the top of the screen shows: the item, and who the other person is. */
    data class Header(
        val contextType: String,
        val contextId: String,
        val title: String,
        val thumb: String,
        val otherUid: String,
        val otherName: String
    )

    /** A message that could not be sent, offered again with "Retry". */
    data class Failure(val message: OutgoingMessage, @StringRes val errorRes: Int)

    val myUid: String = authRepository.currentUserId.orEmpty()
    private val contextType: String? = savedState[Router.ARG_CONTEXT_TYPE]
    private val contextId: String? = savedState[Router.ARG_CONTEXT_ID]
    val chatId: String = savedState.get<String>(Router.ARG_CHAT_ID)
        ?: if (contextType != null && contextId != null) Chat.idFor(contextType, contextId, myUid) else ""

    /** The conversation as last seen (null = not created yet). */
    private var current: Chat? = null
    /** Built when the conversation does not exist yet: creates it with the first message. */
    private var start: ChatStart? = null

    private val attempt = MutableStateFlow(0)
    private val limit = MutableStateFlow(ChatRepository.MESSAGES_PAGE_SIZE)
    private var screenVisible = false
    /** The first message is on its way and creates the conversation. */
    private var creating = false
    private var viewingStamped = false

    private val chatFlow: Flow<Live<Chat?>> = attempt
        .flatMapLatest { chats.chat(chatId) }
        .onEach { live ->
            current = live.value
            live.value?.let {
                // The first message created the conversation (at least locally): more can follow.
                if (creating) {
                    creating = false
                    _sending.value = false
                }
                markReadIfNeeded(it)
            }
        }
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), replay = 1)

    val state: LiveData<UiState<Header>> = chatFlow
        .transformLatest { live ->
            val chat = live.value
            when {
                chat != null -> emit(UiState.Success(headerOf(chat)))
                live.fromCache -> {
                    emit(UiState.Loading)
                    delay(offlineWaitMs)
                    emit(UiState.Error(R.string.error_offline))
                }
                else -> emit(prepareStart())
            }
        }
        .catch { emit(UiState.Error(ErrorMessages.forData(it))) }
        .asLiveData()

    /**
     * Where the messages can be read from. The rules let only participants read them, checked
     * against the conversation ON THE SERVER: while a new conversation is still on its way there,
     * only this phone's copy is read; once the server has it, the live server listener takes
     * over (and stays, although each later send briefly marks the conversation pending again).
     */
    private enum class Access { NONE, LOCAL, SERVER }

    private val messageList: SharedFlow<List<ChatMessage>> = chatFlow
        .map { live ->
            when {
                live.value == null -> Access.NONE
                live.pendingWrites -> Access.LOCAL
                else -> Access.SERVER
            }
        }
        .runningReduce { previous, next -> if (previous == Access.SERVER && next == Access.LOCAL) previous else next }
        .distinctUntilChanged()
        .flatMapLatest { access ->
            when (access) {
                Access.NONE -> flowOf(emptyList())
                Access.LOCAL -> limit.flatMapLatest { chats.messages(chatId, it, cacheOnly = true) }
                Access.SERVER -> limit.flatMapLatest { chats.messages(chatId, it) }
            }.catch { /* keep what is shown; the next change of access listens again */ }
        }
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), replay = 1)

    val rows: LiveData<List<ChatRow>> = messageList.map { ChatTimeline.build(it, myUid) }.asLiveData()

    /** True when older messages may exist above the loaded ones. */
    val hasOlder: LiveData<Boolean> = combine(messageList, limit) { messages, size -> messages.size >= size }.asLiveData()

    private val _sending = MutableLiveData(false)
    val sending: LiveData<Boolean> = _sending

    private val _sent = MutableLiveData<OneShot<OutgoingMessage>>()
    /** The message was handed over (a text: the screen clears the text box). */
    val sent: LiveData<OneShot<OutgoingMessage>> = _sent

    private val _failed = MutableLiveData<OneShot<Failure>>()
    val failed: LiveData<OneShot<Failure>> = _failed

    private val _message = MutableLiveData<OneShot<Int>>()
    val message: LiveData<OneShot<Int>> = _message

    /** Loads the item and my name, to create the conversation with the first message. */
    private suspend fun prepareStart(): UiState<Header> {
        start?.let { return UiState.Success(headerOf(it)) }
        val type = contextType ?: return UiState.Error(R.string.error_not_found)
        val id = contextId ?: return UiState.Error(R.string.error_not_found)
        val item = when (type) {
            Chat.CONTEXT_LISTING -> marketplace.getListing(id)?.let { Item(it.title, it.thumbBase64, it.sellerUid, it.sellerName) }
            Chat.CONTEXT_LOST_FOUND -> lostFound.getPost(id)?.let { Item(it.title, it.thumbBase64, it.ownerUid, it.ownerName) }
            else -> null
        }
        // Nobody starts a conversation with themself.
        if (item == null || item.ownerUid == myUid) return UiState.Error(R.string.error_not_found)
        val myName = users.getUser(myUid)?.name.orEmpty()
        val newStart = ChatStart(type, id, item.title, item.thumb, item.ownerUid, item.ownerName, myUid, myName)
        start = newStart
        return UiState.Success(headerOf(newStart))
    }

    private class Item(val title: String, val thumb: String, val ownerUid: String, val ownerName: String)

    private fun headerOf(chat: Chat) = Header(
        chat.contextType, chat.contextId, chat.contextTitle, chat.contextThumb, chat.otherUid(myUid), chat.otherName(myUid)
    )

    private fun headerOf(start: ChatStart) = Header(
        start.contextType, start.contextId, start.contextTitle, start.contextThumb, start.ownerUid, start.ownerName
    )

    fun retry() {
        attempt.value += 1
    }

    /** Loads 50 older messages, if the loaded window was full. */
    fun loadOlder() {
        val loaded = messageList.replayCache.firstOrNull()?.size ?: return
        if (loaded >= limit.value) limit.value += ChatRepository.MESSAGES_PAGE_SIZE
    }

    // ----- Read state -----

    fun onScreenStarted() {
        screenVisible = true
        viewingStamped = false
        current?.let { markReadIfNeeded(it) }
    }

    fun onScreenStopped() {
        screenVisible = false
        if (viewingStamped && current != null) {
            viewingStamped = false
            viewModelScope.launch { runCatchingQuietly { chats.stopViewing(chatId) } }
        }
    }

    /** While the screen is visible: my unread count is 0 and the other person sees I am here. */
    private fun markReadIfNeeded(chat: Chat) {
        if (!screenVisible) return
        if (viewingStamped && chat.unreadFor(myUid) == 0) return
        viewingStamped = true
        viewModelScope.launch { runCatchingQuietly { chats.markRead(chatId) } }
    }

    // ----- Sending -----

    fun sendText(text: String) {
        val trimmed = text.trim()
        when {
            trimmed.isEmpty() -> return
            trimmed.length > ChatMessage.MAX_TEXT_LENGTH -> _message.value = OneShot(R.string.chat_error_too_long)
            else -> submit(OutgoingMessage.Text(trimmed))
        }
    }

    /** Validates a meetup proposal: a known campus place, in the future. */
    fun proposeMeetup(location: String, startTimeMs: Long) {
        when {
            location !in Constants.CAMPUS_LOCATIONS -> _message.value = OneShot(R.string.meetup_error_location)
            startTimeMs <= nowMs() -> _message.value = OneShot(R.string.meetup_error_past)
            else -> submit(OutgoingMessage.MeetupProposal(location, Timestamp(java.util.Date(startTimeMs))))
        }
    }

    fun retrySend(message: OutgoingMessage) = submit(message)

    /**
     * Sends one message. It shows at once (marked "sending" until the server has it), so the
     * text box is cleared straight away; only the FIRST message, which creates the conversation,
     * blocks further sends until the conversation exists.
     */
    private fun submit(outgoing: OutgoingMessage) {
        if (creating) return
        val chat = current
        val newStart = if (chat == null) start else null
        if (chat == null && newStart == null) {
            _message.value = OneShot(R.string.error_offline)
            return
        }
        if (newStart != null) {
            creating = true
            _sending.value = true
        }
        _sent.value = OneShot(outgoing)
        viewModelScope.launch {
            try {
                chats.send(chatId, chat, newStart, outgoing)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _failed.value = OneShot(Failure(outgoing, ErrorMessages.forData(e)))
            } finally {
                if (newStart != null && creating) {
                    creating = false
                    _sending.value = false
                }
            }
        }
    }

    /** The other person's meetup proposal: accept or decline, once. */
    fun answerMeetup(message: ChatMessage, accept: Boolean) {
        val chat = current ?: return
        val meetup = message.meetup ?: return
        if (message.senderUid == myUid || meetup.status != Meetup.STATUS_PENDING) return
        viewModelScope.launch {
            try {
                chats.answerMeetup(chat, message, accept)
                _message.value = OneShot(if (accept) R.string.meetup_accepted_toast else R.string.meetup_declined_toast)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = OneShot(ErrorMessages.forData(e))
            }
        }
    }

    private suspend fun runCatchingQuietly(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Read receipts are best effort: the next visit tries again.
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                ChatViewModel(
                    createSavedStateHandle(), container.chatRepository, container.marketplaceRepository,
                    container.lostFoundRepository, container.userRepository, container.authRepository
                )
            }
        }
    }
}

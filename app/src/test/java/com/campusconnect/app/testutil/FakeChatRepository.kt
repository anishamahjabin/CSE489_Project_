package com.campusconnect.app.testutil

import com.campusconnect.app.data.model.Chat
import com.campusconnect.app.data.model.ChatMessage
import com.campusconnect.app.data.model.ChatStart
import com.campusconnect.app.data.model.Live
import com.campusconnect.app.data.model.Meetup
import com.campusconnect.app.data.model.OutgoingMessage
import com.campusconnect.app.data.repository.ChatRepository
import com.google.firebase.Timestamp
import java.util.Date
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * In-memory [ChatRepository] for ViewModel tests. Flows are live (StateFlows), like the real
 * snapshot listeners. Toggle [fromCache] / [pendingWrites] to imitate the Firestore cache, and
 * [failWith] to make writes throw.
 */
class FakeChatRepository(var currentUid: String = "me") : ChatRepository {

    val chats = MutableStateFlow<Map<String, Chat>>(emptyMap())
    val messageStore = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    val fromCache = MutableStateFlow(false)
    val pendingWrites = MutableStateFlow(false)

    var failWith: Exception? = null
    /** Makes the messages listener fail (e.g. permission denied). */
    var failMessagesWith: Exception? = null

    val sent = mutableListOf<OutgoingMessage>()
    val inboxLimits = mutableListOf<Int>()
    /** Each messages() call: (limit, cacheOnly). */
    val messageCalls = mutableListOf<Pair<Int, Boolean>>()
    val answers = mutableListOf<Pair<String, Boolean>>()
    val claimApprovals = mutableListOf<ChatStart>()
    var markReadCount = 0
    var stopViewingCount = 0
    private var nextId = 1
    private var clock = 1_000_000L

    fun put(chat: Chat, vararg messages: ChatMessage) {
        chats.value = chats.value + (chat.id to chat)
        messageStore.value = messageStore.value + (chat.id to messages.toList())
    }

    override fun inbox(limit: Int): Flow<Live<List<Chat>>> {
        inboxLimits += limit
        return combine(chats, fromCache) { all, cached ->
            Live(
                all.values.filter { currentUid in it.participantIds }
                    .sortedByDescending { it.lastMessageAt?.toDate()?.time ?: 0L }
                    .take(limit),
                cached
            )
        }
    }

    override fun chat(chatId: String): Flow<Live<Chat?>> =
        combine(chats, fromCache, pendingWrites) { all, cached, pending -> Live(all[chatId], cached, pending) }

    override fun messages(chatId: String, limit: Int, cacheOnly: Boolean): Flow<List<ChatMessage>> {
        messageCalls += limit to cacheOnly
        failMessagesWith?.let { error -> return flow { throw error } }
        return messageStore.map { it[chatId].orEmpty().takeLast(limit) }
    }

    override suspend fun send(chatId: String, chat: Chat?, start: ChatStart?, message: OutgoingMessage): Boolean {
        failWith?.let { throw it }
        sent += message
        val id = "m${nextId++}"
        val now = Timestamp(Date(clock++))
        val stored = when (message) {
            is OutgoingMessage.Text -> ChatMessage(id, currentUid, ChatMessage.TYPE_TEXT, message.text, null, now)
            is OutgoingMessage.MeetupProposal -> ChatMessage(
                id, currentUid, ChatMessage.TYPE_MEETUP, "", Meetup(message.location, message.startTime), now
            )
        }
        val base = chat ?: requireNotNull(chats.value[chatId] ?: start?.let {
            Chat(
                id = chatId, contextType = it.contextType, contextId = it.contextId, contextTitle = it.contextTitle,
                participantIds = listOf(it.requesterUid, it.ownerUid),
                participantNames = mapOf(it.requesterUid to it.requesterName, it.ownerUid to it.ownerName)
            )
        })
        val other = base.otherUid(currentUid)
        val updated = base.copy(
            lastMessage = (message as? OutgoingMessage.Text)?.text.orEmpty(), lastMessageAt = now,
            lastSenderUid = currentUid, lastMessageId = id,
            unread = base.unread + (other to base.unreadFor(other) + 1L) + (currentUid to 0L)
        )
        chats.value = chats.value + (chatId to updated)
        messageStore.value = messageStore.value + (chatId to messageStore.value[chatId].orEmpty() + stored)
        return true
    }

    override suspend fun answerMeetup(chat: Chat, message: ChatMessage, accept: Boolean) {
        failWith?.let { throw it }
        answers += message.id to accept
        val status = if (accept) Meetup.STATUS_ACCEPTED else Meetup.STATUS_DECLINED
        messageStore.value = messageStore.value + (chat.id to messageStore.value[chat.id].orEmpty().map {
            if (it.id == message.id) it.copy(meetup = it.meetup?.copy(status = status)) else it
        })
    }

    override suspend fun markRead(chatId: String) {
        markReadCount++
        val chat = chats.value[chatId] ?: return
        if (chat.unreadFor(currentUid) != 0) chats.value = chats.value + (chatId to chat.copy(unread = chat.unread + (currentUid to 0L)))
    }

    override suspend fun stopViewing(chatId: String) {
        stopViewingCount++
    }

    override suspend fun postClaimApproved(start: ChatStart) {
        failWith?.let { throw it }
        claimApprovals += start
    }
}

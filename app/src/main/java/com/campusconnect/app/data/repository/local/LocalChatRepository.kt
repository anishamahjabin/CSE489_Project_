package com.campusconnect.app.data.repository.local

import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.model.Chat
import com.campusconnect.app.data.model.ChatMessage
import com.campusconnect.app.data.model.ChatStart
import com.campusconnect.app.data.model.Live
import com.campusconnect.app.data.model.Meetup
import com.campusconnect.app.data.model.OutgoingMessage
import com.campusconnect.app.data.model.Routes
import com.campusconnect.app.data.repository.ChatRepository
import com.campusconnect.app.data.repository.NotificationTexts
import com.campusconnect.app.util.image.ImagePreparer
import com.google.firebase.Timestamp
import java.util.Date
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

/**
 * Phone-only [ChatRepository]. Conversations are "chats" → {chatId: {...}} and messages
 * "chatMessages" → {chatId: {messageId: {...}}} in [LocalStore], in the same shapes as Firestore.
 * Every write bumps [changes], so the live Flows read the data again. Only accounts on this
 * phone can talk to each other (log out and in as the other demo student).
 */
class LocalChatRepository(
    private val store: LocalStore,
    private val texts: NotificationTexts,
    private val imagePreparer: ImagePreparer
) : ChatRepository {

    private val changes = MutableStateFlow(0L)

    private fun requireUid(): String = store.sessionUid ?: throw IllegalStateException("Not signed in")

    private fun changed() = changes.update { it + 1 }

    override fun inbox(limit: Int): Flow<Live<List<Chat>>> = changes.map {
        val uid = requireUid()
        val chats = store.read { data ->
            data.entries(LocalStore.CHATS)
                .map { (id, json) -> json.toChat(id) }
                .filter { uid in it.participantIds }
                .sortedByDescending { it.lastMessageAt }
                .take(limit)
        }
        Live(chats)
    }

    override fun chat(chatId: String): Flow<Live<Chat?>> = changes.map {
        Live(store.read { data -> data.optJSONObject(LocalStore.CHATS)?.optJSONObject(chatId)?.toChat(chatId) })
    }

    override fun messages(chatId: String, limit: Int, cacheOnly: Boolean): Flow<List<ChatMessage>> = changes.map {
        store.read { data ->
            data.optJSONObject(LocalStore.CHAT_MESSAGES)?.optJSONObject(chatId)
                ?.let { section -> section.keys().asSequence().map { id -> section.getJSONObject(id).toMessage(id) }.toList() }
                .orEmpty()
                .sortedBy { it.createdAt }
                .takeLast(limit)
        }
    }

    override suspend fun send(chatId: String, chat: Chat?, start: ChatStart?, message: OutgoingMessage): Boolean {
        val uid = requireUid()
        val preview = when (message) {
            is OutgoingMessage.Text -> message.text.trim()
            is OutgoingMessage.MeetupProposal -> texts.meetupPreview(message.location, message.startTime)
        }
        val messageJson = when (message) {
            is OutgoingMessage.Text -> messageJson(uid, ChatMessage.TYPE_TEXT, message.text.trim())
            is OutgoingMessage.MeetupProposal -> messageJson(uid, ChatMessage.TYPE_MEETUP, "").put("meetup", JSONObject()
                .put("location", message.location)
                .put("startTime", message.startTime.toDate().time)
                .put("status", Meetup.STATUS_PENDING))
        }
        val thumb = if (chat == null && start != null) imagePreparer.chatThumb(start.contextThumb) else ""
        store.update { data ->
            val existing = data.optJSONObject(LocalStore.CHATS)?.optJSONObject(chatId)
            val messageId = UUID.randomUUID().toString()
            val otherUid: String
            val myName: String
            if (existing == null) {
                val newChat = requireNotNull(start) { "A new conversation needs its item" }
                check(newChat.chatId == chatId && newChat.requesterUid == uid) { "Not this user's conversation" }
                otherUid = newChat.ownerUid
                myName = newChat.requesterName
                data.section(LocalStore.CHATS).put(chatId, newChatJson(newChat, thumb, uid, otherUid))
            } else {
                val current = existing.toChat(chatId)
                check(uid in current.participantIds) { "Not a participant" }
                otherUid = current.otherUid(uid)
                myName = current.participantNames[uid].orEmpty()
            }
            data.section(LocalStore.CHAT_MESSAGES).section(chatId).put(messageId, messageJson)
            updateSummary(data.section(LocalStore.CHATS).getJSONObject(chatId), uid, otherUid, preview, messageId)
            val viewing = data.section(LocalStore.CHATS).getJSONObject(chatId).toChat(chatId)
            if (!viewing.isViewing(otherUid, System.currentTimeMillis())) {
                val text = texts.newMessage(myName, preview)
                LocalNotifications.add(data, uid, otherUid, AppNotification.Types.MESSAGE, text.title, text.body,
                    Routes.CHAT, mapOf(Routes.ARG_ID to chatId))
            }
        }
        changed()
        return true
    }

    override suspend fun answerMeetup(chat: Chat, message: ChatMessage, accept: Boolean) {
        val uid = requireUid()
        val meetup = message.meetup ?: return
        store.update { data ->
            val json = data.optJSONObject(LocalStore.CHAT_MESSAGES)?.optJSONObject(chat.id)?.optJSONObject(message.id)
                ?: throw IllegalStateException("Message not found")
            val stored = json.getJSONObject("meetup")
            check(json.optString("senderUid") != uid) { "Only the other person answers" }
            check(stored.optString("status") == Meetup.STATUS_PENDING) { "Already answered" }
            stored.put("status", if (accept) Meetup.STATUS_ACCEPTED else Meetup.STATUS_DECLINED)
            val text = texts.meetupAnswered(chat.participantNames[uid].orEmpty(), accept, meetup.location)
            LocalNotifications.add(data, uid, message.senderUid, AppNotification.Types.MESSAGE, text.title, text.body,
                Routes.CHAT, mapOf(Routes.ARG_ID to chat.id))
        }
        changed()
    }

    override suspend fun markRead(chatId: String) {
        val uid = requireUid()
        val wasUnread = store.update { data ->
            val json = data.optJSONObject(LocalStore.CHATS)?.optJSONObject(chatId) ?: return@update false
            val unread = json.section("unread")
            val had = unread.optInt(uid) > 0
            unread.put(uid, 0)
            json.section("viewing").put(uid, System.currentTimeMillis())
            had
        }
        // Re-read only when a badge changes; the viewing stamp alone is not shown anywhere.
        if (wasUnread) changed()
    }

    override suspend fun stopViewing(chatId: String) {
        val uid = requireUid()
        store.update { data ->
            data.optJSONObject(LocalStore.CHATS)?.optJSONObject(chatId)?.optJSONObject("viewing")?.remove(uid)
        }
    }

    override suspend fun postClaimApproved(start: ChatStart) {
        val uid = requireUid()
        val text = texts.claimApprovedChatMessage(start.contextTitle)
        check(start.ownerUid == uid) { "Only the item's owner posts system messages" }
        val thumb = imagePreparer.chatThumb(start.contextThumb)
        store.update { data ->
            val chats = data.section(LocalStore.CHATS)
            if (!chats.has(start.chatId)) chats.put(start.chatId, newChatJson(start, thumb, uid, start.requesterUid))
            val messageId = UUID.randomUUID().toString()
            data.section(LocalStore.CHAT_MESSAGES).section(start.chatId)
                .put(messageId, messageJson(uid, ChatMessage.TYPE_SYSTEM, text.take(ChatMessage.MAX_SYSTEM_LENGTH)))
            updateSummary(chats.getJSONObject(start.chatId), uid, start.requesterUid, text, messageId)
        }
        changed()
    }

    private fun messageJson(uid: String, type: String, text: String): JSONObject = JSONObject()
        .put("senderUid", uid)
        .put("type", type)
        .put("text", text)
        .put("createdAt", System.currentTimeMillis())

    private fun newChatJson(start: ChatStart, thumb: String, senderUid: String, receiverUid: String): JSONObject {
        val now = System.currentTimeMillis()
        return JSONObject()
            .put("contextType", start.contextType)
            .put("contextId", start.contextId)
            .put("contextTitle", start.contextTitle)
            .put("contextThumb", thumb)
            .put("participantIds", JSONArray(listOf(start.requesterUid, start.ownerUid)))
            .put("participantNames", JSONObject()
                .put(start.requesterUid, start.requesterName)
                .put(start.ownerUid, start.ownerName))
            .put("unread", JSONObject().put(senderUid, 0).put(receiverUid, 0))
            .put("viewing", JSONObject())
            .put("createdAt", now)
    }

    /** After a new message from [senderUid]: preview, time, and one more unread for [receiverUid]. */
    private fun updateSummary(chat: JSONObject, senderUid: String, receiverUid: String, preview: String, messageId: String) {
        val unread = chat.section("unread")
        unread.put(receiverUid, unread.optInt(receiverUid) + 1)
        unread.put(senderUid, 0)
        chat.put("lastMessage", preview.take(Chat.MAX_PREVIEW_LENGTH))
            .put("lastMessageAt", System.currentTimeMillis())
            .put("lastSenderUid", senderUid)
            .put("lastMessageId", messageId)
    }
}

internal fun JSONObject.toChat(id: String): Chat {
    val ids = optJSONArray("participantIds") ?: JSONArray()
    return Chat(
        id = id,
        contextType = optString("contextType"),
        contextId = optString("contextId"),
        contextTitle = optString("contextTitle"),
        contextThumb = optString("contextThumb"),
        participantIds = (0 until ids.length()).map { ids.getString(it) },
        participantNames = optJSONObject("participantNames").toStringMap(),
        lastMessage = optString("lastMessage"),
        lastMessageAt = time("lastMessageAt"),
        lastSenderUid = optString("lastSenderUid"),
        lastMessageId = optString("lastMessageId"),
        unread = optJSONObject("unread")?.let { json -> json.keys().asSequence().associateWith { json.optLong(it) } }.orEmpty(),
        viewing = optJSONObject("viewing")?.let { json ->
            json.keys().asSequence().associateWith { Timestamp(Date(json.getLong(it))) }
        }.orEmpty(),
        createdAt = time("createdAt")
    )
}

internal fun JSONObject.toMessage(id: String): ChatMessage = ChatMessage(
    id = id,
    senderUid = optString("senderUid"),
    type = optString("type", ChatMessage.TYPE_TEXT),
    text = optString("text"),
    meetup = optJSONObject("meetup")?.let {
        Meetup(location = it.optString("location"), startTime = it.time("startTime"), status = it.optString("status"))
    },
    createdAt = time("createdAt")
)

private fun JSONObject?.toStringMap(): Map<String, String> =
    this?.let { json -> json.keys().asSequence().associateWith { json.optString(it) } }.orEmpty()

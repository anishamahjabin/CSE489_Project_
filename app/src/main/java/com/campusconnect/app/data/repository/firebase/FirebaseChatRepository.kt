package com.campusconnect.app.data.repository.firebase

import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.model.Chat
import com.campusconnect.app.data.model.ChatMessage
import com.campusconnect.app.data.model.ChatStart
import com.campusconnect.app.data.model.Live
import com.campusconnect.app.data.model.Meetup
import com.campusconnect.app.data.model.OutgoingMessage
import com.campusconnect.app.data.model.Routes
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.ChatRepository
import com.campusconnect.app.data.repository.NotificationTexts
import com.campusconnect.app.data.repository.firebase.NotificationWrites.addNotification
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.image.ImagePreparer
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenSource
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SnapshotListenOptions
import com.google.firebase.firestore.WriteBatch
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * [ChatRepository] backed by Firestore: chats/{chatId} and chats/{chatId}/messages.
 * Listeners are removed as soon as a Flow stops being collected (the screen stopped).
 * A send is one batch (message + summary + unread + notification), so the summary and the
 * unread counts can never disagree with the messages; the rules check that shape.
 */
class FirebaseChatRepository(
    private val firestore: FirebaseFirestore,
    private val authRepository: AuthRepository,
    private val texts: NotificationTexts,
    private val imagePreparer: ImagePreparer,
    private val nowMs: () -> Long = System::currentTimeMillis
) : ChatRepository {

    private val chats get() = firestore.collection(Constants.COLLECTION_CHATS)
    private fun messagesOf(chatId: String) = chats.document(chatId).collection(Constants.COLLECTION_MESSAGES)

    private fun requireUid(): String = authRepository.currentUserId ?: throw IllegalStateException("Not signed in")

    /** Needs the composite index participantIds (array-contains) + lastMessageAt DESC. */
    override fun inbox(limit: Int): Flow<Live<List<Chat>>> = callbackFlow {
        val uid = requireUid()
        val registration = chats.whereArrayContains(FIELD_PARTICIPANTS, uid)
            .orderBy(FIELD_LAST_MESSAGE_AT, Query.Direction.DESCENDING)
            .limit(limit.toLong())
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    trySend(Live(snapshot.documents.mapNotNull { it.toChat() }, snapshot.metadata.isFromCache))
                }
            }
        awaitClose { registration.remove() }
    }

    override fun chat(chatId: String): Flow<Live<Chat?>> = callbackFlow {
        val registration = chats.document(chatId).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                trySend(Live(snapshot.toChat(), snapshot.metadata.isFromCache, snapshot.metadata.hasPendingWrites()))
            }
        }
        awaitClose { registration.remove() }
    }

    override fun messages(chatId: String, limit: Int, cacheOnly: Boolean): Flow<List<ChatMessage>> = callbackFlow {
        // INCLUDE: a message sent offline shows as pending, then updates when the server has it.
        val options = SnapshotListenOptions.Builder()
            .setMetadataChanges(MetadataChanges.INCLUDE)
            .setSource(if (cacheOnly) ListenSource.CACHE else ListenSource.DEFAULT)
            .build()
        val registration = messagesOf(chatId)
            .orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING)
            .limit(limit.toLong())
            .addSnapshotListener(options) { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val messages = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(pending = doc.metadata.hasPendingWrites())
                    }
                    trySend(messages.reversed())
                }
            }
        awaitClose { registration.remove() }
    }

    override suspend fun send(chatId: String, chat: Chat?, start: ChatStart?, message: OutgoingMessage): Boolean {
        val uid = requireUid()
        val messageRef = messagesOf(chatId).document()
        val preview = when (message) {
            is OutgoingMessage.Text -> message.text.trim()
            is OutgoingMessage.MeetupProposal -> texts.meetupPreview(message.location, message.startTime)
        }
        val messageData = when (message) {
            is OutgoingMessage.Text -> messageFields(uid, ChatMessage.TYPE_TEXT, message.text.trim())
            is OutgoingMessage.MeetupProposal -> messageFields(uid, ChatMessage.TYPE_MEETUP, "") + mapOf(
                FIELD_MEETUP to mapOf(
                    "location" to message.location,
                    "startTime" to message.startTime,
                    FIELD_STATUS to Meetup.STATUS_PENDING
                )
            )
        }
        val batch = firestore.batch().set(messageRef, messageData)
        val otherUid: String
        val myName: String
        if (chat == null) {
            val newChat = requireNotNull(start) { "A new conversation needs its item" }
            check(newChat.chatId == chatId && newChat.requesterUid == uid) { "Not this user's conversation" }
            otherUid = newChat.ownerUid
            myName = newChat.requesterName
            batch.set(chats.document(chatId), newChatFields(newChat, uid, otherUid, preview, messageRef.id))
        } else {
            otherUid = chat.otherUid(uid)
            myName = chat.participantNames[uid].orEmpty()
            addSummaryUpdate(batch, chats.document(chatId), uid, otherUid, preview, messageRef.id)
        }
        if (chat == null || !chat.isViewing(otherUid, nowMs())) {
            val text = texts.newMessage(myName, preview)
            batch.addNotification(firestore, uid, otherUid, AppNotification.Types.MESSAGE, text.title, text.body,
                Routes.CHAT, mapOf(Routes.ARG_ID to chatId))
        }
        return batch.commit().awaitOrQueuedOffline()
    }

    override suspend fun answerMeetup(chat: Chat, message: ChatMessage, accept: Boolean) {
        val uid = requireUid()
        val meetup = message.meetup ?: return
        val status = if (accept) Meetup.STATUS_ACCEPTED else Meetup.STATUS_DECLINED
        val text = texts.meetupAnswered(chat.participantNames[uid].orEmpty(), accept, meetup.location)
        firestore.batch()
            .update(messagesOf(chat.id).document(message.id), FieldPath.of(FIELD_MEETUP, FIELD_STATUS), status)
            .addNotification(firestore, uid, message.senderUid, AppNotification.Types.MESSAGE, text.title, text.body,
                Routes.CHAT, mapOf(Routes.ARG_ID to chat.id))
            .commit().awaitOrQueuedOffline()
    }

    override suspend fun markRead(chatId: String) {
        val uid = requireUid()
        chats.document(chatId).update(
            FieldPath.of(FIELD_UNREAD, uid), 0,
            FieldPath.of(FIELD_VIEWING, uid), FieldValue.serverTimestamp()
        ).awaitOrQueuedOffline()
    }

    override suspend fun stopViewing(chatId: String) {
        val uid = requireUid()
        chats.document(chatId).update(FieldPath.of(FIELD_VIEWING, uid), FieldValue.delete()).awaitOrQueuedOffline()
    }

    override suspend fun postClaimApproved(start: ChatStart) {
        val uid = requireUid()
        val text = texts.claimApprovedChatMessage(start.contextTitle)
        check(start.ownerUid == uid) { "Only the item's owner posts system messages" }
        val chatRef = chats.document(start.chatId)
        val existing = chatRef.get().await().toChat()
        val messageRef = messagesOf(start.chatId).document()
        val batch = firestore.batch()
            .set(messageRef, messageFields(uid, ChatMessage.TYPE_SYSTEM, text.take(ChatMessage.MAX_SYSTEM_LENGTH)))
        if (existing == null) {
            batch.set(chatRef, newChatFields(start, uid, start.requesterUid, text, messageRef.id))
        } else {
            addSummaryUpdate(batch, chatRef, uid, start.requesterUid, text, messageRef.id)
        }
        batch.commit().awaitOrQueuedOffline()
    }

    private fun messageFields(uid: String, type: String, text: String): Map<String, Any> = mapOf(
        "senderUid" to uid,
        "type" to type,
        "text" to text,
        Constants.FIELD_CREATED_AT to FieldValue.serverTimestamp()
    )

    /** A conversation created together with its first message (from [senderUid] to [receiverUid]). */
    private suspend fun newChatFields(
        start: ChatStart,
        senderUid: String,
        receiverUid: String,
        preview: String,
        messageId: String
    ): Map<String, Any> = mapOf(
        "contextType" to start.contextType,
        "contextId" to start.contextId,
        "contextTitle" to start.contextTitle.take(MAX_TITLE_LENGTH),
        "contextThumb" to imagePreparer.chatThumb(start.contextThumb),
        FIELD_PARTICIPANTS to listOf(start.requesterUid, start.ownerUid),
        "participantNames" to mapOf(start.requesterUid to start.requesterName, start.ownerUid to start.ownerName),
        "lastMessage" to preview.take(Chat.MAX_PREVIEW_LENGTH),
        FIELD_LAST_MESSAGE_AT to FieldValue.serverTimestamp(),
        "lastSenderUid" to senderUid,
        "lastMessageId" to messageId,
        FIELD_UNREAD to mapOf(senderUid to 0, receiverUid to 1),
        FIELD_VIEWING to emptyMap<String, Any>(),
        Constants.FIELD_CREATED_AT to FieldValue.serverTimestamp()
    )

    /** The summary of an existing conversation after a new message; the receiver has one more unread. */
    private fun addSummaryUpdate(
        batch: WriteBatch,
        chatRef: DocumentReference,
        senderUid: String,
        receiverUid: String,
        preview: String,
        messageId: String
    ) {
        batch.update(
            chatRef,
            FieldPath.of("lastMessage"), preview.take(Chat.MAX_PREVIEW_LENGTH),
            FieldPath.of(FIELD_LAST_MESSAGE_AT), FieldValue.serverTimestamp(),
            FieldPath.of("lastSenderUid"), senderUid,
            FieldPath.of("lastMessageId"), messageId,
            FieldPath.of(FIELD_UNREAD, receiverUid), FieldValue.increment(1),
            FieldPath.of(FIELD_UNREAD, senderUid), 0
        )
    }

    private fun DocumentSnapshot.toChat(): Chat? =
        if (exists()) toObject(Chat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) else null

    private companion object {
        const val FIELD_PARTICIPANTS = "participantIds"
        const val FIELD_LAST_MESSAGE_AT = "lastMessageAt"
        const val FIELD_UNREAD = "unread"
        const val FIELD_VIEWING = "viewing"
        const val FIELD_MEETUP = "meetup"
        const val FIELD_STATUS = "status"
        const val MAX_TITLE_LENGTH = 80
    }
}

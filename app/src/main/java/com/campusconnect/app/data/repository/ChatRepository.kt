package com.campusconnect.app.data.repository

import com.campusconnect.app.data.model.Chat
import com.campusconnect.app.data.model.ChatMessage
import com.campusconnect.app.data.model.ChatStart
import com.campusconnect.app.data.model.Live
import com.campusconnect.app.data.model.OutgoingMessage
import kotlinx.coroutines.flow.Flow

/**
 * In-app messaging (chats/{chatId} + messages). The Flows are live: each emits again when the
 * data changes, and stops listening when it is no longer collected. Suspend functions throw on
 * failure.
 */
interface ChatRepository {

    /** The signed-in user's conversations, most recent first, at most [limit]. */
    fun inbox(limit: Int): Flow<Live<List<Chat>>>

    /** One conversation; null while it does not exist (no message sent yet). */
    fun chat(chatId: String): Flow<Live<Chat?>>

    /**
     * The latest [limit] messages of a conversation, oldest first. [cacheOnly] reads only what
     * this phone has: for a conversation it has just created, which the server (and its rules)
     * do not know yet.
     */
    fun messages(chatId: String, limit: Int, cacheOnly: Boolean = false): Flow<List<ChatMessage>>

    /**
     * Sends [message] as the signed-in user in ONE batch: the message, the chat summary, +1 unread
     * for the other person, and a notification for them (skipped while they are viewing the chat).
     * [chat] is the conversation as last seen, or null when it does not exist yet: then [start]
     * creates it together with this first message.
     * @return true when the server has it, false when it is queued offline.
     */
    suspend fun send(chatId: String, chat: Chat?, start: ChatStart?, message: OutgoingMessage): Boolean

    /** The receiver of a meetup proposal accepts or declines it (once); the proposer is notified. */
    suspend fun answerMeetup(chat: Chat, message: ChatMessage, accept: Boolean)

    /** The signed-in user has the chat open: their unread count becomes 0 and [Chat.viewing] is stamped. */
    suspend fun markRead(chatId: String)

    /** The signed-in user left the chat screen. */
    suspend fun stopViewing(chatId: String)

    /**
     * A Lost & Found claim was approved: the post's owner adds a system message ("Claim approved
     * for …") to the conversation with the claimant ([ChatStart.requesterUid]), creating the
     * conversation if needed.
     */
    suspend fun postClaimApproved(start: ChatStart)

    companion object {
        const val PAGE_SIZE = 20
        const val MESSAGES_PAGE_SIZE = 50
    }
}

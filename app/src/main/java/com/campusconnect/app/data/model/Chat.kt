package com.campusconnect.app.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude

/**
 * A conversation between two students about one item, stored at chats/{chatId}.
 *
 * - The id is deterministic, `{contextType}_{contextId}_{requesterUid}` ([idFor]): one chat per
 *   student per item, so "Message seller" always opens the same conversation.
 * - [participantIds] = [requester, owner of the item], in that order.
 * - The chat is created together with its first message, so there are no empty chats.
 * - [unread] counts the messages each participant has not seen yet; [lastMessageId] names the
 *   message that last changed the summary (the rules check it exists, so unread counts only grow
 *   with real messages).
 * - [viewing]: when a participant last had the chat open (removed when they leave). A sender
 *   skips the notification while the other person is looking at the chat (best effort).
 */
data class Chat(
    @DocumentId val id: String = "",
    val contextType: String = "",
    val contextId: String = "",
    val contextTitle: String = "",
    /** A small copy of the item's picture (Base64 JPEG), or "". */
    val contextThumb: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastMessageAt: Timestamp? = null,
    val lastSenderUid: String = "",
    val lastMessageId: String = "",
    val unread: Map<String, Long> = emptyMap(),
    val viewing: Map<String, Timestamp> = emptyMap(),
    val createdAt: Timestamp? = null
) {
    val requesterUid: String get() = participantIds.getOrNull(0).orEmpty()
    val ownerUid: String get() = participantIds.getOrNull(1).orEmpty()

    fun otherUid(myUid: String): String = participantIds.firstOrNull { it != myUid }.orEmpty()
    fun otherName(myUid: String): String = participantNames[otherUid(myUid)].orEmpty()
    fun unreadFor(uid: String): Int = (unread[uid] ?: 0L).toInt()

    /** True while [uid] had the chat open within [VIEWING_FRESH_MS] of [nowMs]. */
    fun isViewing(uid: String, nowMs: Long): Boolean {
        val since = viewing[uid] ?: return false
        return nowMs - since.toDate().time in 0..VIEWING_FRESH_MS
    }

    companion object {
        const val CONTEXT_LISTING = "listing"
        const val CONTEXT_LOST_FOUND = "lostFound"
        val CONTEXT_TYPES = listOf(CONTEXT_LISTING, CONTEXT_LOST_FOUND)

        /** The longest text kept as [lastMessage] (the inbox preview). */
        const val MAX_PREVIEW_LENGTH = 200

        /** How long an open chat counts as "being viewed" without new activity. */
        const val VIEWING_FRESH_MS = 5 * 60_000L

        fun idFor(contextType: String, contextId: String, requesterUid: String) =
            "${contextType}_${contextId}_$requesterUid"
    }
}

/** One message, stored at chats/{chatId}/messages/{id}. */
data class ChatMessage(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val type: String = TYPE_TEXT,
    /** The text of a text or system message; "" for a meetup card. */
    val text: String = "",
    /** Set on meetup cards only. */
    val meetup: Meetup? = null,
    val createdAt: Timestamp? = null,
    /** True until the server has the message (sent offline, or still on its way). Not stored. */
    @get:Exclude val pending: Boolean = false
) {
    companion object {
        const val TYPE_TEXT = "text"
        const val TYPE_MEETUP = "meetup"
        /** Written by the app on an event, e.g. a claim was approved. Shown centred. */
        const val TYPE_SYSTEM = "system"

        const val MAX_TEXT_LENGTH = 1000
        const val MAX_SYSTEM_LENGTH = 300
    }
}

/** A "safe meetup" proposal: a public campus place and a time. The other person accepts or declines. */
data class Meetup(
    val location: String = "",
    val startTime: Timestamp? = null,
    val status: String = STATUS_PENDING
) {
    companion object {
        const val STATUS_PENDING = "pending"
        const val STATUS_ACCEPTED = "accepted"
        const val STATUS_DECLINED = "declined"

        /** Length of the calendar entry for an accepted meetup. */
        const val DURATION_MS = 60 * 60_000L
    }
}

/**
 * What is needed to create a conversation that does not exist yet (with its first message).
 * [contextThumb] is the item's thumbnail; the repository stores a smaller copy.
 */
data class ChatStart(
    val contextType: String,
    val contextId: String,
    val contextTitle: String,
    val contextThumb: String,
    val ownerUid: String,
    val ownerName: String,
    val requesterUid: String,
    val requesterName: String
) {
    val chatId: String get() = Chat.idFor(contextType, contextId, requesterUid)
}

/** What a student sends. */
sealed interface OutgoingMessage {
    data class Text(val text: String) : OutgoingMessage
    data class MeetupProposal(val location: String, val startTime: Timestamp) : OutgoingMessage
}

package com.campusconnect.app.util

import com.campusconnect.app.data.model.ChatMessage
import com.campusconnect.app.data.model.Report

/**
 * The evidence attached to a CHAT report: the last [Report.MAX_EVIDENCE] text messages as
 * "Name: text" lines, oldest first. The reporter's app builds it from the chat it can already
 * read, so admins never need read access to chats. Pure Kotlin (ChatEvidenceTest).
 */
object ChatEvidence {

    /** Longest message text kept per line. */
    const val MAX_LINE = 300

    fun lines(messages: List<ChatMessage>, names: Map<String, String>): List<String> =
        messages
            .filter { it.type == ChatMessage.TYPE_TEXT && it.text.isNotBlank() }
            .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
            .takeLast(Report.MAX_EVIDENCE)
            .map { "${names[it.senderUid] ?: "?"}: ${it.text.trim().take(MAX_LINE)}" }
}

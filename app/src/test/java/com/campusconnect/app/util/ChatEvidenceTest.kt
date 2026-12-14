package com.campusconnect.app.util

import com.campusconnect.app.data.model.ChatMessage
import com.campusconnect.app.data.model.Report
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatEvidenceTest {

    private val names = mapOf("u1" to "Nadia", "u2" to "Arif")

    private fun text(sender: String, text: String, second: Long, type: String = ChatMessage.TYPE_TEXT) =
        ChatMessage(id = "m$second", senderUid = sender, type = type, text = text, createdAt = Timestamp(second, 0))

    @Test
    fun `text messages only, oldest first, as Name colon text`() {
        val lines = ChatEvidence.lines(
            listOf(
                text("u2", "Still available?", 20),
                text("u1", "Hi", 10),
                text("u1", "Meetup proposed", 30, ChatMessage.TYPE_MEETUP),
                text("u1", "  ", 40)
            ),
            names
        )
        assertEquals(listOf("Nadia: Hi", "Arif: Still available?"), lines)
    }

    @Test
    fun `keeps the last twenty and shortens long messages`() {
        val many = (1..30L).map { text("u1", "message $it", it) }
        val lines = ChatEvidence.lines(many, names)
        assertEquals(Report.MAX_EVIDENCE, lines.size)
        assertEquals("Nadia: message 11", lines.first())

        val long = ChatEvidence.lines(listOf(text("u3", "x".repeat(500), 1)), names).single()
        assertEquals("?: " + "x".repeat(ChatEvidence.MAX_LINE), long)
    }
}

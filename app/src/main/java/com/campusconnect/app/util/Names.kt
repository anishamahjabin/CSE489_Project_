package com.campusconnect.app.util

/** Small helpers for showing people's names. Pure Kotlin, so unit tests can use it. */
object Names {

    /** "Ayesha Rahman" -> "Ayesha"; blank -> null. */
    fun firstName(fullName: String?): String? =
        fullName?.trim()?.split(WHITESPACE)?.firstOrNull()?.takeIf { it.isNotEmpty() }

    /** "Ayesha Rahman" -> "AR", "Nabil" -> "N", blank -> "". At most two letters. */
    fun initials(fullName: String?): String {
        val parts = fullName?.trim()?.split(WHITESPACE)?.filter { it.isNotEmpty() }.orEmpty()
        return when {
            parts.isEmpty() -> ""
            parts.size == 1 -> parts[0].take(1).uppercase()
            else -> (parts.first().take(1) + parts.last().take(1)).uppercase()
        }
    }

    private val WHITESPACE = Regex("\\s+")
}

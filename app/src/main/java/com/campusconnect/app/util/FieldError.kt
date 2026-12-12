package com.campusconnect.app.util

/**
 * Why a field of a post form (Lost & Found, Marketplace) is invalid.
 * Carries the limit so the message can say "at least 3 characters".
 */
sealed interface FieldError {
    data object Required : FieldError
    data class TooShort(val min: Int) : FieldError
    data class TooLong(val max: Int) : FieldError
    data object DateInFuture : FieldError
    data object InvalidPrice : FieldError
}

/** Validation for post forms. Pure Kotlin; returns null when the value is valid. */
object PostValidators {
    const val TITLE_MIN = 3
    const val TITLE_MAX = 80
    const val DESCRIPTION_MIN = 10
    const val DESCRIPTION_MAX = 1000
    const val PROOF_QUESTION_MIN = 5
    const val PROOF_QUESTION_MAX = 150
    const val CLAIM_ANSWER_MAX = 300

    fun text(value: String, min: Int, max: Int): FieldError? {
        val trimmed = value.trim()
        return when {
            trimmed.isEmpty() -> FieldError.Required
            trimmed.length < min -> FieldError.TooShort(min)
            trimmed.length > max -> FieldError.TooLong(max)
            else -> null
        }
    }

    fun title(value: String) = text(value, TITLE_MIN, TITLE_MAX)
    fun description(value: String) = text(value, DESCRIPTION_MIN, DESCRIPTION_MAX)

    /** Required only for found posts. */
    fun proofQuestion(value: String, isFound: Boolean): FieldError? =
        if (!isFound) null else text(value, PROOF_QUESTION_MIN, PROOF_QUESTION_MAX)

    fun claimAnswer(value: String) = text(value, 1, CLAIM_ANSWER_MAX)

    /** One of [allowed] must be chosen. */
    fun choice(value: String?, allowed: List<String>): FieldError? =
        if (value.isNullOrEmpty() || value !in allowed) FieldError.Required else null

    /**
     * A date that is not after [today] (things cannot be lost tomorrow). Both values in the
     * same unit, e.g. epoch days.
     */
    fun pastDate(date: Long?, today: Long): FieldError? = when {
        date == null -> FieldError.Required
        date > today -> FieldError.DateInFuture
        else -> null
    }
}

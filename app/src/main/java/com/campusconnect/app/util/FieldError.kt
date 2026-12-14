package com.campusconnect.app.util

import com.campusconnect.app.data.model.Listing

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
    data object TimeInPast : FieldError
    data class CapacityRange(val max: Int) : FieldError
    data class BelowRegistered(val registered: Int) : FieldError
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
    const val RATING_COMMENT_MAX = 300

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

    /**
     * A price typed by the seller: whole taka, 0..[Listing.MAX_PRICE_BDT]. Digits only
     * (grouping commas and spaces are ignored). Returns the price, or the error.
     */
    fun price(text: String): Pair<Long?, FieldError?> {
        val digits = text.filterNot { it == ',' || it.isWhitespace() }
        if (digits.isEmpty()) return null to FieldError.Required
        if (!digits.all { it in '0'..'9' } || digits.length > MAX_PRICE_DIGITS) return null to FieldError.InvalidPrice
        val value = digits.toLong()
        return if (value > Listing.MAX_PRICE_BDT) null to FieldError.InvalidPrice else value to null
    }

    /** At least one meetup spot, all from [allowed]. */
    fun meetupSpots(values: List<String>, allowed: List<String>): FieldError? =
        if (values.isEmpty() || values.any { it !in allowed }) FieldError.Required else null

    /** Optional comment on a rating. */
    fun ratingComment(value: String): FieldError? =
        if (value.trim().length > RATING_COMMENT_MAX) FieldError.TooLong(RATING_COMMENT_MAX) else null

    private const val MAX_PRICE_DIGITS = 9
}

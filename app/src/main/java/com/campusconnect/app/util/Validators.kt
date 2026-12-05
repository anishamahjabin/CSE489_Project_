package com.campusconnect.app.util

/** Why a form field is invalid. The UI turns each value into a friendly message. */
enum class ValidationError {
    REQUIRED,
    NAME_TOO_SHORT,
    INVALID_EMAIL,
    EMAIL_DOMAIN_NOT_ALLOWED,
    PASSWORD_TOO_SHORT,
    PASSWORD_NEEDS_LETTER_AND_NUMBER,
    PASSWORDS_DO_NOT_MATCH
}

/**
 * Form validation rules. Pure Kotlin (no Android classes), so they are fast to unit test.
 * Every function returns null when the value is valid, or the [ValidationError] otherwise.
 */
object Validators {

    const val MIN_PASSWORD_LENGTH = 8
    const val MIN_NAME_LENGTH = 2

    // Simple, readable email pattern: something@something.tld
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun validateRequired(value: String): ValidationError? =
        if (value.isBlank()) ValidationError.REQUIRED else null

    fun validateName(name: String): ValidationError? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> ValidationError.REQUIRED
            trimmed.length < MIN_NAME_LENGTH -> ValidationError.NAME_TOO_SHORT
            else -> null
        }
    }

    /**
     * Checks the email format and, if [allowedDomain] is not empty,
     * that the email ends with "@allowedDomain" (case-insensitive).
     */
    fun validateEmail(
        email: String,
        allowedDomain: String = Constants.ALLOWED_EMAIL_DOMAIN
    ): ValidationError? {
        val trimmed = email.trim()
        val domain = allowedDomain.trim().removePrefix("@").lowercase()
        return when {
            trimmed.isEmpty() -> ValidationError.REQUIRED
            !EMAIL_REGEX.matches(trimmed) -> ValidationError.INVALID_EMAIL
            domain.isNotEmpty() && !trimmed.lowercase().endsWith("@$domain") ->
                ValidationError.EMAIL_DOMAIN_NOT_ALLOWED
            else -> null
        }
    }

    /** At least [MIN_PASSWORD_LENGTH] characters, with at least one letter AND one digit. */
    fun validatePassword(password: String): ValidationError? = when {
        password.isEmpty() -> ValidationError.REQUIRED
        password.length < MIN_PASSWORD_LENGTH -> ValidationError.PASSWORD_TOO_SHORT
        password.none { it.isLetter() } || password.none { it.isDigit() } ->
            ValidationError.PASSWORD_NEEDS_LETTER_AND_NUMBER
        else -> null
    }

    fun validateConfirmPassword(password: String, confirm: String): ValidationError? = when {
        confirm.isEmpty() -> ValidationError.REQUIRED
        password != confirm -> ValidationError.PASSWORDS_DO_NOT_MATCH
        else -> null
    }
}

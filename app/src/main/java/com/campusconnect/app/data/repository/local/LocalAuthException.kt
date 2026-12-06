package com.campusconnect.app.data.repository.local

/** Errors from the phone-only login/sign-up (turned into messages by ErrorMessages). */
class LocalAuthException(val reason: Reason) : Exception(reason.name) {
    enum class Reason { EMAIL_IN_USE, WRONG_CREDENTIALS, RESET_NOT_AVAILABLE }
}

package com.campusconnect.app.util

import androidx.annotation.StringRes
import com.campusconnect.app.FirebaseSetup
import com.campusconnect.app.R
import com.campusconnect.app.data.repository.local.LocalAuthException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestoreException

/** Turns technical exceptions into short, friendly messages (string resource ids). */
object ErrorMessages {

    /** For login, register and password reset (Firebase Auth or phone-only mode). */
    @StringRes
    fun forAuth(e: Throwable): Int = when (e) {
        is LocalAuthException -> when (e.reason) {
            LocalAuthException.Reason.EMAIL_IN_USE -> R.string.error_email_in_use
            LocalAuthException.Reason.WRONG_CREDENTIALS -> R.string.error_wrong_credentials
            LocalAuthException.Reason.RESET_NOT_AVAILABLE -> R.string.error_reset_not_available
        }
        is FirebaseNetworkException -> networkError()
        is FirebaseTooManyRequestsException -> R.string.error_too_many_attempts
        is FirebaseAuthUserCollisionException -> R.string.error_email_in_use
        // WeakPassword is a subclass of InvalidCredentials, so it must be checked first.
        is FirebaseAuthWeakPasswordException -> R.string.error_weak_password
        is FirebaseAuthInvalidUserException -> R.string.error_no_account
        // Note: with Firebase "email enumeration protection" (on by default for new projects)
        // a wrong password AND an unknown email both arrive here, so the message covers both.
        is FirebaseAuthInvalidCredentialsException -> R.string.error_wrong_credentials
        else -> forData(e)
    }

    /**
     * A PC-emulator build cannot reach the emulators (wrong Wi-Fi, PC off, or installed on a
     * real phone built for the Android emulator): say so, instead of "no internet".
     */
    @StringRes
    private fun networkError(): Int =
        if (FirebaseSetup.usingEmulator) R.string.error_emulator_unreachable else R.string.error_network

    /** For Firestore reads/writes. */
    @StringRes
    fun forData(e: Throwable): Int = when {
        e is FirebaseNetworkException -> networkError()
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
            R.string.error_offline
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            R.string.error_permission
        else -> R.string.error_generic
    }
}

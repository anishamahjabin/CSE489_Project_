package com.campusconnect.app.data.repository

/**
 * Sign-up, sign-in and sign-out with email + password.
 *
 * Two implementations:
 * - [com.campusconnect.app.data.repository.firebase.FirebaseAuthRepository]: Firebase Authentication.
 * - [com.campusconnect.app.data.repository.local.LocalAuthRepository]: phone-only mode, accounts
 *   saved on the device (password stored only as a salted PBKDF2 hash).
 *
 * The session is remembered across app restarts in both.
 */
interface AuthRepository {

    /** The signed-in user's id, or null when signed out. */
    val currentUserId: String?

    /** True if this backend can send password-reset emails. */
    val supportsPasswordReset: Boolean

    /** Signs in. Throws if the email/password do not match an account. */
    suspend fun login(email: String, password: String)

    /** Creates the account and its users/{uid} profile (role = "student"), then signs in. */
    suspend fun register(name: String, studentId: String, department: String, email: String, password: String)

    suspend fun sendPasswordReset(email: String)

    /** True if this backend can verify email addresses (Firebase only). */
    val supportsEmailVerification: Boolean

    /** True if the signed-in account's email address is verified. */
    val isEmailVerified: Boolean

    /** Sends a verification link to the signed-in account's email address. */
    suspend fun sendEmailVerification()

    /**
     * Reloads the account from the server (after the user clicked the link) and returns
     * the new [isEmailVerified]. Also refreshes the sign-in token, which the security
     * rules read to allow publicProfiles.verified = true.
     */
    suspend fun refreshEmailVerified(): Boolean

    fun logout()
}

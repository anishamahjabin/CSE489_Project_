package com.campusconnect.app.ui.common

import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.util.PostingPolicy

/**
 * The "verify your email to post" banner's actions, shared by the create screens.
 * Only matters when REQUIRE_VERIFIED_EMAIL_TO_POST is on (see [PostingPolicy]).
 */
class EmailVerification(
    private val policy: PostingPolicy,
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository
) {
    /** True while posting is blocked until the email is verified. */
    val mustVerify: Boolean get() = policy.mustVerifyEmail

    suspend fun sendLink() = authRepository.sendEmailVerification()

    /**
     * Checks again after the user opened the link. When verified, also marks the public
     * profile verified. Returns true if posting is allowed now.
     */
    suspend fun recheck(): Boolean {
        val verified = authRepository.refreshEmailVerified()
        if (verified) authRepository.currentUserId?.let { userRepository.syncPublicProfile(it, emailVerified = true) }
        return !policy.mustVerifyEmail
    }
}

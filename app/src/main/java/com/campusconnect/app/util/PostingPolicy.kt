package com.campusconnect.app.util

import com.campusconnect.app.data.repository.AuthRepository

/**
 * Decides whether the signed-in student may post in Lost & Found and the Marketplace.
 * With [requireVerifiedEmail] on (Constants.REQUIRE_VERIFIED_EMAIL_TO_POST), students whose
 * email is not verified see a banner and cannot post. Backends that cannot verify email
 * (phone-only mode) are never blocked.
 */
class PostingPolicy(
    private val authRepository: AuthRepository,
    private val requireVerifiedEmail: Boolean
) {
    /** True when the "verify your email" banner must be shown and posting is disabled. */
    val mustVerifyEmail: Boolean
        get() = requireVerifiedEmail && authRepository.supportsEmailVerification && !authRepository.isEmailVerified
}

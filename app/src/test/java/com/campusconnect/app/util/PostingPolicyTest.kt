package com.campusconnect.app.util

import com.campusconnect.app.testutil.FakeAuthRepository
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostingPolicyTest {

    @Test
    fun flagOff_neverBlocks() {
        assertFalse(PostingPolicy(FakeAuthRepository(isEmailVerified = false), requireVerifiedEmail = false).mustVerifyEmail)
    }

    @Test
    fun flagOn_unverified_mustVerify() {
        assertTrue(PostingPolicy(FakeAuthRepository(isEmailVerified = false), requireVerifiedEmail = true).mustVerifyEmail)
    }

    @Test
    fun flagOn_verified_canPost() {
        assertFalse(PostingPolicy(FakeAuthRepository(isEmailVerified = true), requireVerifiedEmail = true).mustVerifyEmail)
    }

    @Test
    fun flagOn_backendWithoutVerification_neverBlocks() {
        val phoneOnly = FakeAuthRepository(isEmailVerified = false, supportsEmailVerification = false)
        assertFalse(PostingPolicy(phoneOnly, requireVerifiedEmail = true).mustVerifyEmail)
    }
}

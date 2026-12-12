package com.campusconnect.app.testutil

import com.campusconnect.app.data.repository.AuthRepository

/** In-memory [AuthRepository] for unit tests. */
class FakeAuthRepository(
    override var currentUserId: String? = "me",
    override var isEmailVerified: Boolean = false,
    override val supportsEmailVerification: Boolean = true
) : AuthRepository {
    override val supportsPasswordReset: Boolean = false
    var verificationEmailsSent = 0

    override suspend fun login(email: String, password: String) {
        currentUserId = "me"
    }

    override suspend fun register(name: String, studentId: String, department: String, email: String, password: String) {
        currentUserId = "me"
    }

    override suspend fun sendPasswordReset(email: String) = Unit

    override suspend fun sendEmailVerification() {
        verificationEmailsSent++
    }

    override suspend fun refreshEmailVerified(): Boolean = isEmailVerified

    override fun logout() {
        currentUserId = null
    }
}

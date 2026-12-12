package com.campusconnect.app.data.repository.local

import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.local.LocalAuthException.Reason
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.PasswordHasher
import com.google.firebase.Timestamp
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Phone-only [AuthRepository]: plain email + password, no email verification.
 *
 * Sign up saves the profile with a salted hash of the password ([PasswordHasher]);
 * log in finds the account by email and checks the typed password against that hash.
 * The password itself is never stored or logged.
 */
class LocalAuthRepository(private val store: LocalStore) : AuthRepository {

    override val currentUserId: String? get() = store.sessionUid

    override val supportsPasswordReset: Boolean = false

    override suspend fun login(email: String, password: String) {
        val key = normalize(email)
        val account = store.read { data ->
            data.entries(LocalStore.USERS).firstOrNull { (_, u) -> normalize(u.optString("email")) == key }
                ?.let { (uid, u) -> uid to u.optString(LocalStore.PASSWORD_HASH) }
        }
        val matches = account != null &&
            withContext(Dispatchers.Default) { PasswordHasher.verify(password, account.second) }
        // Same error for "no account" and "wrong password", like Firebase.
        if (!matches) throw LocalAuthException(Reason.WRONG_CREDENTIALS)
        store.sessionUid = account!!.first
    }

    override suspend fun register(
        name: String,
        studentId: String,
        department: String,
        email: String,
        password: String
    ) {
        val hash = withContext(Dispatchers.Default) { PasswordHasher.hash(password) }
        val uid = UUID.randomUUID().toString()
        val user = User(
            uid = uid, name = name, studentId = studentId, department = department,
            email = email, role = Constants.ROLE_STUDENT, createdAt = Timestamp.now()
        )
        store.update { data ->
            val taken = data.entries(LocalStore.USERS).any { (_, u) -> normalize(u.optString("email")) == normalize(email) }
            if (taken) throw LocalAuthException(Reason.EMAIL_IN_USE)
            data.section(LocalStore.USERS).put(uid, user.toJson(hash))
        }
        store.sessionUid = uid // signed in straight after sign-up
    }

    override suspend fun sendPasswordReset(email: String) {
        throw LocalAuthException(Reason.RESET_NOT_AVAILABLE)
    }

    // Phone-only accounts have no real email address to verify.
    override val supportsEmailVerification: Boolean = false
    override val isEmailVerified: Boolean = false
    override suspend fun sendEmailVerification() = Unit
    override suspend fun refreshEmailVerified(): Boolean = false

    override fun logout() {
        store.sessionUid = null
    }

    private fun normalize(email: String) = email.trim().lowercase(Locale.ROOT)
}

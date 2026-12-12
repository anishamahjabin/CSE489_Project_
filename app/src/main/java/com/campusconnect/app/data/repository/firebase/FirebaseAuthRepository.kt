package com.campusconnect.app.data.repository.firebase

import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.util.Constants
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await

/**
 * [AuthRepository] backed by Firebase Authentication (email + password).
 *
 * Passwords are only ever passed to Firebase Auth; they are never stored or logged by the app.
 * Firebase Auth keeps the user signed in across app restarts automatically (session persistence).
 */
class FirebaseAuthRepository(
    private val auth: FirebaseAuth,
    private val userRepository: UserRepository
) : AuthRepository {

    override val currentUserId: String? get() = auth.currentUser?.uid

    override val supportsPasswordReset: Boolean = true

    override suspend fun login(email: String, password: String) {
        auth.signInWithEmailAndPassword(email, password).await()
    }

    /**
     * Creates the Auth account, then the users/{uid} profile (role = "student").
     *
     * If writing the profile fails, the new Auth account is deleted again so the
     * user can simply retry registration instead of being stuck without a profile.
     */
    override suspend fun register(
        name: String,
        studentId: String,
        department: String,
        email: String,
        password: String
    ) {
        val firebaseUser = auth.createUserWithEmailAndPassword(email, password).await().user
            ?: throw IllegalStateException("User was not created")

        val profile = User(
            uid = firebaseUser.uid,
            name = name,
            studentId = studentId,
            department = department,
            email = email,
            role = Constants.ROLE_STUDENT
        )
        try {
            userRepository.createUser(profile)
        } catch (e: Exception) {
            try {
                firebaseUser.delete().await() // best-effort rollback
            } catch (_: Exception) {
                // Ignore: the original error below is the one worth showing.
            }
            throw e
        }
    }

    override suspend fun sendPasswordReset(email: String) {
        auth.sendPasswordResetEmail(email).await()
    }

    override val supportsEmailVerification: Boolean = true

    override val isEmailVerified: Boolean get() = auth.currentUser?.isEmailVerified == true

    override suspend fun sendEmailVerification() {
        val user = auth.currentUser ?: throw IllegalStateException("Not signed in")
        user.sendEmailVerification().await()
    }

    override suspend fun refreshEmailVerified(): Boolean {
        val user = auth.currentUser ?: return false
        user.reload().await()
        val verified = auth.currentUser?.isEmailVerified == true
        if (verified) user.getIdToken(true).await() // new token carries email_verified = true
        return verified
    }

    override fun logout() = auth.signOut()
}

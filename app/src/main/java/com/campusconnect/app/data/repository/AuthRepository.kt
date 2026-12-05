package com.campusconnect.app.data.repository

import com.campusconnect.app.data.model.User
import com.campusconnect.app.util.Constants
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.tasks.await

/**
 * Wraps Firebase Authentication (email + password).
 *
 * Passwords are only ever passed to Firebase Auth; they are never stored or logged by the app.
 * Firebase Auth keeps the user signed in across app restarts automatically (session persistence).
 */
class AuthRepository(
    private val auth: FirebaseAuth,
    private val userRepository: UserRepository
) {

    /** The signed-in Firebase user, or null when signed out. */
    val currentUser: FirebaseUser? get() = auth.currentUser

    suspend fun login(email: String, password: String) {
        auth.signInWithEmailAndPassword(email, password).await()
    }

    /**
     * Creates the Auth account, then the users/{uid} profile (role = "student"),
     * then sends a verification email.
     *
     * If writing the profile fails, the new Auth account is deleted again so the
     * user can simply retry registration instead of being stuck without a profile.
     */
    suspend fun register(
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

        // A failed verification email should not fail the whole registration;
        // the user can resend it from the Profile screen.
        try {
            firebaseUser.sendEmailVerification().await()
        } catch (_: Exception) {
            // Ignored on purpose (see comment above).
        }
    }

    suspend fun sendPasswordReset(email: String) {
        auth.sendPasswordResetEmail(email).await()
    }

    suspend fun sendVerificationEmail() {
        currentUser?.sendEmailVerification()?.await()
    }

    /** Refreshes the user from the server and returns whether the email is now verified. */
    suspend fun reloadIsEmailVerified(): Boolean {
        val user = currentUser ?: return false
        user.reload().await()
        return auth.currentUser?.isEmailVerified == true
    }

    fun logout() = auth.signOut()
}

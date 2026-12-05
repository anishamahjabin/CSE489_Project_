package com.campusconnect.app.data.repository

import com.campusconnect.app.data.model.User
import com.campusconnect.app.util.Constants
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Reads and writes student profiles in the Firestore "users" collection.
 *
 * All functions are `suspend` and must be called from a coroutine
 * (ViewModels use viewModelScope). Failures are thrown as exceptions.
 */
class UserRepository(private val firestore: FirebaseFirestore) {

    private val users get() = firestore.collection(Constants.COLLECTION_USERS)

    /** Creates users/{uid}. Security rules only allow role = "student" here. */
    suspend fun createUser(user: User) {
        users.document(user.uid).set(user).await()
    }

    /** Returns the profile for [uid], or null if the document does not exist. */
    suspend fun getUser(uid: String): User? =
        users.document(uid).get().await().toObject(User::class.java)

    /** Updates only the editable fields (name and department). */
    suspend fun updateProfile(uid: String, name: String, department: String) {
        users.document(uid).update(
            mapOf(Constants.FIELD_NAME to name, Constants.FIELD_DEPARTMENT to department)
        ).await()
    }
}

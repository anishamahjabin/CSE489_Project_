package com.campusconnect.app.data.repository

import com.campusconnect.app.data.model.User
import com.campusconnect.app.util.Constants
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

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

    /**
     * Updates only the editable fields (name and department).
     *
     * @return true if the server confirmed the change; false if the device is offline.
     *         In that case Firestore has saved the change on the device and will
     *         send it automatically when the connection comes back.
     */
    suspend fun updateProfile(uid: String, name: String, department: String): Boolean =
        users.document(uid).update(
            mapOf(Constants.FIELD_NAME to name, Constants.FIELD_DEPARTMENT to department)
        ).awaitOrQueuedOffline()
}

/** How long to wait for the server before treating a write as "queued offline". */
private const val WRITE_TIMEOUT_MS = 10_000L

/**
 * Firestore writes never fail when offline: they are queued and the Task only
 * completes once the server confirms. So we wait a limited time instead of forever.
 * Returns true when confirmed, false when still queued (offline).
 */
suspend fun Task<Void>.awaitOrQueuedOffline(): Boolean =
    withTimeoutOrNull(WRITE_TIMEOUT_MS) { await() } != null

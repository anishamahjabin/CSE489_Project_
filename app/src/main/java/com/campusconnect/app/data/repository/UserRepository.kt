package com.campusconnect.app.data.repository

import com.campusconnect.app.data.model.PublicProfile
import com.campusconnect.app.data.model.NotificationPrefs
import com.campusconnect.app.data.model.User
import kotlinx.coroutines.flow.Flow

/**
 * Reads and writes student profiles: the private users/{uid} document and the
 * public publicProfiles/{uid} document that other students see.
 * All functions are `suspend`; failures are thrown.
 */
interface UserRepository {

    /** Creates the private profile and the public one together. New profiles always get role = "student". */
    suspend fun createUser(user: User)

    /** Returns the profile for [uid], or null if it does not exist. */
    suspend fun getUser(uid: String): User?

    /**
     * Updates only the editable fields (name and department), in both profiles.
     * @return true if saved/confirmed; false if queued offline (Firebase only).
     */
    suspend fun updateProfile(uid: String, name: String, department: String): Boolean

    /** What other students see about [uid] (name, department, verified, rating), or null. */
    suspend fun getPublicProfile(uid: String): PublicProfile?

    /**
     * Makes sure the signed-in user's public profile exists and matches the private one
     * (accounts created before public profiles existed get one here), and marks it verified
     * once [emailVerified] is true.
     */
    suspend fun syncPublicProfile(uid: String, emailVerified: Boolean)

    /** Which system notifications [uid] wants (users/{uid}.notificationPrefs; missing = all on). */
    suspend fun getNotificationPrefs(uid: String): NotificationPrefs

    /** Saves the notification switches. Only the owner may write them (security rules). */
    suspend fun setNotificationPrefs(uid: String, prefs: NotificationPrefs)

    /**
     * Live profile of [uid] (null if it does not exist). Used only while an admin screen or the
     * signed-in shell is visible, to react at once when a role or suspension changes.
     */
    fun observeUser(uid: String): Flow<User?>
}

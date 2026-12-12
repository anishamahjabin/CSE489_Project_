package com.campusconnect.app.data.repository

import com.campusconnect.app.data.model.PublicProfile
import com.campusconnect.app.data.model.User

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
}

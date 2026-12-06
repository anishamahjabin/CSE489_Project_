package com.campusconnect.app.data.repository

import com.campusconnect.app.data.model.User

/** Reads and writes student profiles. All functions are `suspend`; failures are thrown. */
interface UserRepository {

    /** Creates the profile. New profiles always get role = "student". */
    suspend fun createUser(user: User)

    /** Returns the profile for [uid], or null if it does not exist. */
    suspend fun getUser(uid: String): User?

    /**
     * Updates only the editable fields (name and department).
     * @return true if saved/confirmed; false if queued offline (Firebase only).
     */
    suspend fun updateProfile(uid: String, name: String, department: String): Boolean
}

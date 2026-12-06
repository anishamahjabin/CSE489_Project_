package com.campusconnect.app.data.repository.local

import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.util.Constants

/** Phone-only [UserRepository]: profiles live in [LocalStore]. */
class LocalUserRepository(private val store: LocalStore) : UserRepository {

    /** Creates or replaces the profile fields (keeps the stored password hash). */
    override suspend fun createUser(user: User) {
        store.update { data ->
            val users = data.section(LocalStore.USERS)
            val hash = users.optJSONObject(user.uid)?.optString(LocalStore.PASSWORD_HASH).orEmpty()
            users.put(user.uid, user.copy(role = Constants.ROLE_STUDENT).toJson(hash))
        }
    }

    override suspend fun getUser(uid: String): User? = store.read { data ->
        data.optJSONObject(LocalStore.USERS)?.optJSONObject(uid)?.toUser(uid)
    }

    /** Only name and department can change. Always saved immediately (returns true). */
    override suspend fun updateProfile(uid: String, name: String, department: String): Boolean {
        store.update { data ->
            val user = data.section(LocalStore.USERS).optJSONObject(uid)
                ?: throw NoSuchElementException("Profile not found")
            user.put("name", name).put("department", department)
        }
        return true
    }
}

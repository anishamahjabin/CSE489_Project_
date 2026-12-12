package com.campusconnect.app.data.repository.local

import com.campusconnect.app.data.model.PublicProfile
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.util.Constants

/** Phone-only [UserRepository]: profiles live in [LocalStore] (one JSON object per account). */
class LocalUserRepository(private val store: LocalStore) : UserRepository {

    /** Creates or replaces the profile fields (keeps the stored password hash, verified flag and rating). */
    override suspend fun createUser(user: User) {
        store.update { data ->
            val users = data.section(LocalStore.USERS)
            val existing = users.optJSONObject(user.uid)
            val hash = existing?.optString(LocalStore.PASSWORD_HASH).orEmpty()
            val json = user.copy(role = Constants.ROLE_STUDENT, suspended = false).toJson(hash)
            if (existing != null) {
                json.put("verified", existing.optBoolean("verified"))
                    .put("ratingSum", existing.optLong("ratingSum"))
                    .put("ratingCount", existing.optLong("ratingCount"))
            }
            users.put(user.uid, json)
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

    override suspend fun getPublicProfile(uid: String): PublicProfile? = store.read { data ->
        data.optJSONObject(LocalStore.USERS)?.optJSONObject(uid)?.toPublicProfile(uid)
    }

    /** Nothing to sync: on the phone the public fields live in the same JSON object. */
    override suspend fun syncPublicProfile(uid: String, emailVerified: Boolean) = Unit
}

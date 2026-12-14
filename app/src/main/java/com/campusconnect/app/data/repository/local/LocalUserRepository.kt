package com.campusconnect.app.data.repository.local

import com.campusconnect.app.data.model.NotificationPrefs
import com.campusconnect.app.data.model.PublicProfile
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.util.Constants
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import org.json.JSONObject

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

    override suspend fun getNotificationPrefs(uid: String): NotificationPrefs = store.read { data ->
        val json = data.optJSONObject(LocalStore.USERS)?.optJSONObject(uid)?.optJSONObject(KEY_PREFS)
        NotificationPrefs.fromMap(json?.let { prefs -> prefs.keys().asSequence().associateWith { prefs.get(it) } })
    }

    override suspend fun setNotificationPrefs(uid: String, prefs: NotificationPrefs) {
        store.update { data ->
            data.section(LocalStore.USERS).optJSONObject(uid)?.put(KEY_PREFS, JSONObject(prefs.toMap()))
        }
    }

    /** Phone-only mode has no listeners: re-reads the profile every few seconds while collected. */
    override fun observeUser(uid: String): Flow<User?> = flow {
        while (true) {
            emit(getUser(uid))
            delay(POLL_MS)
        }
    }.distinctUntilChanged()

    private companion object {
        const val KEY_PREFS = "notificationPrefs"
        const val POLL_MS = 5_000L
    }
}

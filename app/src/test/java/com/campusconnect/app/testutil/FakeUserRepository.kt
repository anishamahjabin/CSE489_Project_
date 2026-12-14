package com.campusconnect.app.testutil

import com.campusconnect.app.data.model.NotificationPrefs
import com.campusconnect.app.data.model.PublicProfile
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [UserRepository] for unit tests. */
class FakeUserRepository : UserRepository {
    val users = mutableMapOf<String, User>()
    val publicProfiles = mutableMapOf<String, PublicProfile>()
    val syncedVerified = mutableListOf<String>()

    override suspend fun createUser(user: User) {
        users[user.uid] = user
    }

    override suspend fun getUser(uid: String): User? = users[uid]

    override suspend fun updateProfile(uid: String, name: String, department: String): Boolean {
        users[uid] = users.getValue(uid).copy(name = name, department = department)
        return true
    }

    override suspend fun getPublicProfile(uid: String): PublicProfile? = publicProfiles[uid]

    override suspend fun syncPublicProfile(uid: String, emailVerified: Boolean) {
        if (emailVerified) syncedVerified += uid
    }

    val prefs = mutableMapOf<String, NotificationPrefs>()

    override suspend fun getNotificationPrefs(uid: String): NotificationPrefs = prefs[uid] ?: NotificationPrefs()

    override suspend fun setNotificationPrefs(uid: String, prefs: NotificationPrefs) {
        this.prefs[uid] = prefs
    }

    /** Emits the current value; tests push changes through [live]. */
    val live = MutableStateFlow<User?>(null)

    override fun observeUser(uid: String): Flow<User?> = live
}

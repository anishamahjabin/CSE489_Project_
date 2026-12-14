package com.campusconnect.app.data.repository.local

import android.content.Context
import androidx.core.content.edit
import android.util.AtomicFile
import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.data.model.PublicProfile
import com.campusconnect.app.data.model.Registration
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.repository.SampleContent
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.PasswordHasher
import com.google.firebase.Timestamp
import java.io.File
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * The phone-only "database": one JSON file in the app's private storage
 * (other apps cannot read it), plus the signed-in user id in SharedPreferences.
 *
 * Layout: { "users": {uid: {...}}, "notices": {id: {...}}, "events": {id: {...}},
 *           "registrations": {eventId: {uid: {...}}}, "lostFound": {id: {...}},
 *           "listings": {id: {...}}, "favorites": {uid: {...}}, "ratings": {sellerUid: {...}},
 *           "chats": {chatId: {...}}, "notifications": {uid: {...}}, "reports": {id: {...}} }
 *
 * Every change runs inside one lock ([update]) on a copy of the data, which is written
 * with AtomicFile. So a change is all-or-nothing, like a Firestore transaction.
 * On first start the file is filled with [SampleContent] and one demo account.
 */
class LocalStore(context: Context) {

    private val file = AtomicFile(File(context.filesDir, FILE_NAME))
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private var cache: JSONObject? = null

    /** The signed-in user's id (remembered across restarts), or null. */
    var sessionUid: String?
        get() = prefs.getString(KEY_SESSION_UID, null)
        set(value) {
            prefs.edit { if (value == null) remove(KEY_SESSION_UID) else putString(KEY_SESSION_UID, value) }
        }

    /** Reads the data under the lock. */
    suspend fun <T> read(block: (JSONObject) -> T): T = mutex.withLock {
        withContext(Dispatchers.IO) { block(load()) }
    }

    /** Changes the data under the lock; saved only if [block] finishes without throwing. */
    suspend fun <T> update(block: (JSONObject) -> T): T = mutex.withLock {
        withContext(Dispatchers.IO) {
            val copy = JSONObject(load().toString())
            val result = block(copy)
            save(copy)
            result
        }
    }

    private fun load(): JSONObject {
        cache?.let { return it }
        val data = if (file.baseFile.exists()) {
            try {
                JSONObject(String(file.readFully(), Charsets.UTF_8))
            } catch (_: Exception) {
                seed() // unreadable file: start again with the demo data
            }
        } else {
            seed()
        }
        // New app versions add demo content to existing installs (see [upgrade]).
        if (!file.baseFile.exists() || upgrade(data)) save(data)
        cache = data
        return data
    }

    private fun save(data: JSONObject) {
        val out = file.startWrite()
        try {
            out.write(data.toString().toByteArray(Charsets.UTF_8))
            file.finishWrite(out)
            cache = data
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }

    private fun seed(): JSONObject {
        val data = JSONObject()
        SampleContent.notices().forEach { data.section(NOTICES).put(it.id, it.toJson()) }
        SampleContent.events().forEach { data.section(EVENTS).put(it.id, it.toJson()) }
        upgrade(data)
        return data
    }

    /**
     * Adds the demo content of newer app versions that [data] does not have yet.
     * Never overwrites what the user created or changed. Returns true if anything changed.
     */
    private fun upgrade(data: JSONObject): Boolean {
        val version = data.optInt(SEED_VERSION, 0)
        if (version >= CURRENT_SEED_VERSION) return false
        if (version < 2) {
            // v2: the demo accounts (one admin, two verified students) for Lost & Found,
            // Marketplace and Messaging, so two people can try them on one phone.
            val users = data.section(USERS)
            LocalDemoData.accounts().forEach { user ->
                val existing = users.optJSONObject(user.uid)
                if (existing == null) {
                    users.put(user.uid, user.toJson(PasswordHasher.hash(DEMO_PASSWORD), verified = true))
                } else if (!existing.has("verified")) {
                    existing.put("verified", true).put("ratingSum", 0L).put("ratingCount", 0L).put("suspended", false)
                }
            }
        }
        if (version < 3) {
            // v3: demo Lost & Found posts (two matches, a pending claim, a returned item).
            val names = LocalDemoData.accounts().associate { it.uid to it.name }
            val posts = data.section(LOST_FOUND)
            val now = System.currentTimeMillis()
            LocalDemoData.lostFoundPosts().filter { !posts.has(it.id) }.forEach { post ->
                posts.put(post.id, LocalDemoData.toJson(post, names, now))
            }
        }
        if (version < 4) {
            // v4: demo Marketplace listings (one reserved, one sold to Nadia, ready to rate).
            val names = LocalDemoData.accounts().associate { it.uid to it.name }
            val listings = data.section(LISTINGS)
            val now = System.currentTimeMillis()
            LocalDemoData.listings().filter { !listings.has(it.id) }.forEach { listing ->
                listings.put(listing.id, LocalDemoData.toJson(listing, names, now))
            }
        }
        if (version < 5) {
            // v5: demo conversations (one with an accepted meetup; unread messages for Nadia).
            val names = LocalDemoData.accounts().associate { it.uid to it.name }
            val chats = data.section(CHATS)
            val now = System.currentTimeMillis()
            LocalDemoData.chats().forEach { chat ->
                val (id, conversation, messages) = LocalDemoData.toJson(chat, names, now)
                if (!chats.has(id)) {
                    chats.put(id, conversation)
                    data.section(CHAT_MESSAGES).put(id, messages)
                }
            }
        }
        if (version < 6) {
            // v6: Tanvir (student3, the account to suspend in demos) on phones set up before he existed,
            // and three open reports for the admin's Moderation screen.
            val users = data.section(USERS)
            LocalDemoData.accounts().filter { !users.has(it.uid) }.forEach { user ->
                users.put(user.uid, user.toJson(PasswordHasher.hash(DEMO_PASSWORD), verified = true))
            }
            val reports = data.section(REPORTS)
            LocalDemoData.reports(System.currentTimeMillis()).filter { !reports.has(it.first) }.forEach { (id, report) ->
                reports.put(id, report)
            }
        }
        data.put(SEED_VERSION, CURRENT_SEED_VERSION)
        return true
    }

    companion object {
        private const val FILE_NAME = "campusconnect-local.json"
        private const val PREFS_NAME = "campusconnect_session"
        private const val KEY_SESSION_UID = "uid"

        const val USERS = "users"
        const val NOTICES = "notices"
        const val EVENTS = "events"
        const val REGISTRATIONS = "registrations"
        const val NOTIFICATIONS = "notifications"
        const val REPORTS = "reports"
        const val LOST_FOUND = "lostFound"
        const val LISTINGS = "listings"
        const val CHATS = "chats"
        const val CHAT_MESSAGES = "chatMessages"
        const val PASSWORD_HASH = "passwordHash"

        private const val SEED_VERSION = "seedVersion"
        private const val CURRENT_SEED_VERSION = 6

        // Password of every demo account (documented in the README). The accounts exist only on this phone.
        private const val DEMO_PASSWORD = "campus123"
    }
}

// ---------- JSON helpers ----------

/** The child object [name], created if missing. */
internal fun JSONObject.section(name: String): JSONObject =
    optJSONObject(name) ?: JSONObject().also { put(name, it) }

/** All child objects of [name] as (key, value) pairs. */
internal fun JSONObject.entries(name: String): List<Pair<String, JSONObject>> {
    val section = optJSONObject(name) ?: return emptyList()
    return section.keys().asSequence().map { it to section.getJSONObject(it) }.toList()
}

internal fun JSONObject.putTime(key: String, time: Timestamp?) = apply { if (time != null) put(key, time.toDate().time) }
internal fun JSONObject.time(key: String): Timestamp? = if (has(key)) Timestamp(Date(getLong(key))) else null

/**
 * One local account: the [User] fields, the password hash and the public-profile fields
 * (verified, rating). On the phone both "documents" are one JSON object, because nobody
 * else can read the file anyway.
 */
internal fun User.toJson(passwordHash: String, verified: Boolean = false): JSONObject = JSONObject()
    .put("name", name).put("studentId", studentId).put("department", department)
    .put("email", email).put("role", role).put("suspended", suspended)
    .put(LocalStore.PASSWORD_HASH, passwordHash)
    .put("verified", verified).put("ratingSum", 0L).put("ratingCount", 0L)
    .putTime("createdAt", createdAt)

internal fun JSONObject.toUser(uid: String) = User(
    uid = uid, name = optString("name"), studentId = optString("studentId"),
    department = optString("department"), email = optString("email"),
    role = optString("role", Constants.ROLE_STUDENT), suspended = optBoolean("suspended"),
    createdAt = time("createdAt")
)

internal fun JSONObject.toPublicProfile(uid: String) = PublicProfile(
    uid = uid, name = optString("name"), department = optString("department"),
    verified = optBoolean("verified"), ratingSum = optLong("ratingSum"), ratingCount = optLong("ratingCount"),
    createdAt = time("createdAt")
)

internal fun Notice.toJson(): JSONObject = JSONObject()
    .put("title", title).put("body", body).put("category", category)
    .put("pinned", pinned).put("postedBy", postedBy).putTime("createdAt", createdAt)

internal fun JSONObject.toNotice(id: String) = Notice(
    id = id, title = optString("title"), body = optString("body"), category = optString("category"),
    pinned = optBoolean("pinned"), createdAt = time("createdAt"), postedBy = optString("postedBy")
)

internal fun CampusEvent.toJson(): JSONObject = JSONObject()
    .put("title", title).put("description", description).put("venue", venue)
    .put("category", category).put("organizer", organizer).put("capacity", capacity)
    .put("registeredCount", registeredCount).putTime("startTime", startTime).putTime("createdAt", createdAt)

internal fun JSONObject.toEvent(id: String) = CampusEvent(
    id = id, title = optString("title"), description = optString("description"), venue = optString("venue"),
    category = optString("category"), organizer = optString("organizer"), startTime = time("startTime"),
    capacity = optInt("capacity"), registeredCount = optInt("registeredCount"), createdAt = time("createdAt")
)

internal fun Registration.toJson(): JSONObject = JSONObject()
    .put("uid", uid).put("name", name).put("studentId", studentId).putTime("registeredAt", registeredAt)

package com.campusconnect.app.data.repository.local

import android.content.Context
import androidx.core.content.edit
import android.util.AtomicFile
import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.model.Notice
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
 *           "registrations": {eventId: {uid: {...}}} }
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
        if (!file.baseFile.exists()) save(data)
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
        val demo = User(
            uid = DEMO_UID, name = "Test Student", studentId = "22021-1-60-001",
            department = "Computer Science & Engineering", email = DEMO_EMAIL,
            role = Constants.ROLE_STUDENT, createdAt = Timestamp.now()
        )
        data.section(USERS).put(DEMO_UID, demo.toJson(PasswordHasher.hash(DEMO_PASSWORD)))
        return data
    }

    companion object {
        private const val FILE_NAME = "campusconnect-local.json"
        private const val PREFS_NAME = "campusconnect_session"
        private const val KEY_SESSION_UID = "uid"

        const val USERS = "users"
        const val NOTICES = "notices"
        const val EVENTS = "events"
        const val REGISTRATIONS = "registrations"
        const val PASSWORD_HASH = "passwordHash"

        // Demo account created on first start of the phone-only mode (documented in the README).
        private const val DEMO_UID = "demo-student-1"
        private const val DEMO_EMAIL = "student1@campus.edu"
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

private fun JSONObject.putTime(key: String, time: Timestamp?) = apply { if (time != null) put(key, time.toDate().time) }
private fun JSONObject.time(key: String): Timestamp? = if (has(key)) Timestamp(Date(getLong(key))) else null

internal fun User.toJson(passwordHash: String): JSONObject = JSONObject()
    .put("name", name).put("studentId", studentId).put("department", department)
    .put("email", email).put("role", role).put(LocalStore.PASSWORD_HASH, passwordHash)
    .putTime("createdAt", createdAt)

internal fun JSONObject.toUser(uid: String) = User(
    uid = uid, name = optString("name"), studentId = optString("studentId"),
    department = optString("department"), email = optString("email"),
    role = optString("role", Constants.ROLE_STUDENT), createdAt = time("createdAt")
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

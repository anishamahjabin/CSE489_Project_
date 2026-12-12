package com.campusconnect.app.data.repository.local

import com.campusconnect.app.data.model.Claim
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.data.model.User
import com.campusconnect.app.util.Constants
import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.ZoneId
import org.json.JSONArray
import org.json.JSONObject

/**
 * Demo content for the phone-only mode, added by [LocalStore] on first start (and to older
 * installs by its upgrade step). The same accounts are created in the emulator by
 * firebase/seed/seed.mjs. All demo passwords are "campus123" (see README).
 */
internal object LocalDemoData {

    const val STUDENT_1 = "demo-student-1"
    const val STUDENT_2 = "demo-student-2"
    const val ADMIN = "demo-admin"

    fun accounts(): List<User> {
        val now = Timestamp.now()
        return listOf(
            User(
                uid = STUDENT_1, name = "Nadia Rahman", studentId = "22021-1-60-001",
                department = "Computer Science & Engineering", email = "student1@campus.edu",
                role = Constants.ROLE_STUDENT, createdAt = now
            ),
            User(
                uid = STUDENT_2, name = "Arif Hossain", studentId = "22021-1-60-002",
                department = "Business Administration", email = "student2@campus.edu",
                role = Constants.ROLE_STUDENT, createdAt = now
            ),
            User(
                uid = ADMIN, name = "Campus Admin", studentId = "STAFF-0001",
                department = "Computer Science & Engineering", email = "admin@campus.edu",
                role = Constants.ROLE_ADMIN, createdAt = now
            )
        )
    }

    /** A demo Lost & Found post; [claimBy] adds a pending claim from that user. */
    class DemoPost(
        val id: String, val ownerUid: String, val type: String, val title: String, val description: String,
        val category: String, val locationName: String, val daysAgo: Long, val hoursAgo: Long,
        val proofQuestion: String = "", val status: String = LostFoundPost.STATUS_OPEN,
        val top: Int, val bottom: Int,
        val claimBy: String? = null, val claimAnswer: String = ""
    )

    /**
     * Six posts: two obvious lost/found matches (wallet, keys), one pending claim (Arif claims
     * the keys Nadia found) and one returned item. Same content as firebase/seed/data.mjs.
     */
    fun lostFoundPosts(): List<DemoPost> = listOf(
        DemoPost(
            id = "demo-lf-wallet-lost", ownerUid = STUDENT_1, type = LostFoundPost.TYPE_LOST,
            title = "Black leather wallet",
            description = "Black leather wallet with my student ID card and a bus card inside. I think I left it on a table on the second floor of the library.",
            category = "Wallet", locationName = "Library", daysAgo = 2, hoursAgo = 30,
            top = 0xFF37474F.toInt(), bottom = 0xFF102027.toInt()
        ),
        DemoPost(
            id = "demo-lf-wallet-found", ownerUid = STUDENT_2, type = LostFoundPost.TYPE_FOUND,
            title = "Black wallet found in the library",
            description = "Found a black leather wallet on a reading table on the second floor of the library. It has a student ID card inside.",
            category = "Wallet", locationName = "Library", daysAgo = 1, hoursAgo = 20,
            proofQuestion = "What name is on the ID card inside?",
            top = 0xFF546E7A.toInt(), bottom = 0xFF29434E.toInt()
        ),
        DemoPost(
            id = "demo-lf-keys-found", ownerUid = STUDENT_1, type = LostFoundPost.TYPE_FOUND,
            title = "Keys with a red keychain",
            description = "Found a set of three silver keys with a red keychain under a table in the cafeteria, near the drinks counter.",
            category = "Keys", locationName = "Cafeteria", daysAgo = 0, hoursAgo = 5,
            proofQuestion = "What shape is the keychain?", status = LostFoundPost.STATUS_CLAIM_PENDING,
            top = 0xFFE53935.toInt(), bottom = 0xFF8E0000.toInt(),
            claimBy = STUDENT_2, claimAnswer = "It is a small red heart"
        ),
        DemoPost(
            id = "demo-lf-keys-lost", ownerUid = STUDENT_2, type = LostFoundPost.TYPE_LOST,
            title = "Lost my keys (red keychain)",
            description = "Three silver keys on a red keychain. Lost them at lunch in the cafeteria yesterday.",
            category = "Keys", locationName = "Cafeteria", daysAgo = 1, hoursAgo = 18,
            top = 0xFFEF5350.toInt(), bottom = 0xFFB61827.toInt()
        ),
        DemoPost(
            id = "demo-lf-calculator", ownerUid = STUDENT_2, type = LostFoundPost.TYPE_FOUND,
            title = "Scientific calculator",
            description = "Found a scientific calculator left on a desk in the study area after the evening session.",
            category = "Electronics", locationName = "Study Area", daysAgo = 3, hoursAgo = 70,
            proofQuestion = "What is written on the back of it?",
            top = 0xFF1E88E5.toInt(), bottom = 0xFF005CB2.toInt()
        ),
        DemoPost(
            id = "demo-lf-hoodie", ownerUid = STUDENT_1, type = LostFoundPost.TYPE_LOST,
            title = "Grey hoodie",
            description = "Plain grey hoodie, size M, left on a seat in the auditorium after the seminar. Already found, thanks!",
            category = "Clothing", locationName = "Auditorium", daysAgo = 5, hoursAgo = 120,
            status = LostFoundPost.STATUS_RETURNED,
            top = 0xFF9E9E9E.toInt(), bottom = 0xFF616161.toInt()
        )
    )

    /** [post] as a LocalLostFoundRepository JSON object, with generated photos. */
    fun toJson(post: DemoPost, names: Map<String, String>, nowMillis: Long): JSONObject {
        val (thumb, photo) = DemoImages.encode(post.top, post.bottom)
        val created = nowMillis - post.hoursAgo * HOUR_MILLIS
        val eventDate = LocalDate.now().minusDays(post.daysAgo)
            .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val json = JSONObject()
            .put("type", post.type).put("title", post.title).put("description", post.description)
            .put("category", post.category).put("locationName", post.locationName)
            .put("eventDate", eventDate).put("proofQuestion", post.proofQuestion)
            .put("ownerUid", post.ownerUid).put("ownerName", names[post.ownerUid].orEmpty())
            .put("status", post.status).put("thumbBase64", thumb).put("photoCount", 1)
            .put("photos", JSONArray(listOf(photo)))
            .put("createdAt", created).put("updatedAt", created)
        if (post.claimBy != null) {
            json.put("claims", JSONObject().put(post.claimBy, JSONObject()
                .put("claimantName", names[post.claimBy].orEmpty())
                .put("answer", post.claimAnswer)
                .put("status", Claim.STATUS_PENDING)
                .put("createdAt", created + HOUR_MILLIS)))
        }
        return json
    }

    private const val HOUR_MILLIS = 3_600_000L
}

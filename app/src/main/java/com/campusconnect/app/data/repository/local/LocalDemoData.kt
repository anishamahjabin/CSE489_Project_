package com.campusconnect.app.data.repository.local

import com.campusconnect.app.data.model.Chat
import com.campusconnect.app.data.model.ChatMessage
import com.campusconnect.app.data.model.Claim
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.data.model.Meetup
import com.campusconnect.app.data.model.Report
import com.campusconnect.app.data.model.ReportReason
import com.campusconnect.app.data.model.ReportTarget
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
    const val STUDENT_3 = "demo-student-3"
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
                uid = STUDENT_3, name = "Tanvir Ahmed", studentId = "22021-1-60-003",
                department = "Electrical & Electronic Engineering", email = "student3@campus.edu",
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

    /** A demo listing; [soldTo] = the buyer of a sold one (who can rate the seller). */
    class DemoListing(
        val id: String, val sellerUid: String, val title: String, val description: String,
        val priceBdt: Long, val negotiable: Boolean, val condition: String, val category: String,
        val meetupSpots: List<String>, val hoursAgo: Long, val status: String = Listing.STATUS_AVAILABLE,
        val soldTo: String = "", val top: Int, val bottom: Int
    )

    /**
     * Six listings: one reserved, and one sold by Arif to Nadia that Nadia can rate.
     * Same content as firebase/seed/data.mjs.
     */
    fun listings(): List<DemoListing> = listOf(
        DemoListing(
            id = "demo-listing-calculus", sellerUid = STUDENT_1, title = "Calculus textbook, 8th edition",
            description = "Used for one semester. A few pencil notes in the first chapters, no torn pages.",
            priceBdt = 650, negotiable = true, condition = Listing.CONDITION_GOOD, category = "Books",
            meetupSpots = listOf("Library", "Study Area"), hoursAgo = 3,
            top = 0xFF5C6BC0.toInt(), bottom = 0xFF26418F.toInt()
        ),
        DemoListing(
            id = "demo-listing-lamp", sellerUid = STUDENT_2, title = "LED desk lamp with USB port",
            description = "Three brightness levels and a USB port for charging your phone. Works perfectly.",
            priceBdt = 900, negotiable = false, condition = Listing.CONDITION_LIKE_NEW, category = "Electronics",
            meetupSpots = listOf("Main Gate", "Reception Lobby"), hoursAgo = 8,
            top = 0xFFFFB300.toInt(), bottom = 0xFFC68400.toInt()
        ),
        DemoListing(
            id = "demo-listing-chair", sellerUid = STUDENT_2, title = "Study chair",
            description = "Comfortable chair with adjustable height. Moving out, so it has to go this week.",
            priceBdt = 2500, negotiable = true, condition = Listing.CONDITION_GOOD, category = "Furniture",
            meetupSpots = listOf("Main Gate"), hoursAgo = 26,
            top = 0xFF8D6E63.toInt(), bottom = 0xFF5F4339.toInt()
        ),
        DemoListing(
            id = "demo-listing-hoodie", sellerUid = STUDENT_1, title = "Campus hoodie, size L",
            description = "Never worn, still has the tag. Bought the wrong size at the club fair.",
            priceBdt = 800, negotiable = false, condition = Listing.CONDITION_NEW, category = "Clothing",
            meetupSpots = listOf("Cafeteria"), hoursAgo = 30, status = Listing.STATUS_RESERVED,
            top = 0xFF26A69A.toInt(), bottom = 0xFF00766C.toInt()
        ),
        DemoListing(
            id = "demo-listing-calculator", sellerUid = STUDENT_1, title = "Scientific calculator",
            description = "Allowed in exams. Comes with its hard cover and a new battery.",
            priceBdt = 1800, negotiable = true, condition = Listing.CONDITION_LIKE_NEW, category = "Electronics",
            meetupSpots = listOf("Library"), hoursAgo = 50,
            top = 0xFF42A5F5.toInt(), bottom = 0xFF0077C2.toInt()
        ),
        DemoListing(
            id = "demo-listing-notes", sellerUid = STUDENT_2, title = "Organic chemistry notes",
            description = "Complete handwritten notes for the whole course, with solved past papers.",
            priceBdt = 300, negotiable = false, condition = Listing.CONDITION_FAIR, category = "Stationery",
            meetupSpots = listOf("Library"), hoursAgo = 72, status = Listing.STATUS_SOLD, soldTo = STUDENT_1,
            top = 0xFFAB47BC.toInt(), bottom = 0xFF790E8B.toInt()
        )
    )

    /** [listing] as a LocalMarketplaceRepository JSON object, with a generated photo. */
    fun toJson(listing: DemoListing, names: Map<String, String>, nowMillis: Long): JSONObject {
        val (thumb, photo) = DemoImages.encode(listing.top, listing.bottom, square = true)
        val created = nowMillis - listing.hoursAgo * HOUR_MILLIS
        return JSONObject()
            .put("title", listing.title).put("description", listing.description)
            .put("priceBdt", listing.priceBdt).put("negotiable", listing.negotiable)
            .put("condition", listing.condition).put("category", listing.category)
            .put("meetupSpots", JSONArray(listing.meetupSpots))
            .put("thumbBase64", thumb).put("photoCount", 1).put("photos", JSONArray(listOf(photo)))
            .put("sellerUid", listing.sellerUid).put("sellerName", names[listing.sellerUid].orEmpty())
            .put("status", listing.status).put("soldToUid", listing.soldTo)
            .put("createdAt", created).put("updatedAt", created)
    }

    /** A demo conversation: [requesterUid] asked about the item; [messages] oldest first. */
    class DemoChat(
        val contextType: String, val contextId: String, val requesterUid: String,
        val unread: Map<String, Long>, val messages: List<DemoMessage>
    )

    /** A text, or (with [meetupLocation]) an accepted meetup tomorrow at 15:00. */
    class DemoMessage(val fromUid: String, val minutesAgo: Long, val text: String = "", val meetupLocation: String? = null)

    /**
     * Three conversations between Nadia and Arif: the sold notes, the lamp (an ACCEPTED meetup;
     * one unread for Nadia) and the keys Nadia found and Arif claimed (one unread for Nadia).
     * Same content as CHATS in firebase/seed/data.mjs.
     */
    fun chats(): List<DemoChat> = listOf(
        DemoChat(
            Chat.CONTEXT_LISTING, "demo-listing-notes", STUDENT_1, mapOf(STUDENT_1 to 0L, STUDENT_2 to 0L),
            listOf(
                DemoMessage(STUDENT_1, 74 * 60, "Hi Arif! Are the organic chemistry notes still available?"),
                DemoMessage(STUDENT_2, 73 * 60 + 30, "Yes, they are. They include all the solved past papers."),
                DemoMessage(STUDENT_1, 73 * 60, "Great, I will take them. Can we meet at the Library tomorrow?"),
                DemoMessage(STUDENT_2, 72 * 60 + 30, "Sure, see you there.")
            )
        ),
        DemoChat(
            Chat.CONTEXT_LISTING, "demo-listing-lamp", STUDENT_1, mapOf(STUDENT_1 to 1L, STUDENT_2 to 0L),
            listOf(
                DemoMessage(STUDENT_1, 5 * 60, "Hi! Does the lamp come with its charging cable?"),
                DemoMessage(STUDENT_2, 4 * 60 + 30, "Yes, the cable is included and it works perfectly."),
                DemoMessage(STUDENT_1, 4 * 60, meetupLocation = "Main Gate"),
                DemoMessage(STUDENT_2, 3 * 60 + 30, "Accepted. See you at the Main Gate!")
            )
        ),
        DemoChat(
            Chat.CONTEXT_LOST_FOUND, "demo-lf-keys-found", STUDENT_2, mapOf(STUDENT_1 to 1L, STUDENT_2 to 0L),
            listOf(DemoMessage(STUDENT_2, 60, "Hi Nadia, I think these are my keys. The keychain is a small red heart."))
        )
    )

    /** [chat] as LocalChatRepository JSON: its id, the conversation, and its messages by id. */
    fun toJson(chat: DemoChat, names: Map<String, String>, nowMillis: Long): Triple<String, JSONObject, JSONObject> {
        val listing = listings().firstOrNull { it.id == chat.contextId }
        val post = lostFoundPosts().firstOrNull { it.id == chat.contextId }
        val title = listing?.title ?: post?.title.orEmpty()
        val ownerUid = listing?.sellerUid ?: post?.ownerUid.orEmpty()
        val thumb = if (listing != null) DemoImages.chatThumb(listing.top, listing.bottom, square = true)
        else post?.let { DemoImages.chatThumb(it.top, it.bottom, square = false) }.orEmpty()
        val zone = ZoneId.systemDefault()
        val meetupStart = LocalDate.now(zone).plusDays(1).atTime(MEETUP_HOUR, 0).atZone(zone).toInstant().toEpochMilli()

        val messages = JSONObject()
        chat.messages.forEachIndexed { index, m ->
            val json = JSONObject().put("senderUid", m.fromUid).put("createdAt", nowMillis - m.minutesAgo * MINUTE_MILLIS)
            if (m.meetupLocation != null) {
                json.put("type", ChatMessage.TYPE_MEETUP).put("text", "").put("meetup", JSONObject()
                    .put("location", m.meetupLocation).put("startTime", meetupStart).put("status", Meetup.STATUS_ACCEPTED))
            } else {
                json.put("type", ChatMessage.TYPE_TEXT).put("text", m.text)
            }
            messages.put("demo-m${index + 1}", json)
        }
        val last = chat.messages.last()
        val conversation = JSONObject()
            .put("contextType", chat.contextType).put("contextId", chat.contextId)
            .put("contextTitle", title).put("contextThumb", thumb)
            .put("participantIds", JSONArray(listOf(chat.requesterUid, ownerUid)))
            .put("participantNames", JSONObject()
                .put(chat.requesterUid, names[chat.requesterUid].orEmpty())
                .put(ownerUid, names[ownerUid].orEmpty()))
            .put("lastMessage", last.meetupLocation ?: last.text)
            .put("lastMessageAt", nowMillis - last.minutesAgo * MINUTE_MILLIS)
            .put("lastSenderUid", last.fromUid)
            .put("lastMessageId", "demo-m${chat.messages.size}")
            .put("unread", JSONObject(chat.unread))
            .put("viewing", JSONObject())
            .put("createdAt", nowMillis - chat.messages.first().minutesAgo * MINUTE_MILLIS)
        return Triple(Chat.idFor(chat.contextType, chat.contextId, chat.requesterUid), conversation, messages)
    }

    private const val HOUR_MILLIS = 3_600_000L
    private const val MINUTE_MILLIS = 60_000L
    private const val MEETUP_HOUR = 15

    /**
     * Three open reports for the admin's Moderation demo, the same as the PC seed: a listing
     * (Arif's chair), a conversation with its evidence lines (the lamp chat) and a user (Tanvir).
     * @return report id to its LocalReportRepository JSON.
     */
    fun reports(nowMillis: Long): List<Pair<String, JSONObject>> {
        fun report(reporter: String, target: ReportTarget, targetId: String, owner: String, reason: ReportReason,
                   details: String, hoursAgo: Long, evidence: List<String> = emptyList()) =
            Report.idFor(reporter, target, targetId) to JSONObject()
                .put("targetType", target.code).put("targetId", targetId).put("targetOwnerUid", owner)
                .put("reason", reason.code).put("details", details).put("reporterUid", reporter)
                .put("status", Report.STATUS_OPEN).put("createdAt", nowMillis - hoursAgo * HOUR_MS)
                .put("evidence", JSONArray(evidence))
        val lampChat = Chat.idFor(Chat.CONTEXT_LISTING, "demo-listing-lamp", STUDENT_1)
        return listOf(
            report(STUDENT_1, ReportTarget.LISTING, "demo-listing-chair", STUDENT_2, ReportReason.SCAM,
                "The photo looks like a different chair from a shop website.", hoursAgo = 3),
            report(STUDENT_2, ReportTarget.CHAT, lampChat, STUDENT_1, ReportReason.OFFENSIVE,
                "Rude replies about the price.", hoursAgo = 6,
                evidence = listOf(
                    "Nadia Rahman: Hi! Does the lamp come with its charging cable?",
                    "Arif Hossain: Yes, the cable is included and it works perfectly.",
                    "Arif Hossain: Accepted. See you at the Main Gate!"
                )),
            report(STUDENT_1, ReportTarget.USER, STUDENT_3, STUDENT_3, ReportReason.SPAM,
                "Sends the same advert to everyone.", hoursAgo = 26)
        )
    }

    private const val HOUR_MS = 60L * 60 * 1000
}

package com.campusconnect.app.data.repository

import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.util.Constants
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Date
import kotlinx.coroutines.tasks.await

/**
 * DEMO ONLY: writes 6 sample notices and 5 upcoming sample events so the lists
 * are not empty during a demo. The button that calls this is shown only in debug
 * builds AND only to users whose role is "admin" (the security rules also allow
 * these writes for admins only).
 *
 * Documents use fixed ids ("sample-notice-1", ...), so pressing the button twice
 * updates the same documents instead of creating duplicates. Existing events are
 * skipped so that their registeredCount is never reset.
 */
class SampleDataRepository(private val firestore: FirebaseFirestore) {

    /** Returns true if the server confirmed the write, false if queued offline. */
    suspend fun loadSampleData(): Boolean {
        val eventsRef = firestore.collection(Constants.COLLECTION_EVENTS)
        val noticesRef = firestore.collection(Constants.COLLECTION_NOTICES)

        // Find sample events that already exist, so we don't overwrite their counts.
        val existingEventIds = sampleEvents().map { it.first }.filter { id ->
            eventsRef.document(id).get().await().exists()
        }

        val batch = firestore.batch() // all writes succeed or fail together
        sampleNotices().forEach { (id, notice) -> batch.set(noticesRef.document(id), notice) }
        sampleEvents()
            .filter { (id, _) -> id !in existingEventIds }
            .forEach { (id, event) -> batch.set(eventsRef.document(id), event) }
        return batch.commit().awaitOrQueuedOffline()
    }

    // ---------- Sample content ----------

    /** A time [days] ago (negative) or ahead (positive), as a Firestore Timestamp. */
    private fun daysFromNow(days: Long, hour: Int = 10, minute: Int = 0): Timestamp {
        val zone = ZoneId.systemDefault()
        val dateTime = ZonedDateTime.of(LocalDate.now(zone).plusDays(days), LocalTime.of(hour, minute), zone)
        return Timestamp(Date.from(dateTime.toInstant()))
    }

    private fun sampleNotices(): List<Pair<String, Notice>> = listOf(
        "sample-notice-1" to Notice(
            title = "Mid-term examination schedule published",
            body = "The mid-term examination schedule for all undergraduate courses is now available. " +
                "Exams start next week. Please check your course codes, rooms and times carefully, " +
                "and bring your student ID card to every exam. Contact your department office if you find a clash.",
            category = "Academic", pinned = true,
            createdAt = daysFromNow(-1, 9, 0), postedBy = "Office of the Controller of Examinations"
        ),
        "sample-notice-2" to Notice(
            title = "Tuition fee payment deadline",
            body = "The last date to pay tuition fees for this semester without a late fine is the 20th of this month. " +
                "Payments can be made at the campus bank booth or through the online payment portal.",
            category = "Administrative", pinned = true,
            createdAt = daysFromNow(-4, 11, 30), postedBy = "Accounts Office"
        ),
        "sample-notice-3" to Notice(
            title = "Library hours extended during exams",
            body = "To support exam preparation, the central library will stay open from 8:00 AM to 10:00 PM, " +
                "including Fridays, until the end of the mid-term exams. Group study rooms can be booked at the front desk.",
            category = "General", pinned = false,
            createdAt = daysFromNow(0, 8, 15), postedBy = "Central Library"
        ),
        "sample-notice-4" to Notice(
            title = "Programming Club: weekly problem-solving session",
            body = "Join the Programming Club every Tuesday at 3:00 PM in Lab 4 for a friendly problem-solving session. " +
                "Beginners are welcome. Bring your laptop if you have one.",
            category = "Club", pinned = false,
            createdAt = daysFromNow(-2, 14, 0), postedBy = "Computer Programming Club"
        ),
        "sample-notice-5" to Notice(
            title = "Campus Wi-Fi maintenance on Saturday",
            body = "Campus Wi-Fi will be unavailable on Saturday from 7:00 AM to 11:00 AM for scheduled maintenance. " +
                "Wired connections in the computer labs will not be affected.",
            category = "General", pinned = false,
            createdAt = daysFromNow(-3, 16, 45), postedBy = "IT Services"
        ),
        "sample-notice-6" to Notice(
            title = "Course registration for next semester opens soon",
            body = "Online course registration for next semester opens on the 1st of next month. " +
                "Meet your academic advisor before registering and clear any outstanding dues to avoid registration holds.",
            category = "Academic", pinned = false,
            createdAt = daysFromNow(-6, 10, 0), postedBy = "Office of the Registrar"
        )
    )

    private fun sampleEvents(): List<Pair<String, CampusEvent>> = listOf(
        "sample-event-1" to CampusEvent(
            title = "Workshop: Android Apps with Kotlin",
            description = "A hands-on beginner workshop: build your first Android screen with Kotlin and Material Design. " +
                "Seats are very limited, so register early!",
            venue = "Computer Lab 3", category = "Club", organizer = "Computer Programming Club",
            startTime = daysFromNow(2, 14, 30), capacity = 2, registeredCount = 0, // tiny capacity to demo "Event full"
            createdAt = Timestamp.now()
        ),
        "sample-event-2" to CampusEvent(
            title = "Intra-University Programming Contest",
            description = "Teams of up to three solve algorithmic problems in five hours. Prizes for the top three teams " +
                "and certificates for all participants.",
            venue = "Main Building, Room 630", category = "Academic", organizer = "Department of CSE",
            startTime = daysFromNow(3, 10, 0), capacity = 60, registeredCount = 0,
            createdAt = Timestamp.now()
        ),
        "sample-event-3" to CampusEvent(
            title = "Inter-Department Football Final",
            description = "Cheer for your department in the final match of the inter-department football tournament.",
            venue = "University Playground", category = "Sports", organizer = "Sports Club",
            startTime = daysFromNow(5, 16, 0), capacity = 300, registeredCount = 0,
            createdAt = Timestamp.now()
        ),
        "sample-event-4" to CampusEvent(
            title = "Career Fair: Meet Top Employers",
            description = "Meet recruiters from leading software, telecom and banking companies. Bring printed copies of your CV. " +
                "Short talks on internships and interview preparation throughout the day.",
            venue = "Multipurpose Hall", category = "Career", organizer = "Career Services Office",
            startTime = daysFromNow(7, 9, 30), capacity = 200, registeredCount = 0,
            createdAt = Timestamp.now()
        ),
        "sample-event-5" to CampusEvent(
            title = "Cultural Evening and Music Night",
            description = "An evening of music, dance and drama performed by students. Food stalls open from 5:00 PM.",
            venue = "Open-Air Amphitheatre", category = "Cultural", organizer = "Cultural Club",
            startTime = daysFromNow(10, 18, 0), capacity = 150, registeredCount = 0,
            createdAt = Timestamp.now()
        )
    )
}

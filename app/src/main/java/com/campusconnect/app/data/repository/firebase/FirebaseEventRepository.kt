package com.campusconnect.app.data.repository.firebase

import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.model.Registration
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.repository.EventRepository
import com.campusconnect.app.data.repository.RegistrationResult
import com.campusconnect.app.util.Constants
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

/**
 * [EventRepository] backed by Firestore.
 *
 * Registering uses a Firestore TRANSACTION: it reads the event and the student's
 * registration, checks capacity, then writes both changes together. If two students
 * grab the last seat at the same moment, Firestore retries one of them, which then
 * sees the event is full. So the event can never be over-booked.
 */
class FirebaseEventRepository(private val firestore: FirebaseFirestore) : EventRepository {

    private val events get() = firestore.collection(Constants.COLLECTION_EVENTS)

    private fun registrationRef(eventId: String, uid: String) =
        events.document(eventId).collection(Constants.COLLECTION_REGISTRATIONS).document(uid)

    /** Events that have not started yet, soonest first. */
    override suspend fun getUpcomingEvents(): List<CampusEvent> =
        events
            .whereGreaterThanOrEqualTo(Constants.FIELD_START_TIME, Timestamp.now())
            .orderBy(Constants.FIELD_START_TIME, Query.Direction.ASCENDING)
            .get().await()
            .requireServerOrCache()
            .toObjects(CampusEvent::class.java)

    /** Same query as [getUpcomingEvents], but only the first [limit] documents are read. */
    override suspend fun getNextEvents(limit: Long): List<CampusEvent> =
        events
            .whereGreaterThanOrEqualTo(Constants.FIELD_START_TIME, Timestamp.now())
            .orderBy(Constants.FIELD_START_TIME, Query.Direction.ASCENDING)
            .limit(limit)
            .get().await()
            .requireServerOrCache()
            .toObjects(CampusEvent::class.java)

    /** One event, or null if it was deleted. */
    override suspend fun getEvent(eventId: String): CampusEvent? =
        events.document(eventId).get().await().toObject(CampusEvent::class.java)

    /** True if [uid] is registered for the event. */
    override suspend fun isRegistered(eventId: String, uid: String): Boolean =
        registrationRef(eventId, uid).get().await().exists()

    /**
     * Registers [user] for the event (transaction):
     * creates registrations/{uid} and adds 1 to registeredCount, unless the event is full.
     */
    override suspend fun register(eventId: String, user: User): RegistrationResult {
        val eventRef = events.document(eventId)
        val regRef = registrationRef(eventId, user.uid)

        return firestore.runTransaction { transaction ->
            // In a transaction, all reads must happen before any writes.
            val event = transaction.get(eventRef).toObject(CampusEvent::class.java)
                ?: throw FirebaseFirestoreException("Event not found", FirebaseFirestoreException.Code.NOT_FOUND)
            val alreadyRegistered = transaction.get(regRef).exists()

            when {
                alreadyRegistered -> RegistrationResult.ALREADY_REGISTERED
                event.isFull -> RegistrationResult.EVENT_FULL
                else -> {
                    transaction.set(regRef, Registration(uid = user.uid, name = user.name, studentId = user.studentId))
                    transaction.update(eventRef, Constants.FIELD_REGISTERED_COUNT, event.registeredCount + 1)
                    RegistrationResult.REGISTERED
                }
            }
        }.await()
    }

    /**
     * Cancels [uid]'s registration (transaction):
     * deletes registrations/{uid} and subtracts 1 from registeredCount.
     */
    override suspend fun unregister(eventId: String, uid: String): RegistrationResult {
        val eventRef = events.document(eventId)
        val regRef = registrationRef(eventId, uid)

        return firestore.runTransaction { transaction ->
            val event = transaction.get(eventRef).toObject(CampusEvent::class.java)
                ?: throw FirebaseFirestoreException("Event not found", FirebaseFirestoreException.Code.NOT_FOUND)
            val registered = transaction.get(regRef).exists()

            if (!registered) {
                RegistrationResult.NOT_REGISTERED
            } else {
                transaction.delete(regRef)
                transaction.update(eventRef, Constants.FIELD_REGISTERED_COUNT, event.registeredCount - 1)
                RegistrationResult.CANCELLED
            }
        }.await()
    }
}

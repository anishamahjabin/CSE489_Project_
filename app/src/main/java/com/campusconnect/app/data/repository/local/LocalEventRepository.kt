package com.campusconnect.app.data.repository.local

import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.model.Registration
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.repository.EventRepository
import com.campusconnect.app.data.repository.RegistrationResult
import com.google.firebase.Timestamp

/**
 * Phone-only [EventRepository]. Register / cancel run inside [LocalStore.update]
 * (one lock + all-or-nothing save), the on-device equivalent of a Firestore transaction:
 * the capacity check and the two writes can never be interleaved with another change.
 */
class LocalEventRepository(private val store: LocalStore) : EventRepository {

    override suspend fun getUpcomingEvents(): List<CampusEvent> {
        val now = Timestamp.now()
        return store.read { data -> data.entries(LocalStore.EVENTS).map { (id, e) -> e.toEvent(id) } }
            .filter { it.startTime != null && it.startTime >= now }
            .sortedBy { it.startTime }
    }

    override suspend fun getNextEvents(limit: Long): List<CampusEvent> =
        getUpcomingEvents().take(limit.toInt())

    override suspend fun getEvent(eventId: String): CampusEvent? = store.read { data ->
        data.optJSONObject(LocalStore.EVENTS)?.optJSONObject(eventId)?.toEvent(eventId)
    }

    override suspend fun isRegistered(eventId: String, uid: String): Boolean = store.read { data ->
        data.optJSONObject(LocalStore.REGISTRATIONS)?.optJSONObject(eventId)?.has(uid) == true
    }

    override suspend fun register(eventId: String, user: User): RegistrationResult = store.update { data ->
        val eventJson = data.section(LocalStore.EVENTS).optJSONObject(eventId)
            ?: throw NoSuchElementException("Event not found")
        val event = eventJson.toEvent(eventId)
        val registrations = data.section(LocalStore.REGISTRATIONS).section(eventId)
        when {
            registrations.has(user.uid) -> RegistrationResult.ALREADY_REGISTERED
            event.isFull -> RegistrationResult.EVENT_FULL
            else -> {
                registrations.put(
                    user.uid,
                    Registration(user.uid, user.name, user.studentId, Timestamp.now()).toJson()
                )
                eventJson.put("registeredCount", event.registeredCount + 1)
                RegistrationResult.REGISTERED
            }
        }
    }

    override suspend fun unregister(eventId: String, uid: String): RegistrationResult = store.update { data ->
        val eventJson = data.section(LocalStore.EVENTS).optJSONObject(eventId)
            ?: throw NoSuchElementException("Event not found")
        val registrations = data.section(LocalStore.REGISTRATIONS).section(eventId)
        if (!registrations.has(uid)) {
            RegistrationResult.NOT_REGISTERED
        } else {
            registrations.remove(uid)
            eventJson.put("registeredCount", (eventJson.optInt("registeredCount") - 1).coerceAtLeast(0))
            RegistrationResult.CANCELLED
        }
    }
}

package com.campusconnect.app.data.repository

import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.model.User

/** What happened when the user tapped Register / Cancel. */
enum class RegistrationResult { REGISTERED, CANCELLED, EVENT_FULL, ALREADY_REGISTERED, NOT_REGISTERED }

/**
 * Reads events and registers / unregisters the current student.
 *
 * Register and cancel are ATOMIC in both implementations (a Firestore transaction,
 * or a lock around the on-device store), so an event can never be over-booked.
 */
interface EventRepository {

    /** Events that have not started yet, soonest first. */
    suspend fun getUpcomingEvents(): List<CampusEvent>

    /** The next [limit] upcoming events, soonest first (Home screen carousel). */
    suspend fun getNextEvents(limit: Long): List<CampusEvent>

    /** One event, or null if it was deleted. */
    suspend fun getEvent(eventId: String): CampusEvent?

    /** True if [uid] is registered for the event. */
    suspend fun isRegistered(eventId: String, uid: String): Boolean

    /** Adds a registration and +1 to registeredCount, unless already registered or full. */
    suspend fun register(eventId: String, user: User): RegistrationResult

    /** Removes the registration and −1 from registeredCount. */
    suspend fun unregister(eventId: String, uid: String): RegistrationResult
}

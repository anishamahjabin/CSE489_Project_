package com.campusconnect.app.notifications

import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.EventRepository

/**
 * Makes the scheduled reminders match the user's registrations. Runs after login and on app
 * start, and is idempotent: running it twice gives the same result.
 *
 * For each of the next [MAX_EVENTS] upcoming events: registered = schedule (which replaces an
 * older reminder, so a changed start time is fixed); not registered = cancel (a registration
 * cancelled on another phone loses its reminder here). Reminders in the past are skipped.
 */
class ReminderReconciler(
    private val events: EventRepository,
    private val auth: AuthRepository,
    private val scheduler: ReminderScheduler
) {
    /** @return how many reminders are scheduled after the run. */
    suspend fun reconcile(): Int {
        val uid = auth.currentUserId ?: return 0
        var scheduled = 0
        for (event in events.getNextEvents(MAX_EVENTS)) {
            val start = event.startTime?.toDate()?.time ?: continue
            if (events.isRegistered(event.id, uid)) {
                if (scheduler.schedule(event.id, event.title, start)) scheduled++
            } else {
                scheduler.cancel(event.id)
            }
        }
        return scheduled
    }

    companion object {
        /** Bounded: one registration read per event. Events further away are caught on a later run. */
        const val MAX_EVENTS = 50L
    }
}

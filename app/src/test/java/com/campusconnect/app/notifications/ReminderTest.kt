package com.campusconnect.app.notifications

import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.repository.EventRepository
import com.campusconnect.app.data.repository.RegistrationResult
import com.campusconnect.app.testutil.FakeAuthRepository
import com.google.firebase.Timestamp
import java.util.Date
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderTest {

    private val hour = ReminderPlan.LEAD_MILLIS

    @Test
    fun `reminder fires one hour before the start`() {
        assertEquals(2 * hour, ReminderPlan.delayMillis(startMillis = 3 * hour, nowMillis = 0))
    }

    @Test
    fun `no reminder when that moment has passed`() {
        assertNull(ReminderPlan.delayMillis(startMillis = hour, nowMillis = 0))
        assertNull(ReminderPlan.delayMillis(startMillis = hour / 2, nowMillis = 0))
    }

    @Test
    fun `work names are unique per event`() {
        assertEquals("event_reminder_e1", ReminderPlan.workName("e1"))
    }

    /** Remembers what is scheduled, like WorkManager's unique work with REPLACE. */
    private class FakeScheduler(private val now: Long) : ReminderScheduler {
        val scheduled = mutableMapOf<String, Long>()
        override fun schedule(eventId: String, title: String, startMillis: Long): Boolean {
            if (ReminderPlan.delayMillis(startMillis, now) == null) {
                scheduled.remove(eventId)
                return false
            }
            scheduled[eventId] = startMillis
            return true
        }
        override fun cancel(eventId: String) {
            scheduled.remove(eventId)
        }
        override fun cancelAll() = scheduled.clear()
    }

    private class FakeEvents(val events: List<CampusEvent>, val registered: Set<String>) : EventRepository {
        override suspend fun getUpcomingEvents() = events
        override suspend fun getNextEvents(limit: Long) = events.take(limit.toInt())
        override suspend fun getEvent(eventId: String) = events.firstOrNull { it.id == eventId }
        override suspend fun isRegistered(eventId: String, uid: String) = eventId in registered
        override suspend fun register(eventId: String, user: User) = RegistrationResult.REGISTERED
        override suspend fun unregister(eventId: String, uid: String) = RegistrationResult.CANCELLED
    }

    private fun event(id: String, startMillis: Long) = CampusEvent(id = id, title = id, startTime = Timestamp(Date(startMillis)))

    @Test
    fun `reconcile schedules registered events, cancels the rest and skips past reminders`() = runTest {
        val now = System.currentTimeMillis()
        val scheduler = FakeScheduler(now)
        scheduler.scheduled["e2"] = now + 5 * hour // registration cancelled on another phone
        val events = FakeEvents(
            listOf(event("e1", now + 3 * hour), event("e2", now + 5 * hour), event("e3", now + hour / 2)),
            registered = setOf("e1", "e3")
        )
        val count = ReminderReconciler(events, FakeAuthRepository(), scheduler).reconcile()

        assertEquals(1, count)
        assertEquals(mapOf("e1" to now + 3 * hour), scheduler.scheduled)
    }

    @Test
    fun `reconcile is idempotent and fixes a moved start time`() = runTest {
        val now = System.currentTimeMillis()
        val scheduler = FakeScheduler(now)
        scheduler.scheduled["e1"] = now + 3 * hour
        val moved = FakeEvents(listOf(event("e1", now + 6 * hour)), registered = setOf("e1"))
        val reconciler = ReminderReconciler(moved, FakeAuthRepository(), scheduler)

        reconciler.reconcile()
        reconciler.reconcile()

        assertEquals(mapOf("e1" to now + 6 * hour), scheduler.scheduled)
    }

    @Test
    fun `reconcile does nothing when signed out`() = runTest {
        val scheduler = FakeScheduler(0)
        val events = FakeEvents(listOf(event("e1", 10 * hour)), registered = setOf("e1"))
        assertEquals(0, ReminderReconciler(events, FakeAuthRepository(currentUserId = null), scheduler).reconcile())
        assertEquals(emptyMap<String, Long>(), scheduler.scheduled)
    }
}

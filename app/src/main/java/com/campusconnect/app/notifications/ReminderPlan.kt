package com.campusconnect.app.notifications

/**
 * When an event reminder fires: [LEAD_MILLIS] (1 hour) before the event starts.
 * One unique piece of work per event ([workName]), so scheduling again replaces the old
 * reminder (a changed start time is fixed) instead of adding a second one.
 */
object ReminderPlan {

    const val LEAD_MILLIS = 60 * 60 * 1000L

    /** Tag on every reminder, so logout can cancel them all. */
    const val TAG = "event_reminder"

    fun workName(eventId: String): String = "event_reminder_$eventId"

    /** Milliseconds from [nowMillis] until the reminder, or null when that moment has passed. */
    fun delayMillis(startMillis: Long, nowMillis: Long): Long? {
        val remindAt = startMillis - LEAD_MILLIS
        return if (remindAt <= nowMillis) null else remindAt - nowMillis
    }
}

/** Schedules and cancels event reminders (WorkManager on the phone; a fake in tests). */
interface ReminderScheduler {
    /** @return true if a reminder was scheduled; false if its time has already passed. */
    fun schedule(eventId: String, title: String, startMillis: Long): Boolean
    fun cancel(eventId: String)
    fun cancelAll()
}

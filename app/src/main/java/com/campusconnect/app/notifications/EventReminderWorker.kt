package com.campusconnect.app.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.campusconnect.app.CampusConnectApp
import kotlin.coroutines.cancellation.CancellationException

/**
 * Runs 1 hour before an event and shows the reminder. Before showing it, it checks (when the
 * server is reachable) that the event still exists and has not moved; a moved event is
 * rescheduled instead. The Events switch in Notification settings can turn reminders off.
 */
class EventReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val eventId = inputData.getString(KEY_EVENT_ID) ?: return Result.success()
        var title = inputData.getString(KEY_TITLE).orEmpty()
        var start = inputData.getLong(KEY_START, 0L)
        val container = (applicationContext as CampusConnectApp).container
        val uid = container.authRepository.currentUserId ?: return Result.success() // logged out

        try {
            val event = container.eventRepository.getEvent(eventId) ?: return Result.success() // deleted
            val current = event.startTime?.toDate()?.time ?: start
            if (current != start) {
                container.reminderScheduler.schedule(eventId, event.title, current) // moved: fire later
                return Result.success()
            }
            title = event.title
            start = current
            if (!container.userRepository.getNotificationPrefs(uid).events) return Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Offline: remind with the saved details rather than not at all.
        }
        container.systemNotifier.showEventReminder(eventId, title, start)
        return Result.success()
    }

    companion object {
        const val KEY_EVENT_ID = "eventId"
        const val KEY_TITLE = "title"
        const val KEY_START = "startMillis"
    }
}

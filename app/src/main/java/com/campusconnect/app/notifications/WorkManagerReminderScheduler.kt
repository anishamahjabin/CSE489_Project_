package com.campusconnect.app.notifications

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

/**
 * [ReminderScheduler] on WorkManager: one unique one-time work per event
 * ("event_reminder_{eventId}", REPLACE), so scheduling again only moves the reminder.
 * WorkManager keeps the work across app restarts and reboots.
 */
class WorkManagerReminderScheduler(
    context: Context,
    private val clock: () -> Long = System::currentTimeMillis
) : ReminderScheduler {

    private val workManager = WorkManager.getInstance(context.applicationContext)

    override fun schedule(eventId: String, title: String, startMillis: Long): Boolean {
        val delay = ReminderPlan.delayMillis(startMillis, clock())
        if (delay == null) {
            cancel(eventId) // too late for a reminder: make sure no old one fires
            return false
        }
        val request = OneTimeWorkRequestBuilder<EventReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    EventReminderWorker.KEY_EVENT_ID to eventId,
                    EventReminderWorker.KEY_TITLE to title,
                    EventReminderWorker.KEY_START to startMillis
                )
            )
            .addTag(ReminderPlan.TAG)
            .build()
        workManager.enqueueUniqueWork(ReminderPlan.workName(eventId), ExistingWorkPolicy.REPLACE, request)
        return true
    }

    override fun cancel(eventId: String) {
        workManager.cancelUniqueWork(ReminderPlan.workName(eventId))
    }

    override fun cancelAll() {
        workManager.cancelAllWorkByTag(ReminderPlan.TAG)
    }
}

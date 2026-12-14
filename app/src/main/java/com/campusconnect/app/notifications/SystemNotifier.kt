package com.campusconnect.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.TaskStackBuilder
import androidx.core.content.ContextCompat
import com.campusconnect.app.R
import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.ui.MainActivity
import com.campusconnect.app.util.DateFormats
import com.google.firebase.Timestamp
import java.util.Date

/**
 * Shows SYSTEM notifications (the status bar), one channel per [NotificationKind].
 * Every tap goes through an immutable PendingIntent that rebuilds the task
 * (TaskStackBuilder): MainActivity opens on the right tab with the target screen on top.
 */
class SystemNotifier(context: Context) {

    private val context = context.applicationContext
    private val manager = NotificationManagerCompat.from(this.context)

    /** Creates the four channels (safe to call on every start). */
    fun createChannels() {
        val system = context.getSystemService(NotificationManager::class.java) ?: return
        NotificationKind.entries.forEach { kind ->
            val (name, description) = channelTexts(kind)
            val importance = if (kind == NotificationKind.MESSAGES) {
                NotificationManager.IMPORTANCE_HIGH // heads-up, like other chat apps
            } else {
                NotificationManager.IMPORTANCE_DEFAULT
            }
            val channel = NotificationChannel(channelId(kind), context.getString(name), importance)
            channel.description = context.getString(description)
            system.createNotificationChannel(channel)
        }
    }

    /** One notification item (message, claim, rating, admin messages). */
    fun show(item: AppNotification) {
        val requestCode = item.id.hashCode()
        val builder = base(NotificationFormatter.kindOf(item.type), item.title, item.body)
        builder.setContentIntent(contentIntent(item.route, item.args, requestCode))
        post(NotificationFormatter.systemTag(item), builder)
    }

    /** "Starts in 1 hour": an event reminder (WorkManager). */
    fun showEventReminder(eventId: String, title: String, startMillis: Long) {
        val (route, args) = NotificationRouter.eventRoute(eventId)
        val body = context.getString(R.string.reminder_body, DateFormats.dateTime(Timestamp(Date(startMillis))))
        val builder = base(NotificationKind.EVENTS, context.getString(R.string.reminder_title, title), body)
        builder.setContentIntent(contentIntent(route, args, ("reminder$eventId").hashCode()))
        post("reminder:$eventId", builder)
    }

    /** A push sent to the "announcements" topic (Firebase console). [noticeId] = notice to open, if any. */
    fun showAnnouncement(title: String, body: String, noticeId: String?) {
        val builder = base(NotificationKind.ANNOUNCEMENTS, title.ifBlank { context.getString(R.string.channel_announcements) }, body)
        if (!noticeId.isNullOrBlank()) {
            val (route, args) = NotificationRouter.noticeRoute(noticeId)
            builder.setContentIntent(contentIntent(route, args, ("notice$noticeId").hashCode()))
        }
        post("notice:${noticeId.orEmpty()}", builder)
    }

    /** Removes the notification of a chat when that chat is opened. */
    fun cancelChat(chatId: String) = manager.cancel(NotificationFormatter.chatTag(chatId), NOTIFICATION_ID)

    /** Logout: nothing from the previous account stays in the status bar. */
    fun cancelAll() = manager.cancelAll()

    private fun base(kind: NotificationKind, title: String, body: String) =
        NotificationCompat.Builder(context, channelId(kind))
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(if (kind == NotificationKind.MESSAGES) NotificationCompat.CATEGORY_MESSAGE else NotificationCompat.CATEGORY_EVENT)
            .setPriority(if (kind == NotificationKind.MESSAGES) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)

    /** Opens MainActivity in a fresh task with the route in its extras (see MainActivity.openFromIntent). */
    private fun contentIntent(route: String, args: Map<String, String>, requestCode: Int): PendingIntent? {
        val intent = Intent(context, MainActivity::class.java)
        NotificationRouter.toExtras(route, args).forEach { (key, value) -> intent.putExtra(key, value) }
        return TaskStackBuilder.create(context)
            .addNextIntentWithParentStack(intent)
            .getPendingIntent(requestCode, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    /** Posts only when allowed: Android 13+ needs POST_NOTIFICATIONS; the user may also block the app. */
    private fun post(tag: String, builder: NotificationCompat.Builder) {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (granted && manager.areNotificationsEnabled()) manager.notify(tag, NOTIFICATION_ID, builder.build())
    }

    private fun channelTexts(kind: NotificationKind): Pair<Int, Int> = when (kind) {
        NotificationKind.MESSAGES -> R.string.channel_messages to R.string.channel_messages_description
        NotificationKind.EVENTS -> R.string.channel_events to R.string.channel_events_description
        NotificationKind.ANNOUNCEMENTS -> R.string.channel_announcements to R.string.channel_announcements_description
        NotificationKind.LOST_FOUND -> R.string.channel_lost_found to R.string.channel_lost_found_description
    }

    companion object {
        /** Notifications are told apart by tag; the id is always this. */
        private const val NOTIFICATION_ID = 1

        fun channelId(kind: NotificationKind): String = when (kind) {
            NotificationKind.MESSAGES -> "messages"
            NotificationKind.EVENTS -> "events"
            NotificationKind.ANNOUNCEMENTS -> "announcements"
            NotificationKind.LOST_FOUND -> "lost_found"
        }
    }
}

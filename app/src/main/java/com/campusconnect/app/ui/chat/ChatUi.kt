package com.campusconnect.app.ui.chat

import android.content.Context
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Chat
import com.campusconnect.app.data.model.Meetup
import com.campusconnect.app.util.ChatTimeline
import com.campusconnect.app.util.DateFormats
import com.campusconnect.app.util.DayLabel
import com.google.firebase.Timestamp
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Words for the messaging screens (from strings.xml), in the device's time zone. */
object ChatUi {

    fun dayText(context: Context, label: DayLabel): String = when (label) {
        DayLabel.Today -> context.getString(R.string.day_today)
        DayLabel.Yesterday -> context.getString(R.string.day_yesterday)
        is DayLabel.Weekday -> label.date.format(DateTimeFormatter.ofPattern("EEEE", Locale.getDefault()))
        is DayLabel.Date -> label.date.format(
            DateTimeFormatter.ofPattern(if (label.sameYear) "d MMM" else "d MMM yyyy", Locale.getDefault())
        )
    }

    /** The Inbox time column: "3:30 PM" today, otherwise "Yesterday", a weekday or a date. */
    fun inboxTime(context: Context, time: Timestamp?): String {
        if (time == null) return ""
        return when (val label = ChatTimeline.inboxLabel(time, Timestamp.now())) {
            DayLabel.Today -> DateFormats.time(time)
            else -> dayText(context, label)
        }
    }

    fun contextTypeLabel(context: Context, contextType: String): String = context.getString(
        if (contextType == Chat.CONTEXT_LOST_FOUND) R.string.chat_type_lost_found else R.string.chat_type_listing
    )

    fun meetupStatus(context: Context, status: String): String = context.getString(
        when (status) {
            Meetup.STATUS_ACCEPTED -> R.string.meetup_status_accepted
            Meetup.STATUS_DECLINED -> R.string.meetup_status_declined
            else -> R.string.meetup_status_pending
        }
    )
}

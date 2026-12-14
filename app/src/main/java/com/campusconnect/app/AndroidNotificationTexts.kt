package com.campusconnect.app

import android.content.Context
import com.campusconnect.app.data.model.ModerationAction
import com.campusconnect.app.data.repository.NotificationTexts
import com.campusconnect.app.data.repository.NotificationTexts.Text
import com.campusconnect.app.util.DateFormats
import com.google.firebase.Timestamp

/** [NotificationTexts] from strings.xml (in the sender's language). */
class AndroidNotificationTexts(private val context: Context) : NotificationTexts {

    override fun claimReceived(itemTitle: String, claimantName: String) = Text(
        context.getString(R.string.notif_claim_received_title),
        context.getString(R.string.notif_claim_received_body, claimantName, itemTitle)
    )

    override fun claimApproved(itemTitle: String) = Text(
        context.getString(R.string.notif_claim_approved_title),
        context.getString(R.string.notif_claim_approved_body, itemTitle)
    )

    override fun claimRejected(itemTitle: String) = Text(
        context.getString(R.string.notif_claim_rejected_title),
        context.getString(R.string.notif_claim_rejected_body, itemTitle)
    )

    override fun listingSold(itemTitle: String, sellerName: String) = Text(
        context.getString(R.string.notif_listing_sold_title),
        context.getString(R.string.notif_listing_sold_body, sellerName, itemTitle)
    )

    override fun ratingReceived(itemTitle: String, raterName: String, stars: Int) = Text(
        context.getString(R.string.notif_rating_received_title),
        context.resources.getQuantityString(R.plurals.notif_rating_received_body, stars, raterName, stars, itemTitle)
    )

    override fun meetupPreview(location: String, startTime: Timestamp): String =
        context.getString(R.string.chat_meetup_preview, location, DateFormats.dateTime(startTime))

    override fun meetupAnswered(answererName: String, accepted: Boolean, location: String) = Text(
        answererName,
        context.getString(if (accepted) R.string.notif_meetup_accepted_body else R.string.notif_meetup_declined_body, location)
    )

    override fun claimApprovedChatMessage(itemTitle: String): String =
        context.getString(R.string.chat_system_claim_approved, itemTitle)

    override fun eventChanged(eventTitle: String) = Text(
        context.getString(R.string.notif_event_changed_title),
        context.getString(R.string.notif_event_changed_body, eventTitle)
    )

    override fun eventCancelled(eventTitle: String) = Text(
        context.getString(R.string.notif_event_cancelled_title),
        context.getString(R.string.notif_event_cancelled_body, eventTitle)
    )

    override fun contentRemoved(itemTitle: String, note: String) = Text(
        context.getString(R.string.notif_content_removed_title),
        withNote(context.getString(R.string.notif_content_removed_body, itemTitle), note)
    )

    override fun warned(subject: String, note: String) = Text(
        context.getString(R.string.notif_warning_title),
        withNote(context.getString(R.string.notif_warning_body, subjectText(subject)), note)
    )

    override fun suspended(note: String) = Text(
        context.getString(R.string.notif_suspended_title),
        withNote(context.getString(R.string.notif_suspended_body), note)
    )

    override fun reportHandled(action: ModerationAction, subject: String) = Text(
        context.getString(R.string.notif_report_handled_title),
        context.getString(
            when (action) {
                ModerationAction.DISMISS -> R.string.notif_report_dismissed_body
                ModerationAction.REMOVE_CONTENT -> R.string.notif_report_removed_body
                ModerationAction.WARN -> R.string.notif_report_warned_body
                ModerationAction.SUSPEND -> R.string.notif_report_suspended_body
            },
            subjectText(subject)
        )
    )

    /** “Study chair”, or a neutral phrase when the reported thing has no title (or is gone). */
    private fun subjectText(subject: String): String =
        if (subject.isBlank()) context.getString(R.string.notif_subject_generic)
        else context.getString(R.string.notif_subject_quoted, subject.trim())

    /** Adds the admin's note on a new line, when there is one. */
    private fun withNote(body: String, note: String): String =
        if (note.isBlank()) body else context.getString(R.string.notif_with_note, body, note.trim())
}

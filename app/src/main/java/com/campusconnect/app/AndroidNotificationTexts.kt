package com.campusconnect.app

import android.content.Context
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
}

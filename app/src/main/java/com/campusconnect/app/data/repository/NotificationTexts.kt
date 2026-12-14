package com.campusconnect.app.data.repository

import com.google.firebase.Timestamp

/**
 * The words of notifications that one user's action sends to another
 * (implemented with string resources in AndroidNotificationTexts).
 */
interface NotificationTexts {
    class Text(val title: String, val body: String)

    fun claimReceived(itemTitle: String, claimantName: String): Text
    fun claimApproved(itemTitle: String): Text
    fun claimRejected(itemTitle: String): Text
    fun listingSold(itemTitle: String, sellerName: String): Text
    fun ratingReceived(itemTitle: String, raterName: String, stars: Int): Text

    /** A chat message: the sender's name and the message preview. */
    fun newMessage(senderName: String, preview: String): Text = Text(senderName, preview)

    /** The inbox preview of a meetup proposal, e.g. "Meetup proposed: Library, Mon 14 Dec • 3:00 PM". */
    fun meetupPreview(location: String, startTime: Timestamp): String

    /** Sent to the proposer when the other person accepts or declines. */
    fun meetupAnswered(answererName: String, accepted: Boolean, location: String): Text

    /** The system message posted in the chat when a claim is approved. */
    fun claimApprovedChatMessage(itemTitle: String): String
}

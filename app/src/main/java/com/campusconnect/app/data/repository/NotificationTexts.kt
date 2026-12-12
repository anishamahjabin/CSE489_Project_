package com.campusconnect.app.data.repository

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
}

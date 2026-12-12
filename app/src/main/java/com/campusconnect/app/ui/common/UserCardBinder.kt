package com.campusconnect.app.ui.common

import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import androidx.core.view.isVisible
import com.campusconnect.app.R
import com.campusconnect.app.data.model.PublicProfile
import com.campusconnect.app.databinding.ViewUserCardBinding
import com.campusconnect.app.util.Names
import com.campusconnect.app.util.Ratings

/**
 * Fills the shared user card (view_user_card.xml).
 *
 * [fallbackName] is the name saved on the item itself (e.g. sellerName), shown while the
 * public profile loads or if it cannot be loaded. [onClick] opens the public profile;
 * null makes the card non-clickable (e.g. on your own items).
 */
fun ViewUserCardBinding.bind(fallbackName: String, profile: PublicProfile?, onClick: (() -> Unit)?) {
    val context = root.context
    val name = profile?.name?.takeIf { it.isNotBlank() } ?: fallbackName
    textName.text = name
    textAvatar.text = Names.initials(name)

    val department = profile?.department.orEmpty()
    textDepartment.isVisible = department.isNotBlank()
    textDepartment.text = department

    val verified = profile?.verified == true
    textVerified.isVisible = verified

    val parts = mutableListOf(name)
    if (department.isNotBlank()) parts += department
    if (verified) parts += context.getString(R.string.user_verified)

    ratingRow.isVisible = profile != null
    if (profile != null) {
        if (profile.ratingCount > 0) {
            val average = Ratings.average(profile.ratingSum, profile.ratingCount)
            val formatted = Ratings.formatAverage(average)
            val count = profile.ratingCount.toInt()
            ratingBar.isVisible = true
            ratingBar.rating = Ratings.starsForBar(average)
            textRating.text = context.getString(R.string.rating_short, formatted, count)
            parts += context.resources.getQuantityString(R.plurals.cd_rating, count, formatted, count)
        } else {
            ratingBar.isVisible = false
            textRating.setText(R.string.rating_none)
            parts += context.getString(R.string.rating_none)
        }
    }

    // TalkBack reads the whole card as one item, e.g. "Nadia Rahman, CSE, Verified student, Rated 4.5 ...".
    userCard.contentDescription = parts.joinToString(", ")
    userCard.isClickable = onClick != null
    userCard.isFocusable = onClick != null
    if (onClick != null) {
        userCard.setOnClickListener { onClick() }
        ViewCompat.replaceAccessibilityAction(
            userCard, AccessibilityActionCompat.ACTION_CLICK, context.getString(R.string.action_open_profile), null
        )
    } else {
        userCard.setOnClickListener(null)
    }
}

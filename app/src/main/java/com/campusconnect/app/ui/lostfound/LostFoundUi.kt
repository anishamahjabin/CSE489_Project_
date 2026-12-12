package com.campusconnect.app.ui.lostfound

import android.content.Context
import android.widget.TextView
import com.campusconnect.app.R
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.util.MatchScorer
import com.google.android.material.color.MaterialColors

/** Shared labels and colours for Lost & Found screens. */
object LostFoundUi {

    fun statusLabel(context: Context, status: String): String = context.getString(
        when (status) {
            LostFoundPost.STATUS_CLAIM_PENDING -> R.string.lf_status_claim_pending
            LostFoundPost.STATUS_RETURNED -> R.string.lf_status_returned
            else -> R.string.lf_status_open
        }
    )

    fun typeLabel(context: Context, type: String): String =
        context.getString(if (type == LostFoundPost.TYPE_FOUND) R.string.lf_type_found else R.string.lf_type_lost)

    /** "Lost on Sat, 5 Dec" / "Found on Sat, 5 Dec". */
    fun dateLine(context: Context, post: LostFoundPost, date: String): String =
        context.getString(if (post.isFound) R.string.lf_found_on else R.string.lf_lost_on, date)

    /** Status tag: open = primary, claim pending = tertiary, returned = neutral. */
    fun styleStatus(tag: TextView, status: String) {
        tag.text = statusLabel(tag.context, status)
        val (background, textColor) = when (status) {
            LostFoundPost.STATUS_CLAIM_PENDING -> R.drawable.bg_tag_tertiary to com.google.android.material.R.attr.colorOnTertiaryContainer
            LostFoundPost.STATUS_RETURNED -> R.drawable.bg_tag_neutral to com.google.android.material.R.attr.colorOnSurfaceVariant
            else -> R.drawable.bg_tag_primary to com.google.android.material.R.attr.colorOnPrimaryContainer
        }
        tag.setBackgroundResource(background)
        tag.setTextColor(MaterialColors.getColor(tag, textColor))
    }

    /** Type tag on the detail screen: lost = error container, found = primary container. */
    fun styleType(tag: TextView, type: String) {
        tag.text = typeLabel(tag.context, type)
        val found = type == LostFoundPost.TYPE_FOUND
        tag.setBackgroundResource(if (found) R.drawable.bg_tag_primary else R.drawable.bg_tag_error)
        tag.setTextColor(MaterialColors.getColor(tag,
            if (found) com.google.android.material.R.attr.colorOnPrimaryContainer
            else com.google.android.material.R.attr.colorOnErrorContainer))
    }

    fun matchLabel(context: Context, level: MatchScorer.Level): String = context.getString(
        when (level) {
            MatchScorer.Level.STRONG -> R.string.lf_match_strong
            MatchScorer.Level.GOOD -> R.string.lf_match_good
            MatchScorer.Level.POSSIBLE -> R.string.lf_match_possible
        }
    )
}

/** The parts of a post that [MatchScorer] compares. */
fun LostFoundPost.toMatchCandidate() = MatchScorer.Candidate(
    id = id,
    ownerUid = ownerUid,
    type = type,
    category = category,
    locationName = locationName,
    eventDateMillis = eventDate?.toDate()?.time,
    text = "$title $description"
)

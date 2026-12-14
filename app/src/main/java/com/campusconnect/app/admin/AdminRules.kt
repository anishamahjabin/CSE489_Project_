package com.campusconnect.app.admin

import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.model.EventDraft
import com.campusconnect.app.data.model.User
import com.campusconnect.app.util.Constants

/**
 * Small admin decisions in pure Kotlin (AdminRulesTest). The Firestore rules enforce the
 * same things on the server; these give the UI the right buttons and messages.
 */
object AdminRules {

    /** Most recipients notified about one event change, so one batch stays under Firestore's 500 writes. */
    const val MAX_EVENT_RECIPIENTS = 400

    /** Why [actorUid] may not suspend [target], or null if allowed. */
    enum class SuspendBlock { SELF, ADMIN }

    fun suspendBlock(actorUid: String, target: User): SuspendBlock? = when {
        target.uid == actorUid -> SuspendBlock.SELF
        target.role == Constants.ROLE_ADMIN -> SuspendBlock.ADMIN
        else -> null
    }

    /** Registrants are told when the date/time or the venue changes (not for typo fixes in the text). */
    fun isSignificantChange(old: CampusEvent, new: EventDraft): Boolean =
        old.startTime?.seconds != new.startTime.seconds || old.venue.trim() != new.venue.trim()

    /** Users matching [query]: name contains it, or the student ID / email starts with it (case-insensitive). */
    fun searchUsers(users: List<User>, query: String): List<User> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return users
        return users.filter {
            it.name.lowercase().contains(q) || it.studentId.lowercase().startsWith(q) || it.email.lowercase().startsWith(q)
        }
    }

    /** Splits [items] into chunks of at most [size] (Firestore batches hold 500 writes). */
    fun <T> batches(items: List<T>, size: Int = BATCH_SIZE): List<List<T>> = items.chunked(size)

    /** Writes per batch when deleting subcollections (below Firestore's limit of 500). */
    const val BATCH_SIZE = 450
}

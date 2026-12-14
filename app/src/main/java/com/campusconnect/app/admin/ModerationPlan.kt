package com.campusconnect.app.admin

import com.campusconnect.app.data.model.ModerationAction
import com.campusconnect.app.data.model.Report
import com.campusconnect.app.data.model.ReportTarget

/**
 * What one moderation decision does, worked out before anything is written (pure Kotlin,
 * ModerationPlanTest). The repository then applies the plan in batches.
 */
data class ModerationPlan(
    /** New report status: dismissed or resolved. */
    val status: String,
    /** Delete the listing / Lost & Found post (with its photos and claims). */
    val removeContent: Boolean,
    /** Send the owner a "warning" notification. */
    val warnOwner: Boolean,
    /** Set users/{owner}.suspended = true. */
    val suspendOwner: Boolean,
    /** The reporter always hears back ("report_resolved"). */
    val notifyReporter: Boolean = true
) {
    companion object {
        /** Which actions make sense for a report about [target]. Chats and users have no content to remove. */
        fun actionsFor(target: ReportTarget?): List<ModerationAction> = when (target) {
            ReportTarget.LISTING, ReportTarget.LOST_FOUND -> ModerationAction.entries
            ReportTarget.USER, ReportTarget.CHAT -> ModerationAction.entries - ModerationAction.REMOVE_CONTENT
            null -> listOf(ModerationAction.DISMISS)
        }

        fun of(report: Report, action: ModerationAction): ModerationPlan {
            val target = ReportTarget.fromCode(report.targetType)
            require(action in actionsFor(target)) { "$action is not possible for ${report.targetType}" }
            require(report.status == Report.STATUS_OPEN) { "Report already handled" }
            return when (action) {
                ModerationAction.DISMISS -> ModerationPlan(Report.STATUS_DISMISSED, false, false, false)
                // Removing content also tells the owner why it disappeared.
                ModerationAction.REMOVE_CONTENT -> ModerationPlan(Report.STATUS_RESOLVED, true, true, false)
                ModerationAction.WARN -> ModerationPlan(Report.STATUS_RESOLVED, false, true, false)
                // A suspended owner is told too: they can still read their own notifications.
                ModerationAction.SUSPEND -> ModerationPlan(Report.STATUS_RESOLVED, false, true, true)
            }
        }
    }
}

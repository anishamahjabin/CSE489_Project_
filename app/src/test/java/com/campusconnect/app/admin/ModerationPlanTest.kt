package com.campusconnect.app.admin

import com.campusconnect.app.data.model.ModerationAction
import com.campusconnect.app.data.model.Report
import com.campusconnect.app.data.model.ReportTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModerationPlanTest {

    private fun report(target: ReportTarget, status: String = Report.STATUS_OPEN) =
        Report(id = "r1", targetType = target.code, targetId = "t1", targetOwnerUid = "owner", reporterUid = "me", status = status)

    @Test
    fun `listings and lost and found posts get all four decisions`() {
        assertEquals(ModerationAction.entries, ModerationPlan.actionsFor(ReportTarget.LISTING))
        assertEquals(ModerationAction.entries, ModerationPlan.actionsFor(ReportTarget.LOST_FOUND))
    }

    @Test
    fun `users and chats have nothing to remove`() {
        assertFalse(ModerationAction.REMOVE_CONTENT in ModerationPlan.actionsFor(ReportTarget.USER))
        assertFalse(ModerationAction.REMOVE_CONTENT in ModerationPlan.actionsFor(ReportTarget.CHAT))
        assertTrue(ModerationAction.SUSPEND in ModerationPlan.actionsFor(ReportTarget.CHAT))
    }

    @Test
    fun `an unknown target can only be dismissed`() {
        assertEquals(listOf(ModerationAction.DISMISS), ModerationPlan.actionsFor(null))
    }

    @Test
    fun `dismiss changes nothing but the status`() {
        val plan = ModerationPlan.of(report(ReportTarget.LISTING), ModerationAction.DISMISS)
        assertEquals(Report.STATUS_DISMISSED, plan.status)
        assertFalse(plan.removeContent || plan.warnOwner || plan.suspendOwner)
        assertTrue(plan.notifyReporter)
    }

    @Test
    fun `remove deletes the content and warns the owner`() {
        val plan = ModerationPlan.of(report(ReportTarget.LISTING), ModerationAction.REMOVE_CONTENT)
        assertEquals(Report.STATUS_RESOLVED, plan.status)
        assertTrue(plan.removeContent && plan.warnOwner)
        assertFalse(plan.suspendOwner)
    }

    @Test
    fun `warn only warns`() {
        val plan = ModerationPlan.of(report(ReportTarget.USER), ModerationAction.WARN)
        assertEquals(Report.STATUS_RESOLVED, plan.status)
        assertTrue(plan.warnOwner)
        assertFalse(plan.removeContent || plan.suspendOwner)
    }

    @Test
    fun `suspend warns and suspends but keeps the content`() {
        val plan = ModerationPlan.of(report(ReportTarget.CHAT), ModerationAction.SUSPEND)
        assertTrue(plan.warnOwner && plan.suspendOwner)
        assertFalse(plan.removeContent)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `removing a user is refused`() {
        ModerationPlan.of(report(ReportTarget.USER), ModerationAction.REMOVE_CONTENT)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a handled report cannot be decided again`() {
        ModerationPlan.of(report(ReportTarget.LISTING, Report.STATUS_DISMISSED), ModerationAction.WARN)
    }
}

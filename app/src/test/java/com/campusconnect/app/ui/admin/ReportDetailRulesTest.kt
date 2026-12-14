package com.campusconnect.app.ui.admin

import com.campusconnect.app.data.model.ModerationAction
import com.campusconnect.app.data.model.Report
import com.campusconnect.app.data.model.ReportTarget
import com.campusconnect.app.data.model.User
import com.campusconnect.app.util.Constants
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which decision buttons the report screen offers. */
class ReportDetailRulesTest {

    private val owner = User(uid = "owner", name = "Arif")
    private fun report(target: ReportTarget, status: String = Report.STATUS_OPEN) =
        Report(id = "r", targetType = target.code, targetId = "t", targetOwnerUid = "owner", status = status)

    @Test
    fun `an open listing report offers everything`() {
        assertEquals(
            ModerationAction.entries,
            ReportDetailViewModel.allowedActions(report(ReportTarget.LISTING), owner, targetExists = true, myUid = "admin")
        )
    }

    @Test
    fun `no remove when the item is already gone`() {
        val actions = ReportDetailViewModel.allowedActions(report(ReportTarget.LISTING), owner, targetExists = false, myUid = "admin")
        assertEquals(listOf(ModerationAction.DISMISS, ModerationAction.WARN, ModerationAction.SUSPEND), actions)
    }

    @Test
    fun `admins and yourself are never suspended from here`() {
        val adminOwner = owner.copy(role = Constants.ROLE_ADMIN)
        assertEquals(
            listOf(ModerationAction.DISMISS, ModerationAction.WARN),
            ReportDetailViewModel.allowedActions(report(ReportTarget.USER), adminOwner, targetExists = true, myUid = "admin")
        )
        assertEquals(
            listOf(ModerationAction.DISMISS, ModerationAction.WARN),
            ReportDetailViewModel.allowedActions(report(ReportTarget.USER), owner, targetExists = true, myUid = "owner")
        )
    }

    @Test
    fun `unknown owner can only be dismissed or have content removed`() {
        assertEquals(
            listOf(ModerationAction.DISMISS, ModerationAction.REMOVE_CONTENT),
            ReportDetailViewModel.allowedActions(report(ReportTarget.LISTING), null, targetExists = true, myUid = "admin")
        )
    }

    @Test
    fun `a handled report has no buttons`() {
        assertEquals(
            emptyList<ModerationAction>(),
            ReportDetailViewModel.allowedActions(report(ReportTarget.LISTING, Report.STATUS_RESOLVED), owner, true, "admin")
        )
    }
}

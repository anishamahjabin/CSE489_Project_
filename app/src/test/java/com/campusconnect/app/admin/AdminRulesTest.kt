package com.campusconnect.app.admin

import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.model.EventDraft
import com.campusconnect.app.data.model.User
import com.campusconnect.app.util.Constants
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminRulesTest {

    private val nadia = User(uid = "u1", name = "Nadia Rahman", studentId = "2021-1-60-001", email = "student1@campus.edu")
    private val arif = User(uid = "u2", name = "Arif Hossain", studentId = "2021-1-60-002", email = "student2@campus.edu")
    private val admin = User(uid = "a1", name = "Campus Admin", email = "admin@campus.edu", role = Constants.ROLE_ADMIN)

    @Test
    fun `an admin may suspend a student`() {
        assertNull(AdminRules.suspendBlock("a1", nadia))
    }

    @Test
    fun `not yourself and not another admin`() {
        assertEquals(AdminRules.SuspendBlock.SELF, AdminRules.suspendBlock("a1", admin))
        assertEquals(AdminRules.SuspendBlock.ADMIN, AdminRules.suspendBlock("a2", admin))
    }

    private val start = Timestamp(1_800_000_000, 0)
    private val event = CampusEvent(id = "e1", title = "Career fair", venue = "Auditorium", startTime = start, capacity = 100)
    private fun draft(startTime: Timestamp = start, venue: String = "Auditorium", title: String = "Career fair") =
        EventDraft(title, "Meet employers", venue, "Career", "Career office", startTime, 100)

    @Test
    fun `moving the time or venue is significant`() {
        assertTrue(AdminRules.isSignificantChange(event, draft(startTime = Timestamp(1_800_003_600, 0))))
        assertTrue(AdminRules.isSignificantChange(event, draft(venue = "Library")))
    }

    @Test
    fun `fixing the title or spaces is not`() {
        assertFalse(AdminRules.isSignificantChange(event, draft(title = "Career Fair 2026")))
        assertFalse(AdminRules.isSignificantChange(event, draft(venue = " Auditorium ")))
    }

    @Test
    fun `search matches name anywhere and id or email from the start`() {
        val users = listOf(nadia, arif, admin)
        assertEquals(listOf(nadia), AdminRules.searchUsers(users, "rahman"))
        assertEquals(listOf(arif), AdminRules.searchUsers(users, "2021-1-60-002"))
        assertEquals(listOf(admin), AdminRules.searchUsers(users, "ADMIN@"))
        assertEquals(emptyList<User>(), AdminRules.searchUsers(users, "60-002"))
        assertEquals(users, AdminRules.searchUsers(users, "  "))
    }

    @Test
    fun `batches stay under the Firestore limit`() {
        val chunks = AdminRules.batches((1..1000).toList())
        assertEquals(listOf(450, 450, 100), chunks.map { it.size })
    }
}

package com.campusconnect.app.data.repository.local

import com.campusconnect.app.data.model.User
import com.campusconnect.app.util.Constants
import com.google.firebase.Timestamp

/**
 * Demo content for the phone-only mode, added by [LocalStore] on first start (and to older
 * installs by its upgrade step). The same accounts are created in the emulator by
 * firebase/seed/seed.mjs. All demo passwords are "campus123" (see README).
 */
internal object LocalDemoData {

    const val STUDENT_1 = "demo-student-1"
    const val STUDENT_2 = "demo-student-2"
    const val ADMIN = "demo-admin"

    fun accounts(): List<User> {
        val now = Timestamp.now()
        return listOf(
            User(
                uid = STUDENT_1, name = "Nadia Rahman", studentId = "22021-1-60-001",
                department = "Computer Science & Engineering", email = "student1@campus.edu",
                role = Constants.ROLE_STUDENT, createdAt = now
            ),
            User(
                uid = STUDENT_2, name = "Arif Hossain", studentId = "22021-1-60-002",
                department = "Business Administration", email = "student2@campus.edu",
                role = Constants.ROLE_STUDENT, createdAt = now
            ),
            User(
                uid = ADMIN, name = "Campus Admin", studentId = "STAFF-0001",
                department = "Computer Science & Engineering", email = "admin@campus.edu",
                role = Constants.ROLE_ADMIN, createdAt = now
            )
        )
    }
}

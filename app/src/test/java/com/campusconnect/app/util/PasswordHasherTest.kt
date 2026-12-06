package com.campusconnect.app.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordHasherTest {

    @Test fun correctPassword_verifies() {
        val stored = PasswordHasher.hash("campus123")
        assertTrue(PasswordHasher.verify("campus123", stored))
    }

    @Test fun wrongPassword_fails() {
        val stored = PasswordHasher.hash("campus123")
        assertFalse(PasswordHasher.verify("campus124", stored))
        assertFalse(PasswordHasher.verify("", stored))
    }

    @Test fun hash_neverContainsThePassword() {
        assertFalse(PasswordHasher.hash("campus123").contains("campus123"))
    }

    @Test fun samePassword_getsDifferentHashes() {
        assertNotEquals(PasswordHasher.hash("campus123"), PasswordHasher.hash("campus123"))
    }

    @Test fun corruptedValue_fails() {
        assertFalse(PasswordHasher.verify("campus123", "not-a-hash"))
        assertFalse(PasswordHasher.verify("campus123", "pbkdf2\$abc\$%%%\$%%%"))
    }
}

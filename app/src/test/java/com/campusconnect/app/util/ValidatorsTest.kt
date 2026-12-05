package com.campusconnect.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ValidatorsTest {

    // ---- Name ----
    @Test fun name_valid() = assertNull(Validators.validateName("Anisha Mahjabin"))
    @Test fun name_empty() = assertEquals(ValidationError.REQUIRED, Validators.validateName("   "))
    @Test fun name_tooShort() = assertEquals(ValidationError.NAME_TOO_SHORT, Validators.validateName("A"))

    // ---- Email ----
    @Test fun email_valid_anyDomain() = assertNull(Validators.validateEmail("student@gmail.com", allowedDomain = ""))
    @Test fun email_trimmed() = assertNull(Validators.validateEmail("  student@uni.edu  ", allowedDomain = ""))
    @Test fun email_empty() = assertEquals(ValidationError.REQUIRED, Validators.validateEmail("", allowedDomain = ""))
    @Test fun email_noAt() = assertEquals(ValidationError.INVALID_EMAIL, Validators.validateEmail("student.uni.edu", allowedDomain = ""))
    @Test fun email_noTld() = assertEquals(ValidationError.INVALID_EMAIL, Validators.validateEmail("student@uni", allowedDomain = ""))
    @Test fun email_spaceInside() = assertEquals(ValidationError.INVALID_EMAIL, Validators.validateEmail("stu dent@uni.edu", allowedDomain = ""))
    @Test fun email_allowedDomain_ok() = assertNull(Validators.validateEmail("a@Uni.Edu", allowedDomain = "uni.edu"))
    @Test fun email_allowedDomain_withAtPrefix_ok() = assertNull(Validators.validateEmail("a@uni.edu", allowedDomain = "@uni.edu"))
    @Test fun email_wrongDomain() = assertEquals(ValidationError.EMAIL_DOMAIN_NOT_ALLOWED, Validators.validateEmail("a@gmail.com", allowedDomain = "uni.edu"))
    @Test fun email_lookalikeDomain_rejected() = assertEquals(ValidationError.EMAIL_DOMAIN_NOT_ALLOWED, Validators.validateEmail("a@fakeuni.edu", allowedDomain = "uni.edu"))

    // ---- Password ----
    @Test fun password_valid() = assertNull(Validators.validatePassword("campus123"))
    @Test fun password_empty() = assertEquals(ValidationError.REQUIRED, Validators.validatePassword(""))
    @Test fun password_tooShort() = assertEquals(ValidationError.PASSWORD_TOO_SHORT, Validators.validatePassword("abc12"))
    @Test fun password_exactlyEight_ok() = assertNull(Validators.validatePassword("abcdef12"))
    @Test fun password_lettersOnly() = assertEquals(ValidationError.PASSWORD_NEEDS_LETTER_AND_NUMBER, Validators.validatePassword("abcdefgh"))
    @Test fun password_digitsOnly() = assertEquals(ValidationError.PASSWORD_NEEDS_LETTER_AND_NUMBER, Validators.validatePassword("12345678"))

    // ---- Confirm password ----
    @Test fun confirm_matches() = assertNull(Validators.validateConfirmPassword("campus123", "campus123"))
    @Test fun confirm_empty() = assertEquals(ValidationError.REQUIRED, Validators.validateConfirmPassword("campus123", ""))
    @Test fun confirm_mismatch() = assertEquals(ValidationError.PASSWORDS_DO_NOT_MATCH, Validators.validateConfirmPassword("campus123", "campus124"))

    // ---- Required ----
    @Test fun required_blank() = assertEquals(ValidationError.REQUIRED, Validators.validateRequired(" "))
    @Test fun required_ok() = assertNull(Validators.validateRequired("CSE"))
}

package com.campusconnect.app.ui.auth

import android.content.Context
import com.campusconnect.app.R
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.ValidationError
import com.campusconnect.app.util.Validators

/** Converts a [ValidationError] into the text shown under a form field (null = no error). */
fun ValidationError?.toMessage(context: Context): String? = when (this) {
    null -> null
    ValidationError.REQUIRED -> context.getString(R.string.error_required)
    ValidationError.NAME_TOO_SHORT -> context.getString(R.string.error_name_short, Validators.MIN_NAME_LENGTH)
    ValidationError.INVALID_EMAIL -> context.getString(R.string.error_invalid_email)
    ValidationError.EMAIL_DOMAIN_NOT_ALLOWED ->
        context.getString(R.string.error_email_domain, Constants.ALLOWED_EMAIL_DOMAIN)
    ValidationError.PASSWORD_TOO_SHORT ->
        context.getString(R.string.error_password_short, Validators.MIN_PASSWORD_LENGTH)
    ValidationError.PASSWORD_NEEDS_LETTER_AND_NUMBER -> context.getString(R.string.error_password_letter_number)
    ValidationError.PASSWORDS_DO_NOT_MATCH -> context.getString(R.string.error_password_mismatch)
}

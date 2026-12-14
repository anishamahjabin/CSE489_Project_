package com.campusconnect.app.ui.common

import android.content.Context
import com.campusconnect.app.R
import com.campusconnect.app.util.FieldError

/** The text shown under a post-form field for [FieldError] (null = no error). */
fun FieldError?.toMessage(context: Context): String? = when (this) {
    null -> null
    FieldError.Required -> context.getString(R.string.error_required)
    is FieldError.TooShort -> context.resources.getQuantityString(R.plurals.error_too_short, min, min)
    is FieldError.TooLong -> context.resources.getQuantityString(R.plurals.error_too_long, max, max)
    FieldError.DateInFuture -> context.getString(R.string.error_date_future)
    FieldError.InvalidPrice -> context.getString(R.string.error_invalid_price)
    FieldError.TimeInPast -> context.getString(R.string.error_event_in_past)
    is FieldError.CapacityRange -> context.getString(R.string.error_capacity_range, max)
    is FieldError.BelowRegistered -> context.resources.getQuantityString(R.plurals.error_capacity_below_registered, registered, registered)
}

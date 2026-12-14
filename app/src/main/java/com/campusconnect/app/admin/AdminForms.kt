package com.campusconnect.app.admin

import com.campusconnect.app.util.FieldError
import com.campusconnect.app.util.PostValidators

/** Checks for the admin notice and event forms. Pure Kotlin, so it is unit tested. */
object AdminForms {

    enum class Field { TITLE, BODY, CATEGORY, DESCRIPTION, VENUE, ORGANIZER, START, CAPACITY }

    const val TITLE_MIN = 3
    const val TITLE_MAX = 120
    const val BODY_MIN = 10
    const val BODY_MAX = 2000
    const val PLACE_MIN = 2
    const val PLACE_MAX = 100
    const val CAPACITY_MAX = 10_000

    fun noticeErrors(title: String, body: String, category: String?): Map<Field, FieldError> = buildMap {
        PostValidators.text(title, TITLE_MIN, TITLE_MAX)?.let { put(Field.TITLE, it) }
        PostValidators.text(body, BODY_MIN, BODY_MAX)?.let { put(Field.BODY, it) }
        if (category.isNullOrBlank()) put(Field.CATEGORY, FieldError.Required)
    }

    /**
     * [capacityText] as typed; [registered] = students already registered (0 for a new event).
     * The start must be in the future when it is new or was moved ([startChanged]);
     * an unchanged past event can still get a typo fixed.
     */
    fun eventErrors(
        title: String,
        description: String,
        venue: String,
        organizer: String,
        category: String?,
        startMillis: Long,
        startChanged: Boolean,
        capacityText: String,
        registered: Int,
        nowMillis: Long
    ): Map<Field, FieldError> = buildMap {
        PostValidators.text(title, TITLE_MIN, TITLE_MAX)?.let { put(Field.TITLE, it) }
        PostValidators.text(description, BODY_MIN, BODY_MAX)?.let { put(Field.DESCRIPTION, it) }
        PostValidators.text(venue, PLACE_MIN, PLACE_MAX)?.let { put(Field.VENUE, it) }
        PostValidators.text(organizer, PLACE_MIN, PLACE_MAX)?.let { put(Field.ORGANIZER, it) }
        if (category.isNullOrBlank()) put(Field.CATEGORY, FieldError.Required)
        if (startChanged && startMillis <= nowMillis) put(Field.START, FieldError.TimeInPast)
        capacityError(capacityText, registered)?.let { put(Field.CAPACITY, it) }
    }

    fun capacityError(text: String, registered: Int): FieldError? {
        val value = text.trim().toIntOrNull()
        return when {
            text.isBlank() -> FieldError.Required
            value == null || value < 1 || value > CAPACITY_MAX -> FieldError.CapacityRange(CAPACITY_MAX)
            value < registered -> FieldError.BelowRegistered(registered)
            else -> null
        }
    }
}

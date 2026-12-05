package com.campusconnect.app.util

import com.google.firebase.Timestamp
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Formats Firestore timestamps for display, in the DEVICE's time zone. */
object DateFormats {

    /** Example output: "Sat, 5 Dec 2026 • 3:30 PM" */
    fun dateTime(timestamp: Timestamp?): String {
        if (timestamp == null) return ""
        val formatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy '•' h:mm a", Locale.getDefault())
        return timestamp.toDate().toInstant()
            .atZone(ZoneId.systemDefault()) // convert UTC time to the phone's local time
            .format(formatter)
    }
}

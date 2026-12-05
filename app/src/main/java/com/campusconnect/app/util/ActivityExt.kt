package com.campusconnect.app.util

import android.app.Activity
import android.content.Intent

/** Opens [target] and clears the back stack, so "Back" cannot return to the old screens. */
fun Activity.startFresh(target: Class<out Activity>) {
    startActivity(
        Intent(this, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    )
    finish()
}

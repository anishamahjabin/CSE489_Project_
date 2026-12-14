package com.campusconnect.app.util

import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.core.content.getSystemService

/** Focuses this field and opens the on-screen keyboard (after the view is attached). */
fun View.showKeyboard() {
    requestFocus()
    post { context.getSystemService<InputMethodManager>()?.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT) }
}

/** Closes the on-screen keyboard if it is open for this window. */
fun View.hideKeyboard() {
    context.getSystemService<InputMethodManager>()?.hideSoftInputFromWindow(windowToken, 0)
}

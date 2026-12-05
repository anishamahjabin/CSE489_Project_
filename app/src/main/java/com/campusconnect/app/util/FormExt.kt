package com.campusconnect.app.util

import androidx.core.widget.doAfterTextChanged
import com.google.android.material.textfield.TextInputLayout

/** Removes the field's error message as soon as the user starts editing it again. */
fun TextInputLayout.clearErrorOnEdit() {
    editText?.doAfterTextChanged { error = null }
}

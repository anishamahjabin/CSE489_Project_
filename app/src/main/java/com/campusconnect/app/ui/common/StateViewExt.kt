package com.campusconnect.app.ui.common

import androidx.annotation.StringRes
import androidx.core.view.isVisible
import com.campusconnect.app.databinding.ViewStateBinding

/*
 * Helpers for the shared view_state.xml layout, so every screen shows
 * loading / empty / error states the same way.
 */

/** Shows only the spinner. */
fun ViewStateBinding.showLoading() {
    root.isVisible = true
    progress.isVisible = true
    textMessage.isVisible = false
    buttonRetry.isVisible = false
}

/** Shows a message, plus a Retry button when [onRetry] is given (error state). */
fun ViewStateBinding.showMessage(@StringRes messageRes: Int, onRetry: (() -> Unit)? = null) {
    root.isVisible = true
    progress.isVisible = false
    textMessage.isVisible = true
    textMessage.setText(messageRes)
    buttonRetry.isVisible = onRetry != null
    buttonRetry.setOnClickListener { onRetry?.invoke() }
}

/** Hides the whole state view (the real content is showing). */
fun ViewStateBinding.hide() {
    root.isVisible = false
}

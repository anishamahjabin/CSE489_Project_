package com.campusconnect.app.ui.common

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import com.campusconnect.app.R
import com.campusconnect.app.databinding.ViewStateBinding
import com.campusconnect.app.util.animationsEnabled

/*
 * Helpers for the shared view_state.xml, so every screen shows loading / empty / error
 * the same way: a shimmer skeleton (lists) or spinner (details), and a friendly message
 * with an icon and an optional action button.
 */

/** Loading. [skeleton] = true shows shimmering placeholder cards (lists); false a spinner. */
fun ViewStateBinding.showLoading(skeleton: Boolean = false) {
    root.isVisible = true
    messageBlock.isVisible = false
    progress.isVisible = !skeleton
    this.skeleton.isVisible = skeleton
    // Respect the system "Remove animations" setting: keep the skeleton but do not shimmer.
    if (skeleton && root.context.animationsEnabled()) this.skeleton.startShimmer() else this.skeleton.stopShimmer()
}

/** Empty state: icon, title, message and an optional action (e.g. "Clear filters"). */
fun ViewStateBinding.showEmpty(
    @DrawableRes icon: Int,
    @StringRes title: Int,
    @StringRes message: Int,
    @StringRes actionText: Int? = null,
    onAction: (() -> Unit)? = null
) = showMessage(icon, title, message, actionText, onAction)

/** Error state with a Retry button. */
fun ViewStateBinding.showError(@StringRes message: Int, onRetry: () -> Unit) =
    showMessage(R.drawable.ic_cloud_off, R.string.error_title, message, R.string.action_retry, onRetry)

/** Hides the whole state view (the real content is showing). */
fun ViewStateBinding.hide() {
    skeleton.stopShimmer()
    root.isVisible = false
}

private fun ViewStateBinding.showMessage(
    @DrawableRes icon: Int,
    @StringRes title: Int,
    @StringRes message: Int,
    @StringRes actionText: Int?,
    onAction: (() -> Unit)?
) {
    root.isVisible = true
    skeleton.stopShimmer()
    skeleton.isVisible = false
    progress.isVisible = false
    messageBlock.isVisible = true
    imageIcon.setImageResource(icon)
    textStateTitle.setText(title)
    ViewCompat.setAccessibilityHeading(textStateTitle, true) // TalkBack: "heading"
    textMessage.setText(message)
    if (actionText != null && onAction != null) {
        buttonAction.isVisible = true
        buttonAction.setText(actionText)
        buttonAction.setOnClickListener { onAction() }
    } else {
        buttonAction.isVisible = false
    }
}

package com.campusconnect.app.ui.common

import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.campusconnect.app.R
import com.google.android.material.snackbar.Snackbar

/**
 * Shows a Snackbar above the bottom navigation bar (when it is visible), so the
 * message never covers the tabs. Optional [actionRes] + [onAction], e.g. "Undo".
 */
fun Fragment.showSnackbar(
    @StringRes messageRes: Int,
    @StringRes actionRes: Int? = null,
    onAction: (() -> Unit)? = null
) {
    val root = view ?: return
    val snackbar = Snackbar.make(root, messageRes, Snackbar.LENGTH_LONG)
    activity?.findViewById<android.view.View>(R.id.bottom_nav)
        ?.takeIf { it.isVisible }
        ?.let { snackbar.anchorView = it }
    if (actionRes != null && onAction != null) snackbar.setAction(actionRes) { onAction() }
    snackbar.show()
}

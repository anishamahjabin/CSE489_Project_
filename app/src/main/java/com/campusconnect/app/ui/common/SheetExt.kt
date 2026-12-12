package com.campusconnect.app.ui.common

import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

/**
 * Opens the sheet at its full height instead of the peek height, so action buttons at the
 * bottom of a tall form are never left below the screen. Dragging down still closes it.
 * Call from onViewCreated.
 */
fun BottomSheetDialogFragment.expandOnOpen() {
    (dialog as? BottomSheetDialog)?.behavior?.apply {
        skipCollapsed = true
        state = BottomSheetBehavior.STATE_EXPANDED
    }
}

package com.campusconnect.app.util

import android.content.Context
import android.provider.Settings

/**
 * True unless the user turned on "Remove animations" (or set animation scale to 0) in
 * system settings. Shimmer and screen transitions are skipped when this is false.
 */
fun Context.animationsEnabled(): Boolean =
    Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f

/** Length of the list-to-detail container transform. */
const val CONTAINER_TRANSFORM_MS = 350L

package com.campusconnect.app.util

/**
 * Wraps a value that should be handled only ONCE (e.g. a Snackbar message),
 * so it is not shown again after a screen rotation.
 */
class OneShot<out T>(private val content: T) {
    private var handled = false

    /** Returns the content the first time, then null. */
    fun getContentIfNotHandled(): T? =
        if (handled) null else content.also { handled = true }
}

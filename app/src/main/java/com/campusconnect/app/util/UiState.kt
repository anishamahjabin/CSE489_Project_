package com.campusconnect.app.util

import androidx.annotation.StringRes

/**
 * The state of a screen, exposed by ViewModels through LiveData.
 * Fragments simply "render" whichever state they receive.
 */
sealed class UiState<out T> {
    /** Work is in progress: show a progress indicator. */
    data object Loading : UiState<Nothing>()

    /** Work finished and produced [data]. */
    data class Success<T>(val data: T) : UiState<T>()

    /**
     * Work finished but there is nothing to show (e.g. an empty list).
     * [filtered] = true means there IS data, but the current search/filter hides all of it,
     * so the screen offers a "Clear filters" action.
     */
    data class Empty(@StringRes val messageRes: Int, val filtered: Boolean = false) : UiState<Nothing>()

    /** Work failed. [messageRes] is a friendly, translatable message. */
    data class Error(@StringRes val messageRes: Int) : UiState<Nothing>()
}

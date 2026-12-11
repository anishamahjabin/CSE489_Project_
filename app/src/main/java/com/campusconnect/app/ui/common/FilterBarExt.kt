package com.campusconnect.app.ui.common

import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import com.campusconnect.app.R
import com.campusconnect.app.databinding.ViewFilterBarBinding
import com.google.android.material.chip.Chip

/**
 * Sets up the shared search box + category chips (view_filter_bar.xml).
 *
 * The current values come from the ViewModel, so after rotation the screen shows
 * the same search and chip as before. Listeners are attached after the initial
 * values are set, so setting them does not trigger a callback.
 *
 * @param categories chip labels; an extra "All" chip (category = null) comes first.
 */
fun ViewFilterBarBinding.setup(
    @StringRes hintRes: Int,
    categories: List<String>,
    query: String,
    selectedCategory: String?,
    onQueryChanged: (String) -> Unit,
    onCategoryChanged: (String?) -> Unit
) {
    inputSearch.setHint(hintRes) // the pill field has no floating label
    if (inputSearch.text.toString() != query) inputSearch.setText(query)

    chipGroup.removeAllViews()
    val inflater = LayoutInflater.from(root.context)
    (listOf<String?>(null) + categories).forEach { category ->
        val chip = inflater.inflate(R.layout.item_filter_chip, chipGroup, false) as Chip
        chip.id = View.generateViewId()
        chip.text = category ?: root.context.getString(R.string.filter_all)
        chip.tag = category
        chip.isChecked = category == selectedCategory
        chipGroup.addView(chip)
    }

    inputSearch.doAfterTextChanged { onQueryChanged(it?.toString().orEmpty()) }
    inputSearch.setOnEditorActionListener { view, actionId, _ ->
        if (actionId == EditorInfo.IME_ACTION_SEARCH) {
            // The list already filters while typing; "Search" just closes the keyboard.
            ContextCompat.getSystemService(view.context, InputMethodManager::class.java)
                ?.hideSoftInputFromWindow(view.windowToken, 0)
            view.clearFocus()
            true
        } else false
    }
    chipGroup.setOnCheckedStateChangeListener { group, checkedIds ->
        val chip = checkedIds.firstOrNull()?.let { group.findViewById<Chip>(it) }
        onCategoryChanged(chip?.tag as String?)
    }
}

/**
 * Resets the search text and selects the "All" chip. The normal listeners fire,
 * so the ViewModel is updated the same way as when the user does it by hand.
 */
fun ViewFilterBarBinding.clear() {
    inputSearch.text = null
    (chipGroup.getChildAt(0) as? Chip)?.isChecked = true
}

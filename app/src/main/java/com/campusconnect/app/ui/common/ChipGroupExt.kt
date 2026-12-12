package com.campusconnect.app.ui.common

import android.view.LayoutInflater
import android.view.View
import com.campusconnect.app.R
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

/**
 * Fills a single-choice [ChipGroup] with filter chips: an optional [allLabel] chip (value null)
 * followed by [values]. [selected] is checked first; [onSelected] is attached afterwards, so
 * restoring the selection after rotation does not trigger it.
 */
fun ChipGroup.setSingleChoices(
    values: List<String>,
    selected: String?,
    allLabel: String?,
    labelFor: (String) -> String = { it },
    onSelected: (String?) -> Unit
) {
    setOnCheckedStateChangeListener(null)
    removeAllViews()
    val inflater = LayoutInflater.from(context)
    val options: List<String?> = if (allLabel != null) listOf(null) + values else values
    options.forEach { value ->
        val chip = inflater.inflate(R.layout.item_filter_chip, this, false) as Chip
        chip.id = View.generateViewId()
        chip.text = value?.let(labelFor) ?: allLabel
        chip.tag = value
        chip.isChecked = value == selected
        addView(chip)
    }
    setOnCheckedStateChangeListener { group, checkedIds ->
        val chip = checkedIds.firstOrNull()?.let { group.findViewById<Chip>(it) }
        onSelected(chip?.tag as String?)
    }
}

/** The value of the checked chip (set by [setSingleChoices]), or null. */
val ChipGroup.selectedValue: String?
    get() = findViewById<Chip>(checkedChipId)?.tag as String?

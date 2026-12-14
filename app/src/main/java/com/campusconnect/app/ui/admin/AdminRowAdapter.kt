package com.campusconnect.app.ui.admin

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.databinding.ItemAdminRowBinding

/**
 * One row of an admin list: a title, up to two lines under it, an optional tag (Pinned,
 * Suspended, Open…) and a chevron when it opens something. [item] is the object behind it.
 */
data class AdminRow(
    val key: String,
    val title: CharSequence,
    val subtitle: CharSequence? = null,
    val meta: CharSequence? = null,
    val tag: CharSequence? = null,
    val clickable: Boolean = true,
    val item: Any? = null
) {
    /** What TalkBack reads for the whole row. */
    val description: String get() = listOfNotNull(title, tag, subtitle, meta).filter { it.isNotBlank() }.joinToString(". ")
}

/** Shared adapter for every admin list (notices, events, reports, users, attendees, activity). */
class AdminRowAdapter(private val onClick: (AdminRow) -> Unit) : ListAdapter<AdminRow, AdminRowAdapter.ViewHolder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemAdminRowBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val row = getItem(position)
        with(holder.binding) {
            textTitle.text = row.title
            textSubtitle.text = row.subtitle
            textSubtitle.isVisible = !row.subtitle.isNullOrBlank()
            textMeta.text = row.meta
            textMeta.isVisible = !row.meta.isNullOrBlank()
            textTag.text = row.tag
            textTag.isVisible = !row.tag.isNullOrBlank()
            imageChevron.isVisible = row.clickable
            root.contentDescription = row.description
            root.isClickable = row.clickable
            root.isFocusable = true
            if (row.clickable) root.setOnClickListener { onClick(row) } else root.setOnClickListener(null)
        }
    }

    class ViewHolder(val binding: ItemAdminRowBinding) : RecyclerView.ViewHolder(binding.root)

    private object Diff : DiffUtil.ItemCallback<AdminRow>() {
        override fun areItemsTheSame(oldItem: AdminRow, newItem: AdminRow) = oldItem.key == newItem.key
        override fun areContentsTheSame(oldItem: AdminRow, newItem: AdminRow) = oldItem == newItem
    }
}

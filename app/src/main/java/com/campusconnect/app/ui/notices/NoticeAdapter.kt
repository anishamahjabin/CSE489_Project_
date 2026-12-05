package com.campusconnect.app.ui.notices

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.databinding.ItemNoticeBinding
import com.campusconnect.app.util.DateFormats

/**
 * Shows notices in a RecyclerView.
 * ListAdapter + DiffUtil only redraw the rows that actually changed.
 */
class NoticeAdapter(
    private val onClick: (Notice) -> Unit
) : ListAdapter<Notice, NoticeAdapter.ViewHolder>(DiffCallback) {

    class ViewHolder(val binding: ItemNoticeBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemNoticeBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val notice = getItem(position)
        with(holder.binding) {
            textTitle.text = notice.title
            chipCategory.text = notice.category
            textDate.text = DateFormats.dateTime(notice.createdAt)
            textPreview.text = notice.body // maxLines="2" in the layout makes it a preview
            iconPinned.isVisible = notice.pinned
            root.setOnClickListener { onClick(notice) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<Notice>() {
        override fun areItemsTheSame(oldItem: Notice, newItem: Notice) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Notice, newItem: Notice) = oldItem == newItem
    }
}

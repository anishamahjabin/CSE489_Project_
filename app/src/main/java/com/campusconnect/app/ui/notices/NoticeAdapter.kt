package com.campusconnect.app.ui.notices

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.databinding.ItemNoticeBinding
import com.campusconnect.app.ui.common.useCarouselLayout
import com.campusconnect.app.util.DateFormats

/**
 * Shows notices in a RecyclerView. ListAdapter + DiffUtil only redraw the rows that changed.
 *
 * @param carousel true for the fixed-width cards of the Home screen's horizontal row.
 * @param onClick receives the notice and its card (the card is the shared element of the
 *        list-to-detail transition).
 */
class NoticeAdapter(
    private val carousel: Boolean = false,
    private val onClick: (Notice, View) -> Unit
) : ListAdapter<Notice, NoticeAdapter.ViewHolder>(DiffCallback) {

    class ViewHolder(val binding: ItemNoticeBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemNoticeBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        if (carousel) binding.root.useCarouselLayout()
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val notice = getItem(position)
        with(holder.binding) {
            textTitle.text = notice.title
            textCategory.text = notice.category
            textDate.text = DateFormats.dateTime(notice.createdAt)
            textPreview.text = notice.body // maxLines="2" in the layout makes it a preview
            textPinned.isVisible = notice.pinned
            card.transitionName = transitionName(notice.id)
            card.setOnClickListener { onClick(notice, card) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<Notice>() {
        override fun areItemsTheSame(oldItem: Notice, newItem: Notice) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Notice, newItem: Notice) = oldItem == newItem
    }

    companion object {
        /** Shared-element name linking a notice card to its detail screen. */
        fun transitionName(noticeId: String) = "notice_$noticeId"
    }
}

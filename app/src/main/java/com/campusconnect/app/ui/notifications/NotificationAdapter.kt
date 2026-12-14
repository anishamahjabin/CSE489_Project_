package com.campusconnect.app.ui.notifications

import android.graphics.Typeface
import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityViewCommand
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.data.model.AppNotification.Types
import com.campusconnect.app.databinding.ItemNotificationBinding
import com.campusconnect.app.databinding.ItemNotificationHeaderBinding
import com.google.android.material.color.MaterialColors
import com.google.firebase.Timestamp

/**
 * Rows of the notification center. Unread rows have a tinted background, a bold title and a
 * dot. Item rows can be swiped away; TalkBack users get the same as a "Dismiss" action.
 */
class NotificationAdapter(
    private val onClick: (NotificationRow) -> Unit,
    private val onDismiss: (String) -> Unit
) : ListAdapter<NotificationRow, RecyclerView.ViewHolder>(Diff) {

    override fun getItemViewType(position: Int) = if (getItem(position) is NotificationRow.Header) TYPE_HEADER else TYPE_ROW

    /** Only notification items can be swiped (not headers or announcements). */
    fun isDismissible(position: Int) = getItem(position) is NotificationRow.Item

    fun itemId(position: Int): String? = (getItem(position) as? NotificationRow.Item)?.item?.id

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            HeaderHolder(ItemNotificationHeaderBinding.inflate(inflater, parent, false))
        } else {
            RowHolder(ItemNotificationBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is NotificationRow.Header -> (holder as HeaderHolder).bind(row)
            is NotificationRow.Announcement -> (holder as RowHolder).bind(
                row, R.drawable.ic_campaign, row.notice.title, row.notice.body, row.notice.createdAt, unread = row.isNew
            )
            is NotificationRow.Item -> (holder as RowHolder).bind(
                row, iconFor(row.item.type), row.item.title, row.item.body, row.item.createdAt, unread = !row.item.read
            )
        }
    }

    class HeaderHolder(private val binding: ItemNotificationHeaderBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(row: NotificationRow.Header) {
            binding.textHeader.setText(row.titleRes)
            ViewCompat.setAccessibilityHeading(binding.textHeader, true)
        }
    }

    inner class RowHolder(private val binding: ItemNotificationBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(row: NotificationRow, @DrawableRes icon: Int, title: String, body: String, time: Timestamp?, unread: Boolean) {
            val context = binding.root.context
            binding.imageIcon.setImageResource(icon)
            binding.textTitle.text = title
            binding.textTitle.setTypeface(null, if (unread) Typeface.BOLD else Typeface.NORMAL)
            binding.textBody.text = body
            binding.textBody.isVisible = body.isNotBlank()
            val timeText = time?.let {
                DateUtils.getRelativeTimeSpanString(it.toDate().time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
            } ?: ""
            binding.textTime.text = timeText
            binding.dotUnread.isVisible = unread
            binding.row.setBackgroundColor(
                MaterialColors.getColor(
                    binding.row,
                    if (unread) com.google.android.material.R.attr.colorSurfaceContainerHigh
                    else com.google.android.material.R.attr.colorSurface
                )
            )
            binding.row.contentDescription = context.getString(
                if (unread) R.string.cd_notification_unread else R.string.cd_notification,
                title, body, timeText
            )
            binding.row.setOnClickListener { onClick(row) }

            ViewCompat.removeAccessibilityAction(binding.row, dismissActionId)
            dismissActionId = View.NO_ID
            if (row is NotificationRow.Item) {
                dismissActionId = ViewCompat.addAccessibilityAction(
                    binding.row, context.getString(R.string.action_dismiss), AccessibilityViewCommand { _, _ ->
                        onDismiss(row.item.id)
                        true
                    }
                )
            }
        }

        private var dismissActionId = View.NO_ID
    }

    private object Diff : DiffUtil.ItemCallback<NotificationRow>() {
        override fun areItemsTheSame(oldItem: NotificationRow, newItem: NotificationRow) = oldItem.key == newItem.key
        override fun areContentsTheSame(oldItem: NotificationRow, newItem: NotificationRow) = oldItem == newItem
    }

    private companion object {
        const val TYPE_HEADER = 0
        const val TYPE_ROW = 1

        @DrawableRes
        fun iconFor(type: String): Int = when (type) {
            Types.MESSAGE -> R.drawable.ic_chat
            Types.CLAIM -> R.drawable.ic_lost_found
            Types.RATING -> R.drawable.ic_star
            Types.EVENT_UPDATE -> R.drawable.ic_event
            Types.WARNING, Types.REPORT_RESOLVED -> R.drawable.ic_shield
            else -> R.drawable.ic_notifications
        }
    }
}

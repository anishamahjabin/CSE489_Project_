package com.campusconnect.app.ui.chat

import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.data.model.ChatMessage
import com.campusconnect.app.data.model.Meetup
import com.campusconnect.app.databinding.ItemMessageMeetupBinding
import com.campusconnect.app.databinding.ItemMessageMineBinding
import com.campusconnect.app.databinding.ItemMessageSystemBinding
import com.campusconnect.app.databinding.ItemMessageTheirsBinding
import com.campusconnect.app.util.ChatRow
import com.campusconnect.app.util.ChatTimeline
import com.campusconnect.app.util.DateFormats
import java.time.LocalDate

/**
 * The conversation: date separators, my bubbles (end), theirs (start), system notes (centre)
 * and meetup cards. A message not yet on the server shows a small clock next to its time.
 */
class MessageAdapter(
    private val onAnswer: (ChatMessage, accept: Boolean) -> Unit,
    private val onAddToCalendar: (ChatMessage) -> Unit
) : ListAdapter<ChatRow, RecyclerView.ViewHolder>(Diff) {

    /** The other person's name, for the meetup hints ("Waiting for Arif to answer."). */
    var otherName: String = ""
        set(value) {
            if (field == value) return
            field = value
            @Suppress("NotifyDataSetChanged") // only meetup cards use it; it changes once per screen
            notifyDataSetChanged()
        }

    private class DateHolder(val binding: ItemMessageSystemBinding) : RecyclerView.ViewHolder(binding.root)
    private class SystemHolder(val binding: ItemMessageSystemBinding) : RecyclerView.ViewHolder(binding.root)
    private class MineHolder(val binding: ItemMessageMineBinding) : RecyclerView.ViewHolder(binding.root)
    private class TheirsHolder(val binding: ItemMessageTheirsBinding) : RecyclerView.ViewHolder(binding.root)
    private class MeetupHolder(val binding: ItemMessageMeetupBinding) : RecyclerView.ViewHolder(binding.root)

    override fun getItemViewType(position: Int): Int = when (val row = getItem(position)) {
        is ChatRow.DateHeader -> TYPE_DATE
        is ChatRow.Message -> when {
            row.message.type == ChatMessage.TYPE_SYSTEM -> TYPE_SYSTEM
            row.message.type == ChatMessage.TYPE_MEETUP && row.message.meetup != null -> TYPE_MEETUP
            row.mine -> TYPE_MINE
            else -> TYPE_THEIRS
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_DATE -> DateHolder(ItemMessageSystemBinding.inflate(inflater, parent, false))
            TYPE_SYSTEM -> SystemHolder(ItemMessageSystemBinding.inflate(inflater, parent, false))
            TYPE_MINE -> MineHolder(ItemMessageMineBinding.inflate(inflater, parent, false))
            TYPE_THEIRS -> TheirsHolder(ItemMessageTheirsBinding.inflate(inflater, parent, false))
            else -> MeetupHolder(ItemMessageMeetupBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val row = getItem(position)
        val context = holder.itemView.context
        when (holder) {
            is DateHolder -> {
                val date = (row as ChatRow.DateHeader).date
                holder.binding.textBody.text = ChatUi.dayText(context, ChatTimeline.dayLabel(date, LocalDate.now()))
            }
            is SystemHolder -> holder.binding.textBody.text = (row as ChatRow.Message).message.text
            is MineHolder -> {
                val message = (row as ChatRow.Message).message
                holder.binding.textBody.text = message.text
                bindTime(holder.binding.textTime, message)
            }
            is TheirsHolder -> {
                val message = (row as ChatRow.Message).message
                holder.binding.textBody.text = message.text
                bindTime(holder.binding.textTime, message)
            }
            is MeetupHolder -> bindMeetup(holder.binding, row as ChatRow.Message)
        }
    }

    private fun bindTime(view: TextView, message: ChatMessage) {
        view.text = DateFormats.time(message.createdAt)
        view.setCompoundDrawablesRelativeWithIntrinsicBounds(
            if (message.pending) R.drawable.ic_pending_small else 0, 0, 0, 0
        )
        view.contentDescription = if (message.pending) {
            view.context.getString(R.string.cd_message_pending)
        } else {
            null
        }
    }

    private fun bindMeetup(binding: ItemMessageMeetupBinding, row: ChatRow.Message) {
        val context = binding.root.context
        val message = row.message
        val meetup = message.meetup ?: return
        (binding.card.layoutParams as FrameLayout.LayoutParams).gravity = if (row.mine) Gravity.END else Gravity.START
        binding.textStatus.text = ChatUi.meetupStatus(context, meetup.status)
        binding.textPlace.text = meetup.location
        binding.textWhen.text = DateFormats.dateTime(meetup.startTime)
        val pending = meetup.status == Meetup.STATUS_PENDING
        binding.textHint.text = when {
            meetup.status == Meetup.STATUS_ACCEPTED -> context.getString(R.string.meetup_hint_accepted)
            meetup.status == Meetup.STATUS_DECLINED -> context.getString(R.string.meetup_hint_declined)
            row.mine -> context.getString(R.string.meetup_hint_waiting, otherName)
            else -> context.getString(R.string.meetup_hint_answer, otherName)
        }
        // Only the receiver answers, once, and only after the proposal reached the server.
        binding.answerButtons.isVisible = pending && !row.mine && !message.pending
        binding.buttonAccept.setOnClickListener { onAnswer(message, true) }
        binding.buttonDecline.setOnClickListener { onAnswer(message, false) }
        binding.buttonCalendar.isVisible = meetup.status == Meetup.STATUS_ACCEPTED
        binding.buttonCalendar.setOnClickListener { onAddToCalendar(message) }
    }

    private object Diff : DiffUtil.ItemCallback<ChatRow>() {
        override fun areItemsTheSame(oldItem: ChatRow, newItem: ChatRow) = oldItem.key == newItem.key
        override fun areContentsTheSame(oldItem: ChatRow, newItem: ChatRow) = oldItem == newItem
    }

    private companion object {
        const val TYPE_DATE = 0
        const val TYPE_SYSTEM = 1
        const val TYPE_MINE = 2
        const val TYPE_THEIRS = 3
        const val TYPE_MEETUP = 4
    }
}

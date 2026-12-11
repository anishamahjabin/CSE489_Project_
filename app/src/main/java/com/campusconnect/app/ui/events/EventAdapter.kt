package com.campusconnect.app.ui.events

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.databinding.ItemEventBinding
import com.campusconnect.app.ui.common.useCarouselLayout
import com.campusconnect.app.util.DateFormats

/**
 * Shows events in a RecyclerView (ListAdapter + DiffUtil redraw only changed rows).
 *
 * @param carousel true for the fixed-width cards of the Home screen's horizontal row.
 * @param onClick receives the event and its card (shared element of the transition).
 */
class EventAdapter(
    private val carousel: Boolean = false,
    private val onClick: (CampusEvent, View) -> Unit
) : ListAdapter<CampusEvent, EventAdapter.ViewHolder>(DiffCallback) {

    class ViewHolder(val binding: ItemEventBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemEventBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        if (carousel) binding.root.useCarouselLayout()
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val event = getItem(position)
        with(holder.binding) {
            val context = root.context
            textTitle.text = event.title
            textCategory.text = event.category
            textMonth.text = DateFormats.monthShort(event.startTime)
            textDay.text = DateFormats.dayOfMonth(event.startTime)
            dateBadge.contentDescription = DateFormats.dateTime(event.startTime)
            textDateTime.text = DateFormats.weekdayTime(event.startTime)
            textVenue.text = event.venue
            textOrganizer.text = event.organizer
            styleSeatsTag(textSeats, event)
            card.transitionName = transitionName(event.id)
            card.setOnClickListener { onClick(event, card) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<CampusEvent>() {
        override fun areItemsTheSame(oldItem: CampusEvent, newItem: CampusEvent) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: CampusEvent, newItem: CampusEvent) = oldItem == newItem
    }

    companion object {
        /** Shared-element name linking an event card to its detail screen. */
        fun transitionName(eventId: String) = "event_$eventId"
    }
}

/** "12 seats left" / "1 seat left" / "Event full". Shared by the list and the detail screen. */
fun seatsText(context: Context, event: CampusEvent): String =
    if (event.isFull) {
        context.getString(R.string.event_full)
    } else {
        context.resources.getQuantityString(R.plurals.seats_left, event.seatsLeft, event.seatsLeft)
    }

/** Seats tag: indigo while seats are left, red when full (the text also says "Event full"). */
fun styleSeatsTag(tag: android.widget.TextView, event: CampusEvent) {
    val context = tag.context
    tag.text = seatsText(context, event)
    tag.setBackgroundResource(if (event.isFull) R.drawable.bg_tag_error else R.drawable.bg_tag_primary)
    tag.setTextColor(
        com.google.android.material.color.MaterialColors.getColor(
            tag,
            if (event.isFull) com.google.android.material.R.attr.colorOnErrorContainer
            else com.google.android.material.R.attr.colorOnPrimaryContainer
        )
    )
}

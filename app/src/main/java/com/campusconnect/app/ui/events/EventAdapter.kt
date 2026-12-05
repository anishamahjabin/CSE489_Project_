package com.campusconnect.app.ui.events

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.databinding.ItemEventBinding
import com.campusconnect.app.util.DateFormats

/** Shows events in a RecyclerView (ListAdapter + DiffUtil redraw only changed rows). */
class EventAdapter(
    private val onClick: (CampusEvent) -> Unit
) : ListAdapter<CampusEvent, EventAdapter.ViewHolder>(DiffCallback) {

    class ViewHolder(val binding: ItemEventBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemEventBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val event = getItem(position)
        with(holder.binding) {
            val context = root.context
            textTitle.text = event.title
            chipCategory.text = event.category
            textDateTime.text = DateFormats.dateTime(event.startTime)
            textVenue.text = event.venue
            textOrganizer.text = event.organizer
            textSeats.text = seatsText(context, event)
            root.setOnClickListener { onClick(event) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<CampusEvent>() {
        override fun areItemsTheSame(oldItem: CampusEvent, newItem: CampusEvent) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: CampusEvent, newItem: CampusEvent) = oldItem == newItem
    }
}

/** "12 seats left" / "1 seat left" / "Event full". Shared by the list and the detail screen. */
fun seatsText(context: android.content.Context, event: CampusEvent): String =
    if (event.isFull) {
        context.getString(R.string.event_full)
    } else {
        context.resources.getQuantityString(R.plurals.seats_left, event.seatsLeft, event.seatsLeft)
    }

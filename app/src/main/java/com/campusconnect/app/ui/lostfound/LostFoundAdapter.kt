package com.campusconnect.app.ui.lostfound

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.databinding.ItemLostFoundBinding
import com.campusconnect.app.ui.common.ImageLoader
import com.campusconnect.app.ui.common.useCarouselLayout
import com.campusconnect.app.util.DateFormats

/**
 * Lost & Found cards: photo first, then status, category, title, place and date.
 * @param carousel true for the fixed-width cards of the Home screen's horizontal row.
 */
class LostFoundAdapter(
    private val carousel: Boolean = false,
    private val onClick: (LostFoundPost, View) -> Unit
) : ListAdapter<LostFoundPost, LostFoundAdapter.ViewHolder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemLostFoundBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        if (carousel) binding.root.useCarouselLayout()
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    inner class ViewHolder(private val binding: ItemLostFoundBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(post: LostFoundPost) {
            val context = binding.root.context
            ImageLoader.loadBase64(binding.imageThumb, "lf/${post.id}", post.thumbBase64, R.drawable.placeholder_photo)
            LostFoundUi.styleStatus(binding.textStatus, post.status)
            binding.textCategory.text = post.category
            binding.textTitle.text = post.title
            binding.textLocation.text = post.locationName
            val date = DateFormats.shortDate(post.eventDate)
            binding.textDate.text = LostFoundUi.dateLine(context, post, date)

            binding.card.transitionName = transitionName(post.id)
            binding.card.contentDescription = context.getString(
                R.string.cd_lost_found_card,
                LostFoundUi.typeLabel(context, post.type), post.title, post.category,
                post.locationName, binding.textDate.text, LostFoundUi.statusLabel(context, post.status)
            )
            binding.card.setOnClickListener { onClick(post, binding.card) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<LostFoundPost>() {
        override fun areItemsTheSame(a: LostFoundPost, b: LostFoundPost) = a.id == b.id
        override fun areContentsTheSame(a: LostFoundPost, b: LostFoundPost) = a == b
    }

    companion object {
        fun transitionName(id: String) = "lostFound_$id"
    }
}

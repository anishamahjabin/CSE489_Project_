package com.campusconnect.app.ui.lostfound

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.databinding.ItemMatchBinding
import com.campusconnect.app.ui.common.ImageLoader
import com.campusconnect.app.util.DateFormats
import com.campusconnect.app.util.MatchScorer

/** "Possible matches": up to three posts of the other type, each with a match label. */
class MatchAdapter(
    private val onClick: (LostFoundPost) -> Unit
) : ListAdapter<MatchScorer.Match<LostFoundPost>, MatchAdapter.ViewHolder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemMatchBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    inner class ViewHolder(private val binding: ItemMatchBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(match: MatchScorer.Match<LostFoundPost>) {
            val context = binding.root.context
            val post = match.item
            ImageLoader.loadBase64(binding.imageThumb, "lf/${post.id}", post.thumbBase64, R.drawable.placeholder_photo)
            binding.textLabel.text = LostFoundUi.matchLabel(context, match.level)
            binding.textTitle.text = post.title
            val date = LostFoundUi.dateLine(context, post, DateFormats.shortDate(post.eventDate))
            binding.textMeta.text = context.getString(R.string.lf_match_meta, post.locationName, date)
            binding.card.contentDescription = context.getString(
                R.string.cd_match_card, binding.textLabel.text, post.title, binding.textMeta.text
            )
            binding.card.setOnClickListener { onClick(post) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<MatchScorer.Match<LostFoundPost>>() {
        override fun areItemsTheSame(a: MatchScorer.Match<LostFoundPost>, b: MatchScorer.Match<LostFoundPost>) =
            a.item.id == b.item.id
        override fun areContentsTheSame(a: MatchScorer.Match<LostFoundPost>, b: MatchScorer.Match<LostFoundPost>) = a == b
    }
}

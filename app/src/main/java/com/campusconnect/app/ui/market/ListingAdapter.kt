package com.campusconnect.app.ui.market

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.databinding.ItemListingBinding
import com.campusconnect.app.ui.common.ImageLoader
import com.campusconnect.app.util.PriceFormat

/**
 * Marketplace cards: square photo with a heart, bold price, title and condition.
 *
 * @param carousel true for the fixed-width cards of a horizontal row (Home, public profile).
 * @param onFavorite null hides the heart (e.g. on the seller's own cards).
 */
class ListingAdapter(
    private val carousel: Boolean = false,
    private val onFavorite: ((Listing) -> Unit)? = null,
    private val onClick: (Listing, View) -> Unit
) : ListAdapter<Listing, ListingAdapter.ViewHolder>(Diff) {

    /** Ids of the signed-in user's saved listings (filled hearts). */
    var favoriteIds: Set<String> = emptySet()
        set(value) {
            if (field == value) return
            field = value
            notifyItemRangeChanged(0, itemCount, PAYLOAD_FAVORITE)
        }

    /** The signed-in user (no heart on their own listings). */
    var myUid: String? = null

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemListingBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        if (carousel) {
            binding.root.layoutParams = (binding.root.layoutParams as ViewGroup.MarginLayoutParams).apply {
                width = parent.resources.getDimensionPixelSize(R.dimen.carousel_listing_width)
                marginStart = 0
                marginEnd = parent.resources.getDimensionPixelSize(R.dimen.carousel_gap)
            }
        }
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    override fun onBindViewHolder(holder: ViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.isNotEmpty() && payloads.all { it == PAYLOAD_FAVORITE }) holder.bindFavorite(getItem(position))
        else holder.bind(getItem(position))
    }

    inner class ViewHolder(private val binding: ItemListingBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(listing: Listing) {
            val context = binding.root.context
            ImageLoader.loadBase64(binding.imageThumb, "listing/${listing.id}", listing.thumbBase64, R.drawable.placeholder_photo)
            binding.textPrice.text = PriceFormat.format(listing.priceBdt)
            binding.textTitle.text = listing.title
            binding.textCondition.text = MarketUi.conditionLabel(context, listing.condition)
            binding.textStatus.isVisible = listing.status != Listing.STATUS_AVAILABLE
            if (listing.status != Listing.STATUS_AVAILABLE) MarketUi.styleStatus(binding.textStatus, listing.status)

            binding.card.transitionName = transitionName(listing.id)
            val parts = mutableListOf(listing.title, binding.textPrice.text, binding.textCondition.text)
            if (listing.status != Listing.STATUS_AVAILABLE) parts += binding.textStatus.text
            binding.card.contentDescription = parts.joinToString(", ")
            binding.card.setOnClickListener { onClick(listing, binding.card) }
            bindFavorite(listing)
        }

        fun bindFavorite(listing: Listing) {
            val context = binding.root.context
            val showHeart = onFavorite != null && listing.sellerUid != myUid
            binding.buttonFavorite.isVisible = showHeart
            if (!showHeart) return
            val saved = listing.id in favoriteIds
            binding.buttonFavorite.setImageResource(if (saved) R.drawable.ic_favorite else R.drawable.ic_favorite_border)
            binding.buttonFavorite.contentDescription = context.getString(
                if (saved) R.string.cd_unsave_listing else R.string.cd_save_listing, listing.title
            )
            binding.buttonFavorite.setOnClickListener { onFavorite?.invoke(listing) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<Listing>() {
        override fun areItemsTheSame(a: Listing, b: Listing) = a.id == b.id
        override fun areContentsTheSame(a: Listing, b: Listing) = a == b
    }

    companion object {
        private const val PAYLOAD_FAVORITE = "favorite"
        fun transitionName(id: String) = "listing_$id"
    }
}

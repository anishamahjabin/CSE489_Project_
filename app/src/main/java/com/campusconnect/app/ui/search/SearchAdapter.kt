package com.campusconnect.app.ui.search

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.annotation.DrawableRes
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.SearchResult
import com.campusconnect.app.data.model.SearchScope
import com.campusconnect.app.databinding.ItemSearchHeaderBinding
import com.campusconnect.app.databinding.ItemSearchResultBinding
import com.campusconnect.app.ui.common.ImageLoader
import com.campusconnect.app.ui.lostfound.LostFoundUi
import com.campusconnect.app.ui.market.MarketUi
import com.campusconnect.app.ui.search.SearchViewModel.Row
import com.campusconnect.app.util.DateFormats
import com.campusconnect.app.util.PriceFormat
import com.google.android.material.color.MaterialColors

/** Search results: section headers ("Events · 4", "See all") and result rows. */
class SearchAdapter(
    private val onSeeAll: (SearchScope) -> Unit,
    private val onOpen: (SearchResult) -> Unit
) : ListAdapter<Row, RecyclerView.ViewHolder>(DIFF) {

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is Row.Header -> TYPE_HEADER
        is Row.Item -> TYPE_RESULT
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            HeaderHolder(ItemSearchHeaderBinding.inflate(inflater, parent, false))
        } else {
            ResultHolder(ItemSearchResultBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is Row.Header -> (holder as HeaderHolder).bind(row)
            is Row.Item -> (holder as ResultHolder).bind(row.result)
        }
    }

    private inner class HeaderHolder(private val binding: ItemSearchHeaderBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(header: Row.Header) {
            val context = binding.root.context
            binding.textTitle.text = context.getString(R.string.search_section, sectionName(context, header.scope), header.count)
            binding.buttonAction.isVisible = header.showSeeAll
            binding.buttonAction.setText(R.string.action_see_all)
            binding.buttonAction.contentDescription =
                context.resources.getQuantityString(R.plurals.cd_search_see_all, header.count, header.count, sectionName(context, header.scope))
            binding.buttonAction.setOnClickListener { onSeeAll(header.scope) }
        }
    }

    private inner class ResultHolder(private val binding: ItemSearchResultBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(result: SearchResult) {
            val context = binding.root.context
            val (title, details) = when (result) {
                is SearchResult.NoticeResult -> {
                    showIcon(binding.imageThumb, R.drawable.ic_campaign)
                    val notice = result.notice
                    notice.title to context.getString(R.string.search_details, notice.category, DateFormats.shortDate(notice.createdAt))
                }
                is SearchResult.EventResult -> {
                    showIcon(binding.imageThumb, R.drawable.ic_event)
                    val event = result.event
                    event.title to context.getString(R.string.search_details, DateFormats.weekdayTime(event.startTime), event.venue)
                }
                is SearchResult.LostFoundResult -> {
                    val post = result.post
                    showPhoto(binding.imageThumb)
                    ImageLoader.loadBase64(binding.imageThumb, "lf/${post.id}", post.thumbBase64, R.drawable.placeholder_photo)
                    post.title to context.getString(
                        R.string.search_details_three, LostFoundUi.typeLabel(context, post.type), post.locationName,
                        LostFoundUi.statusLabel(context, post.status)
                    )
                }
                is SearchResult.ListingResult -> {
                    val listing = result.listing
                    showPhoto(binding.imageThumb)
                    ImageLoader.loadBase64(binding.imageThumb, "listing/${listing.id}", listing.thumbBase64, R.drawable.placeholder_photo)
                    val price = PriceFormat.format(listing.priceBdt)
                    val condition = MarketUi.conditionLabel(context, listing.condition)
                    listing.title to if (listing.status == Listing.STATUS_AVAILABLE) {
                        context.getString(R.string.search_details, price, condition)
                    } else {
                        context.getString(R.string.search_details_three, price, condition, MarketUi.statusLabel(context, listing.status))
                    }
                }
            }
            binding.textTitle.text = highlighted(context, title, result.titleMatches)
            binding.textDetails.text = details
            binding.row.contentDescription =
                context.getString(R.string.cd_search_result, kindName(context, result), title, details)
            binding.row.setOnClickListener { onOpen(result) }
        }

        /** Notices and events have no picture: a tonal circle with their icon. */
        private fun showIcon(view: ImageView, @DrawableRes icon: Int) {
            view.setImageResource(icon)
            view.scaleType = ImageView.ScaleType.CENTER
            view.setBackgroundResource(R.drawable.bg_circle_tonal)
            view.imageTintList = ColorStateList.valueOf(
                MaterialColors.getColor(view, com.google.android.material.R.attr.colorOnPrimaryContainer)
            )
        }

        private fun showPhoto(view: ImageView) {
            view.scaleType = ImageView.ScaleType.CENTER_CROP
            view.background = null
            view.imageTintList = null
        }
    }

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_RESULT = 1

        /** "Notices", "Events", "Lost & Found", "Market". */
        fun sectionName(context: Context, scope: SearchScope): String = context.getString(
            when (scope) {
                SearchScope.ALL -> R.string.search_scope_all
                SearchScope.NOTICES -> R.string.search_scope_notices
                SearchScope.EVENTS -> R.string.search_scope_events
                SearchScope.LOST_FOUND -> R.string.search_scope_lost_found
                SearchScope.MARKET -> R.string.search_scope_market
            }
        )

        /** TalkBack: what kind of result this is ("Event", "Listing"…). */
        private fun kindName(context: Context, result: SearchResult): String = context.getString(
            when (result) {
                is SearchResult.NoticeResult -> R.string.search_kind_notice
                is SearchResult.EventResult -> R.string.search_kind_event
                is SearchResult.LostFoundResult -> R.string.search_kind_lost_found
                is SearchResult.ListingResult -> R.string.search_kind_listing
            }
        )

        /** [text] with the matched [ranges] in bold and the primary colour. */
        private fun highlighted(context: Context, text: String, ranges: List<IntRange>): CharSequence {
            if (ranges.isEmpty()) return text
            val color = MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, 0)
            return SpannableString(text).apply {
                ranges.filter { it.last < text.length }.forEach { range ->
                    setSpan(StyleSpan(Typeface.BOLD), range.first, range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    setSpan(ForegroundColorSpan(color), range.first, range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }

        private val DIFF = object : DiffUtil.ItemCallback<Row>() {
            override fun areItemsTheSame(oldItem: Row, newItem: Row): Boolean = when {
                oldItem is Row.Header && newItem is Row.Header -> oldItem.scope == newItem.scope
                oldItem is Row.Item && newItem is Row.Item ->
                    oldItem.result::class == newItem.result::class && oldItem.result.id == newItem.result.id
                else -> false
            }

            override fun areContentsTheSame(oldItem: Row, newItem: Row): Boolean = oldItem == newItem
        }
    }
}

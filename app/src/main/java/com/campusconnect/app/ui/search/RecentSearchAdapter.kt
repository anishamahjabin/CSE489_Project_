package com.campusconnect.app.ui.search

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.databinding.ItemRecentSearchBinding
import com.campusconnect.app.databinding.ItemSearchHeaderBinding

/** "Recent searches" with a Clear button, then one row per query (tap to search it again). */
class RecentSearchAdapter(
    private val onUse: (String) -> Unit,
    private val onClear: () -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var queries: List<String> = emptyList()

    /** At most eight short rows, so the whole list is simply redrawn. */
    @Suppress("NotifyDataSetChanged")
    fun submit(list: List<String>) {
        if (list == queries) return
        queries = list
        notifyDataSetChanged()
    }

    /** The header is position 0; queries follow. Nothing at all when there are no queries. */
    override fun getItemCount(): Int = if (queries.isEmpty()) 0 else queries.size + 1

    override fun getItemViewType(position: Int): Int = if (position == 0) TYPE_HEADER else TYPE_QUERY

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            HeaderHolder(ItemSearchHeaderBinding.inflate(inflater, parent, false))
        } else {
            QueryHolder(ItemRecentSearchBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is HeaderHolder -> holder.bind()
            is QueryHolder -> holder.bind(queries[position - 1])
        }
    }

    private inner class HeaderHolder(private val binding: ItemSearchHeaderBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind() {
            val context = binding.root.context
            binding.textTitle.setText(R.string.search_recent)
            binding.buttonAction.setText(R.string.action_clear)
            binding.buttonAction.contentDescription = context.getString(R.string.cd_clear_recent_searches)
            binding.buttonAction.setOnClickListener { onClear() }
        }
    }

    private inner class QueryHolder(private val binding: ItemRecentSearchBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(query: String) {
            binding.textQuery.text = query
            binding.textQuery.contentDescription = binding.root.context.getString(R.string.cd_recent_search, query)
            binding.textQuery.setOnClickListener { onUse(query) }
        }
    }

    private companion object {
        const val TYPE_HEADER = 0
        const val TYPE_QUERY = 1
    }
}

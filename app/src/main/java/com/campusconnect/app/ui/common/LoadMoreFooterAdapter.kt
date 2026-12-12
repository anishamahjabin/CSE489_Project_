package com.campusconnect.app.ui.common

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.databinding.ItemLoadMoreFooterBinding

/**
 * One row under a paged list (put after the list adapter in a ConcatAdapter):
 * a spinner while the next page loads, or a message with Retry if it failed.
 */
class LoadMoreFooterAdapter(private val onRetry: () -> Unit) : RecyclerView.Adapter<LoadMoreFooterAdapter.ViewHolder>() {

    var state: FooterState = FooterState.HIDDEN
        set(value) {
            if (field == value) return
            val wasShown = field != FooterState.HIDDEN
            field = value
            val shown = value != FooterState.HIDDEN
            when {
                wasShown && shown -> notifyItemChanged(0)
                shown -> notifyItemInserted(0)
                wasShown -> notifyItemRemoved(0)
            }
        }

    override fun getItemCount() = if (state == FooterState.HIDDEN) 0 else 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemLoadMoreFooterBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.binding.progress.isVisible = state == FooterState.LOADING
        holder.binding.errorRow.isVisible = state == FooterState.ERROR
        holder.binding.buttonRetry.setOnClickListener { onRetry() }
    }

    class ViewHolder(val binding: ItemLoadMoreFooterBinding) : RecyclerView.ViewHolder(binding.root)
}

package com.campusconnect.app.ui.market

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.data.model.ListingSort
import com.campusconnect.app.data.model.SearchScope
import com.campusconnect.app.databinding.FragmentMarketBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.LoadMoreFooterAdapter
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.setSingleChoices
import com.campusconnect.app.ui.common.setupStyled
import com.campusconnect.app.ui.common.showEmpty
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.ui.search.addSearchAction
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.UiState
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** The Market tab: a 2-column grid of listings with filters, sort and a "Sell" button. */
class MarketFragment : Fragment() {

    private var _binding: FragmentMarketBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MarketViewModel by viewModels { MarketViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMarketBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        addSearchAction(SearchScope.MARKET)
        val adapter = ListingAdapter(onFavorite = { viewModel.toggleFavorite(it) }) { listing, card ->
            Router.openListing(this, listing.id, card)
        }
        adapter.myUid = viewModel.myUid
        val footer = LoadMoreFooterAdapter { viewModel.loadMore() }
        val layoutManager = GridLayoutManager(requireContext(), spanCount())
        // The "loading more" footer spans the whole row.
        layoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int) = if (position < adapter.itemCount) 1 else layoutManager.spanCount
        }
        binding.recycler.layoutManager = layoutManager
        binding.recycler.adapter = ConcatAdapter(adapter, footer)
        binding.recycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (layoutManager.findLastVisibleItemPosition() >= adapter.itemCount - LOAD_MORE_THRESHOLD) viewModel.loadMore()
                if (dy > 0) binding.fabSell.shrink() else if (dy < 0) binding.fabSell.extend()
            }
        })
        binding.swipeRefresh.setupStyled(binding.recycler) { viewModel.refresh() }
        binding.fabSell.setOnClickListener { Router.openListingEditor(this, listingId = null) }

        MarketFilterSheet.listen(this) { filter ->
            viewModel.applyFilter(filter)
            showFilterBar()
        }
        binding.chipFilters.setOnClickListener { MarketFilterSheet.show(this, viewModel.filter) }
        binding.chipSort.setOnClickListener { chooseSort() }
        showFilterBar()

        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.recycler.isVisible = state is UiState.Success
            when (state) {
                is UiState.Loading -> binding.stateView.showLoading(skeleton = true)
                is UiState.Success -> {
                    binding.stateView.hide()
                    adapter.submitList(state.data)
                }
                is UiState.Empty -> if (state.filtered) {
                    binding.stateView.showEmpty(R.drawable.ic_search, R.string.empty_search_title, state.messageRes,
                        R.string.action_clear_filters) { viewModel.clearFilters(); showFilterBar() }
                } else {
                    binding.stateView.showEmpty(R.drawable.ic_market, R.string.empty_market_title, state.messageRes,
                        R.string.action_sell) { binding.fabSell.performClick() }
                }
                is UiState.Error -> binding.stateView.showError(state.messageRes) { viewModel.retry() }
                null -> Unit
            }
        }
        viewModel.favorites.ids.observe(viewLifecycleOwner) { adapter.favoriteIds = it }
        viewModel.footer.observe(viewLifecycleOwner) { footer.state = it }
        viewModel.refreshing.observe(viewLifecycleOwner) { binding.swipeRefresh.isRefreshing = it }
        viewModel.message.observe(viewLifecycleOwner) { event ->
            event.getContentIfNotHandled()?.let { showSnackbar(it) }
        }
    }

    /** Two columns on phones, three when the screen is wide (landscape, tablets). */
    private fun spanCount(): Int = if (resources.configuration.screenWidthDp >= WIDE_SCREEN_DP) 3 else 2

    /** Shows the current filter on the Filters / Sort chips and rebuilds the category row. */
    private fun showFilterBar() {
        updateFilterChips()
        binding.chipsCategory.setSingleChoices(Constants.LISTING_CATEGORIES, viewModel.filter.category, getString(R.string.filter_all)) {
            viewModel.setCategory(it)
            updateFilterChips()
        }
    }

    /** "Filters (2)" and "Newest". */
    private fun updateFilterChips() {
        val filter = viewModel.filter
        val count = filter.activeCount
        binding.chipFilters.text = if (count > 0) getString(R.string.market_filters_count, count) else getString(R.string.market_filters)
        binding.chipFilters.contentDescription = resources.getQuantityString(R.plurals.cd_market_filters, count, count)
        binding.chipSort.text = MarketUi.sortLabel(requireContext(), filter.sort)
        binding.chipSort.contentDescription = getString(R.string.cd_sort, binding.chipSort.text)
    }

    private fun chooseSort() {
        val options = ListingSort.entries
        val labels = options.map { MarketUi.sortLabel(requireContext(), it) }.toTypedArray()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.market_sort_title)
            .setSingleChoiceItems(labels, options.indexOf(viewModel.filter.sort)) { dialog, which ->
                viewModel.setSort(options[which])
                updateFilterChips()
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onScreenResumed()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recycler.adapter = null
        _binding = null
    }

    private companion object {
        const val LOAD_MORE_THRESHOLD = 6
        const val WIDE_SCREEN_DP = 600
    }
}

package com.campusconnect.app.ui.search

import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.data.model.ListingSort
import com.campusconnect.app.data.model.SearchResult
import com.campusconnect.app.data.model.SearchScope
import com.campusconnect.app.databinding.FragmentSearchBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.setSingleChoices
import com.campusconnect.app.ui.common.showEmpty
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.lostfound.LostFoundFilterSheet
import com.campusconnect.app.ui.market.MarketFilterSheet
import com.campusconnect.app.ui.market.MarketUi
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.hideKeyboard
import com.campusconnect.app.util.showKeyboard
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Global search (Home search bar, or the search action on the Market and Lost & Found tabs).
 * While the box is empty it shows recent searches; otherwise ranked results, in sections for
 * "All" or as one list for a single scope.
 */
class SearchFragment : Fragment() {

    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!
    private val viewModel: SearchViewModel by viewModels { SearchViewModel.Factory }

    private lateinit var resultAdapter: SearchAdapter
    private lateinit var recentAdapter: RecentSearchAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        resultAdapter = SearchAdapter(onSeeAll = { setScope(it) }, onOpen = { open(it) })
        recentAdapter = RecentSearchAdapter(onUse = { useRecent(it) }, onClear = { viewModel.clearRecent() })
        binding.recycler.layoutManager = LinearLayoutManager(requireContext())
        binding.recycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0 || recyclerView.adapter !== resultAdapter) return
                val manager = recyclerView.layoutManager as LinearLayoutManager
                if (manager.findLastVisibleItemPosition() >= resultAdapter.itemCount - LOAD_MORE_THRESHOLD) viewModel.loadMore()
            }

            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                // Scrolling the results means reading them: put the keyboard away.
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) binding.editQuery.hideKeyboard()
            }
        })

        setUpQuery(savedInstanceState == null)
        setUpScopes()
        binding.chipFilters.setOnClickListener { openFilters() }
        binding.chipSort.setOnClickListener { chooseSort() }
        MarketFilterSheet.listen(this) { viewModel.setListingFilter(it) }
        LostFoundFilterSheet.listen(this) { viewModel.setLostFoundFilter(it) }

        viewModel.controls.observe(viewLifecycleOwner) { showControls(it) }
        viewModel.recent.observe(viewLifecycleOwner) { recent ->
            recentAdapter.submit(recent)
            if (viewModel.state.value == null) showRecent()
        }
        viewModel.state.observe(viewLifecycleOwner) { state -> render(state) }
    }

    private fun setUpQuery(firstOpen: Boolean) {
        if (binding.editQuery.text.isNullOrEmpty() && viewModel.query.isNotEmpty()) {
            binding.editQuery.setText(viewModel.query)
            binding.editQuery.setSelection(viewModel.query.length)
        }
        binding.editQuery.doAfterTextChanged { viewModel.setQuery(it?.toString().orEmpty()) }
        binding.editQuery.setOnEditorActionListener { field, actionId, event ->
            // The keyboard's Search key, or Enter on a hardware keyboard.
            val enter = event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN
            if (actionId == EditorInfo.IME_ACTION_SEARCH || enter) {
                viewModel.remember()
                field.hideKeyboard()
                true
            } else {
                false
            }
        }
        // A fresh search starts with the keyboard open; after rotation the user decides.
        if (firstOpen && viewModel.query.isEmpty()) binding.editQuery.showKeyboard()
    }

    private fun setUpScopes() {
        val context = requireContext()
        binding.chipsScope.setSingleChoices(
            SearchScope.entries.map { it.name }, viewModel.scope.name, allLabel = null,
            labelFor = { name -> SearchAdapter.sectionName(context, SearchScope.valueOf(name)) }
        ) { name -> name?.let { viewModel.setScope(SearchScope.valueOf(it)) } }
    }

    /** "See all" on a section: switch the chips to that scope. */
    private fun setScope(scope: SearchScope) {
        viewModel.setScope(scope)
        setUpScopes()
        binding.recycler.scrollToPosition(0)
    }

    private fun useRecent(query: String) {
        binding.editQuery.setText(query)
        binding.editQuery.setSelection(query.length)
        viewModel.useRecent(query)
        binding.editQuery.hideKeyboard()
    }

    private fun open(result: SearchResult) {
        viewModel.remember()
        binding.editQuery.hideKeyboard()
        when (result) {
            is SearchResult.NoticeResult -> Router.openNotice(this, result.id)
            is SearchResult.EventResult -> Router.openEvent(this, result.id)
            is SearchResult.LostFoundResult -> Router.openLostFound(this, result.id)
            is SearchResult.ListingResult -> Router.openListing(this, result.id)
        }
    }

    private fun render(state: UiState<List<SearchViewModel.Row>>?) {
        when (state) {
            null -> showRecent()
            is UiState.Loading -> {
                binding.recycler.isVisible = false
                binding.stateView.showLoading()
            }
            is UiState.Success -> {
                if (binding.recycler.adapter !== resultAdapter) binding.recycler.adapter = resultAdapter
                binding.recycler.isVisible = true
                binding.stateView.hide()
                resultAdapter.submitList(state.data)
            }
            is UiState.Empty -> {
                binding.recycler.isVisible = false
                when {
                    state.filtered -> binding.stateView.showEmpty(
                        R.drawable.ic_search, R.string.search_empty_title, state.messageRes, R.string.action_clear_filters
                    ) { viewModel.clearFilters() }
                    viewModel.scope != SearchScope.ALL -> binding.stateView.showEmpty(
                        R.drawable.ic_search, R.string.search_empty_title, state.messageRes, R.string.action_search_everything
                    ) { setScope(SearchScope.ALL) }
                    else -> binding.stateView.showEmpty(R.drawable.ic_search, R.string.search_empty_title, state.messageRes)
                }
            }
            is UiState.Error -> {
                binding.recycler.isVisible = false
                binding.stateView.showError(state.messageRes) { viewModel.retry() }
            }
        }
    }

    /** The query is empty: recent searches, or a hint when there are none. */
    private fun showRecent() {
        if (binding.recycler.adapter !== recentAdapter) binding.recycler.adapter = recentAdapter
        if (recentAdapter.itemCount > 0) {
            binding.recycler.isVisible = true
            binding.stateView.hide()
        } else {
            binding.recycler.isVisible = false
            binding.stateView.showEmpty(R.drawable.ic_search, R.string.search_start_title, R.string.search_start_message)
        }
    }

    private fun showControls(controls: SearchViewModel.Controls) {
        binding.filterBar.isVisible = controls.hasFilters
        binding.chipFilters.text = if (controls.filterCount > 0) {
            getString(R.string.market_filters_count, controls.filterCount)
        } else {
            getString(R.string.market_filters)
        }
        binding.chipFilters.contentDescription =
            resources.getQuantityString(R.plurals.cd_market_filters, controls.filterCount, controls.filterCount)
        binding.chipSort.isVisible = controls.scope == SearchScope.MARKET
        binding.chipSort.text = sortLabel(controls.sort)
        binding.chipSort.contentDescription = getString(R.string.cd_sort, binding.chipSort.text)
    }

    private fun openFilters() {
        when (viewModel.scope) {
            SearchScope.LOST_FOUND -> LostFoundFilterSheet.show(this, viewModel.lostFoundFilter, showType = true)
            SearchScope.MARKET -> MarketFilterSheet.show(this, viewModel.listingFilter)
            else -> Unit
        }
    }

    /** Best match (null) or one of the Market's sort orders. */
    private fun chooseSort() {
        val options: List<ListingSort?> = listOf(null) + ListingSort.entries
        val labels = options.map { sortLabel(it) }.toTypedArray()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.market_sort_title)
            .setSingleChoiceItems(labels, options.indexOf(viewModel.controls.value?.sort)) { dialog, which ->
                viewModel.setSort(options[which])
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun sortLabel(sort: ListingSort?): String =
        if (sort == null) getString(R.string.sort_best_match) else MarketUi.sortLabel(requireContext(), sort)

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recycler.adapter = null
        _binding = null
    }

    private companion object {
        const val LOAD_MORE_THRESHOLD = 4
    }
}

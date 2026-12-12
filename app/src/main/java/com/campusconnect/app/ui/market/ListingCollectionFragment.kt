package com.campusconnect.app.ui.market

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.databinding.FragmentListingCollectionBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.LoadMoreFooterAdapter
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.setupStyled
import com.campusconnect.app.ui.common.showEmpty
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.util.UiState

/** "My listings" or "Saved" (opened from Profile): a grid of listings, 20 per page. */
class ListingCollectionFragment : Fragment() {

    private var _binding: FragmentListingCollectionBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ListingCollectionViewModel by viewModels { ListingCollectionViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentListingCollectionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        (activity as? AppCompatActivity)?.supportActionBar?.setTitle(
            if (viewModel.isSaved) R.string.title_saved_listings else R.string.title_my_listings
        )
        val adapter = ListingAdapter(
            onFavorite = if (viewModel.isSaved) ({ viewModel.unsave(it) }) else null
        ) { listing, card -> Router.openListing(this, listing.id, card) }
        adapter.myUid = viewModel.myUid
        val footer = LoadMoreFooterAdapter { viewModel.loadMore() }
        val columns = if (resources.configuration.screenWidthDp >= 600) 3 else 2
        val layoutManager = GridLayoutManager(requireContext(), columns)
        layoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int) = if (position < adapter.itemCount) 1 else columns
        }
        binding.recycler.layoutManager = layoutManager
        binding.recycler.adapter = ConcatAdapter(adapter, footer)
        binding.recycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (layoutManager.findLastVisibleItemPosition() >= adapter.itemCount - 6) viewModel.loadMore()
            }
        })
        binding.swipeRefresh.setupStyled(binding.recycler) { viewModel.refresh() }

        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.recycler.isVisible = state is UiState.Success
            when (state) {
                is UiState.Loading -> binding.stateView.showLoading(skeleton = true)
                is UiState.Success -> {
                    binding.stateView.hide()
                    adapter.submitList(state.data)
                }
                is UiState.Empty -> if (viewModel.isSaved) {
                    binding.stateView.showEmpty(R.drawable.ic_favorite_border, R.string.empty_saved_title, state.messageRes,
                        R.string.action_browse_market) { Router.openTab(this, R.id.market_graph) }
                } else {
                    binding.stateView.showEmpty(R.drawable.ic_sell, R.string.empty_my_listings_title, state.messageRes,
                        R.string.action_sell) { Router.openListingEditor(this, listingId = null) }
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
        viewModel.removed.observe(viewLifecycleOwner) { event ->
            val listing = event.getContentIfNotHandled() ?: return@observe
            showSnackbar(R.string.listing_unsaved, R.string.action_undo) { viewModel.undoUnsave(listing) }
        }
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
}

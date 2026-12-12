package com.campusconnect.app.ui.lostfound

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.databinding.FragmentLostFoundBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.LoadMoreFooterAdapter
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.setSingleChoices
import com.campusconnect.app.ui.common.setupStyled
import com.campusconnect.app.ui.common.showEmpty
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.UiState
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** The Lost & Found tab: Lost | Found, filters, image-first cards and a "Post" button. */
class LostFoundFragment : Fragment() {

    private var _binding: FragmentLostFoundBinding? = null
    private val binding get() = _binding!!
    private val viewModel: LostFoundListViewModel by viewModels { LostFoundListViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLostFoundBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val adapter = LostFoundAdapter { post, card -> Router.openLostFound(this, post.id, card) }
        val footer = LoadMoreFooterAdapter { viewModel.loadMore() }
        binding.recycler.layoutManager = LinearLayoutManager(requireContext())
        binding.recycler.adapter = ConcatAdapter(adapter, footer)
        binding.recycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                val manager = recyclerView.layoutManager as LinearLayoutManager
                if (manager.findLastVisibleItemPosition() >= adapter.itemCount - LOAD_MORE_THRESHOLD) viewModel.loadMore()
                if (dy > 0) binding.fabPost.shrink() else if (dy < 0) binding.fabPost.extend()
            }
        })
        binding.swipeRefresh.setupStyled(binding.recycler) { viewModel.refresh() }
        binding.fabPost.setOnClickListener { Router.openLostFoundEditor(this, postId = null, type = viewModel.type) }

        setUpFilters()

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
                        R.string.action_clear_filters) { viewModel.clearFilters(); setUpFilters() }
                } else {
                    binding.stateView.showEmpty(R.drawable.ic_lost_found, R.string.empty_lost_found_title, state.messageRes,
                        R.string.action_post_item) { binding.fabPost.performClick() }
                }
                is UiState.Error -> binding.stateView.showError(state.messageRes) { viewModel.retry() }
                null -> Unit
            }
        }
        viewModel.footer.observe(viewLifecycleOwner) { footer.state = it }
        viewModel.refreshing.observe(viewLifecycleOwner) { binding.swipeRefresh.isRefreshing = it }
        viewModel.message.observe(viewLifecycleOwner) { event ->
            event.getContentIfNotHandled()?.let { showSnackbar(it) }
        }
    }

    /** Builds the type toggle and filter chips from the ViewModel's current values. */
    private fun setUpFilters() {
        binding.toggleType.clearOnButtonCheckedListeners()
        binding.toggleType.check(if (viewModel.type == LostFoundPost.TYPE_FOUND) R.id.buttonFound else R.id.buttonLost)
        binding.toggleType.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) viewModel.setType(if (checkedId == R.id.buttonFound) LostFoundPost.TYPE_FOUND else LostFoundPost.TYPE_LOST)
        }

        binding.chipsCategory.setSingleChoices(
            Constants.LOST_FOUND_CATEGORIES, viewModel.category, getString(R.string.filter_all)
        ) { viewModel.setCategory(it) }

        updateLocationChip()
        binding.chipLocation.setOnClickListener {
            updateLocationChip() // a Chip toggles itself on click; keep it showing the real filter
            chooseLocation()
        }
    }

    private fun updateLocationChip() {
        val location = viewModel.location
        binding.chipLocation.text = location ?: getString(R.string.lf_any_location)
        binding.chipLocation.isChecked = location != null
    }

    private fun chooseLocation() {
        val options = listOf(getString(R.string.lf_any_location)) + Constants.CAMPUS_LOCATIONS
        val current = viewModel.location?.let { Constants.CAMPUS_LOCATIONS.indexOf(it) + 1 } ?: 0
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.lf_filter_location)
            .setSingleChoiceItems(options.toTypedArray(), current) { dialog, which ->
                viewModel.setLocation(if (which == 0) null else Constants.CAMPUS_LOCATIONS[which - 1])
                updateLocationChip()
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
        const val LOAD_MORE_THRESHOLD = 4
    }
}

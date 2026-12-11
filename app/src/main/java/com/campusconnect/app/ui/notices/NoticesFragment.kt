package com.campusconnect.app.ui.notices

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.campusconnect.app.R
import com.campusconnect.app.databinding.FragmentNoticesBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.clear
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.setup
import com.campusconnect.app.ui.common.setupStyled
import com.campusconnect.app.ui.common.showEmpty
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.UiState

/** Notices list (a page of the Campus screen): pinned first, with search, category chips and pull-to-refresh. */
class NoticesFragment : Fragment() {

    private var _binding: FragmentNoticesBinding? = null
    private val binding get() = _binding!!
    private val viewModel: NoticesViewModel by viewModels { NoticesViewModel.Factory }

    private val adapter = NoticeAdapter { notice, card -> Router.openNotice(this, notice.id, card) }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentNoticesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.recyclerNotices.adapter = adapter
        binding.filterBar.setup(
            hintRes = R.string.search_notices_hint,
            categories = Constants.NOTICE_CATEGORIES,
            query = viewModel.query,
            selectedCategory = viewModel.category,
            onQueryChanged = viewModel::setQuery,
            onCategoryChanged = viewModel::setCategory
        )
        binding.swipeRefresh.setupStyled(binding.recyclerNotices) { viewModel.refresh(userInitiated = true) }

        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.recyclerNotices.isVisible = state is UiState.Success
            when (state) {
                is UiState.Loading -> binding.stateView.showLoading(skeleton = true)
                is UiState.Success -> {
                    binding.stateView.hide()
                    adapter.submitList(state.data)
                }
                is UiState.Empty -> if (state.filtered) {
                    binding.stateView.showEmpty(
                        R.drawable.ic_search, R.string.empty_search_title, state.messageRes,
                        R.string.action_clear_filters
                    ) { binding.filterBar.clear() }
                } else {
                    binding.stateView.showEmpty(
                        R.drawable.ic_campaign, R.string.empty_notices_title, state.messageRes,
                        R.string.action_refresh
                    ) { viewModel.refresh(userInitiated = true) }
                }
                is UiState.Error -> binding.stateView.showError(state.messageRes) { viewModel.refresh() }
                null -> Unit
            }
        }
        viewModel.refreshing.observe(viewLifecycleOwner) { binding.swipeRefresh.isRefreshing = it }
        viewModel.message.observe(viewLifecycleOwner) { oneShot ->
            oneShot.getContentIfNotHandled()?.let { showSnackbar(it) }
        }
    }

    override fun onResume() {
        super.onResume()
        // Reload whenever the page is shown, so new notices appear without restarting the app.
        viewModel.refresh()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recyclerNotices.adapter = null // avoid leaking the view through the adapter
        _binding = null
    }
}

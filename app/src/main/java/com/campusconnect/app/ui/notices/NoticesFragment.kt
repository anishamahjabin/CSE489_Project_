package com.campusconnect.app.ui.notices

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.campusconnect.app.R
import com.campusconnect.app.databinding.FragmentNoticesBinding
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.setup
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showMessage
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.UiState

/** Notices tab: list of notices (pinned first). Tapping one opens the detail screen. */
class NoticesFragment : Fragment() {

    private var _binding: FragmentNoticesBinding? = null
    private val binding get() = _binding!!
    private val viewModel: NoticesViewModel by viewModels { NoticesViewModel.Factory }

    private val adapter = NoticeAdapter { notice ->
        findNavController().navigate(
            R.id.action_notices_to_noticeDetail,
            Bundle().apply { putString("noticeId", notice.id) }
        )
    }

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

        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.recyclerNotices.isVisible = state is UiState.Success
            when (state) {
                is UiState.Loading -> binding.stateView.showLoading()
                is UiState.Success -> {
                    binding.stateView.hide()
                    adapter.submitList(state.data)
                }
                is UiState.Empty -> binding.stateView.showMessage(state.messageRes)
                is UiState.Error -> binding.stateView.showMessage(state.messageRes) { viewModel.refresh() }
                null -> Unit
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Reload every time the tab is shown, so new notices appear without restarting the app.
        viewModel.refresh()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recyclerNotices.adapter = null // avoid leaking the view through the adapter
        _binding = null
    }
}

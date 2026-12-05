package com.campusconnect.app.ui.notices

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.databinding.FragmentNoticeDetailBinding
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showMessage
import com.campusconnect.app.util.DateFormats
import com.campusconnect.app.util.UiState

/** Read-only view of one full notice. */
class NoticeDetailFragment : Fragment() {

    private var _binding: FragmentNoticeDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: NoticeDetailViewModel by viewModels { NoticeDetailViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentNoticeDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.content.isVisible = state is UiState.Success
            when (state) {
                is UiState.Loading -> binding.stateView.showLoading()
                is UiState.Success -> {
                    binding.stateView.hide()
                    show(state.data)
                }
                is UiState.Error -> binding.stateView.showMessage(state.messageRes) { viewModel.load() }
                is UiState.Empty, null -> Unit
            }
        }
    }

    private fun show(notice: Notice) {
        binding.textTitle.text = notice.title
        binding.chipCategory.text = notice.category
        binding.chipPinned.isVisible = notice.pinned
        binding.textMeta.text = getString(
            R.string.notice_meta, DateFormats.dateTime(notice.createdAt), notice.postedBy
        )
        binding.textBody.text = notice.body
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

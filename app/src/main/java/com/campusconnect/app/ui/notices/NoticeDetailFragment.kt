package com.campusconnect.app.ui.notices

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.databinding.FragmentNoticeDetailBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.useContainerTransformEnter
import com.campusconnect.app.util.DateFormats
import com.campusconnect.app.util.UiState

/** Read-only view of one full notice. */
class NoticeDetailFragment : Fragment() {

    private var _binding: FragmentNoticeDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: NoticeDetailViewModel by viewModels { NoticeDetailViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useContainerTransformEnter()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentNoticeDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        // Same name as the tapped card, so the card can grow into this screen.
        binding.root.transitionName =
            NoticeAdapter.transitionName(requireArguments().getString(Router.ARG_NOTICE_ID).orEmpty())
        ViewCompat.setAccessibilityHeading(binding.textTitle, true)

        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.content.isVisible = state is UiState.Success
            when (state) {
                is UiState.Loading -> binding.stateView.showLoading()
                is UiState.Success -> {
                    binding.stateView.hide()
                    show(state.data)
                }
                is UiState.Error -> binding.stateView.showError(state.messageRes) { viewModel.load() }
                is UiState.Empty, null -> Unit
            }
        }
    }

    private fun show(notice: Notice) {
        binding.textTitle.text = notice.title
        binding.textCategory.text = notice.category
        binding.textPinned.isVisible = notice.pinned
        binding.textPostedBy.text = notice.postedBy
        binding.textDate.text = DateFormats.dateTime(notice.createdAt)
        binding.textBody.text = notice.body
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

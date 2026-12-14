package com.campusconnect.app.ui.chat

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.databinding.FragmentInboxBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.showEmpty
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.util.UiState

/**
 * Inbox tab: conversations, most recent first, updating live. Shares [InboxViewModel] with
 * MainActivity (the tab badge), so both use one listener.
 */
class InboxFragment : Fragment() {

    private var _binding: FragmentInboxBinding? = null
    private val binding get() = _binding!!
    private val viewModel: InboxViewModel by activityViewModels { InboxViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentInboxBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val adapter = ChatListAdapter(viewModel.myUid) { chat -> Router.openChat(this, chat.id) }
        val layoutManager = LinearLayoutManager(requireContext())
        binding.recycler.layoutManager = layoutManager
        binding.recycler.adapter = adapter
        binding.recycler.addItemDecoration(DividerItemDecoration(requireContext(), DividerItemDecoration.VERTICAL))
        binding.recycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy > 0 && layoutManager.findLastVisibleItemPosition() >= adapter.itemCount - 3) viewModel.loadMore()
            }
        })

        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.recycler.isVisible = state is UiState.Success
            when (state) {
                is UiState.Loading -> binding.stateView.showLoading(skeleton = true)
                is UiState.Success -> {
                    binding.stateView.hide()
                    adapter.submitList(state.data)
                }
                is UiState.Empty -> binding.stateView.showEmpty(
                    R.drawable.ic_inbox, R.string.inbox_empty_title, R.string.inbox_empty_message,
                    R.string.action_browse_market
                ) { Router.openTab(this, R.id.market_graph) }
                is UiState.Error -> binding.stateView.showError(state.messageRes) { viewModel.retry() }
                null -> Unit
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

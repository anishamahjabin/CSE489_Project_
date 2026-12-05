package com.campusconnect.app.ui.events

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.campusconnect.app.R
import com.campusconnect.app.databinding.FragmentEventsBinding
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.setup
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showMessage
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.UiState

/** Events tab: upcoming events, soonest first. Tapping one opens the detail screen. */
class EventsFragment : Fragment() {

    private var _binding: FragmentEventsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: EventsViewModel by viewModels { EventsViewModel.Factory }

    private val adapter = EventAdapter { event ->
        findNavController().navigate(
            R.id.action_events_to_eventDetail,
            Bundle().apply { putString("eventId", event.id) }
        )
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentEventsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.recyclerEvents.adapter = adapter
        binding.filterBar.setup(
            hintRes = R.string.search_events_hint,
            categories = Constants.EVENT_CATEGORIES,
            query = viewModel.query,
            selectedCategory = viewModel.category,
            onQueryChanged = viewModel::setQuery,
            onCategoryChanged = viewModel::setCategory
        )

        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.recyclerEvents.isVisible = state is UiState.Success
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
        // Reload when the tab is shown again, e.g. after registering on the detail
        // screen, so "seats left" is up to date.
        viewModel.refresh()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recyclerEvents.adapter = null
        _binding = null
    }
}

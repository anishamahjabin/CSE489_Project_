package com.campusconnect.app.ui.events

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.campusconnect.app.R
import com.campusconnect.app.databinding.FragmentEventDetailBinding
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showMessage
import com.campusconnect.app.ui.events.EventDetailViewModel.ButtonState
import com.campusconnect.app.util.DateFormats
import com.campusconnect.app.util.UiState
import com.google.android.material.snackbar.Snackbar

/** Full event information plus the Register / Cancel button. */
class EventDetailFragment : Fragment() {

    private var _binding: FragmentEventDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: EventDetailViewModel by viewModels { EventDetailViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentEventDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.buttonRegister.setOnClickListener { viewModel.onRegisterButtonClicked() }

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
        viewModel.busy.observe(viewLifecycleOwner) { busy ->
            binding.progressRegister.isVisible = busy
            updateButtonEnabled()
        }
        viewModel.message.observe(viewLifecycleOwner) { oneShot ->
            oneShot.getContentIfNotHandled()?.let {
                Snackbar.make(binding.root, it, Snackbar.LENGTH_LONG).show()
            }
        }
    }

    private fun show(details: EventDetailViewModel.Details) {
        val event = details.event
        binding.textTitle.text = event.title
        binding.chipCategory.text = event.category
        binding.textDateTime.text = DateFormats.dateTime(event.startTime)
        binding.textVenue.text = event.venue
        binding.textOrganizer.text = event.organizer
        binding.textSeats.text = getString(
            R.string.event_seats_detail, seatsText(requireContext(), event), event.registeredCount, event.capacity
        )
        binding.textDescription.text = event.description

        binding.buttonRegister.setText(
            when (details.buttonState) {
                ButtonState.REGISTER -> R.string.action_register_event
                ButtonState.REGISTERED -> R.string.action_registered_cancel
                ButtonState.FULL -> R.string.event_full
            }
        )
        updateButtonEnabled()
    }

    /** Disabled while busy, and when the event is full (unless already registered). */
    private fun updateButtonEnabled() {
        val details = (viewModel.state.value as? UiState.Success)?.data
        val busy = viewModel.busy.value == true
        binding.buttonRegister.isEnabled =
            details != null && !busy && details.buttonState != ButtonState.FULL
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

package com.campusconnect.app.ui.events

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.campusconnect.app.R
import com.campusconnect.app.databinding.FragmentEventDetailBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.ui.common.useContainerTransformEnter
import com.campusconnect.app.ui.events.EventDetailViewModel.ButtonState
import com.campusconnect.app.util.DateFormats
import com.campusconnect.app.util.UiState
import com.google.android.material.color.MaterialColors

/** Full event information plus the Register / Cancel button. */
class EventDetailFragment : Fragment() {

    private var _binding: FragmentEventDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: EventDetailViewModel by viewModels { EventDetailViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useContainerTransformEnter()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentEventDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        // Same name as the tapped card, so the card can grow into this screen.
        binding.root.transitionName =
            EventAdapter.transitionName(requireArguments().getString(Router.ARG_EVENT_ID).orEmpty())
        ViewCompat.setAccessibilityHeading(binding.textTitle, true)
        binding.buttonRegister.setOnClickListener { viewModel.onRegisterButtonClicked() }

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
        viewModel.busy.observe(viewLifecycleOwner) { busy ->
            binding.progressRegister.isVisible = busy
            updateButtonEnabled()
        }
        viewModel.message.observe(viewLifecycleOwner) { oneShot ->
            oneShot.getContentIfNotHandled()?.let { showSnackbar(it) }
        }
    }

    private fun show(details: EventDetailViewModel.Details) {
        val event = details.event
        binding.textTitle.text = event.title
        binding.textCategory.text = event.category
        binding.textMonth.text = DateFormats.monthShort(event.startTime)
        binding.textDay.text = DateFormats.dayOfMonth(event.startTime)
        binding.textDate.text = DateFormats.fullDate(event.startTime)
        binding.textTime.text = DateFormats.time(event.startTime)
        binding.textVenue.text = event.venue
        binding.textOrganizer.text = event.organizer
        binding.textDescription.text = event.description

        // Seats: the text says it ("Event full"); the bar's colour only reinforces it.
        binding.textSeats.text = seatsText(requireContext(), event)
        binding.textRegistered.text =
            getString(R.string.event_registered_of, event.registeredCount, event.capacity)
        binding.progressSeats.max = event.capacity.coerceAtLeast(1)
        binding.progressSeats.setProgressCompat(event.registeredCount.coerceAtMost(event.capacity), false)
        binding.progressSeats.setIndicatorColor(
            MaterialColors.getColor(
                binding.progressSeats,
                if (event.isFull) androidx.appcompat.R.attr.colorError else androidx.appcompat.R.attr.colorPrimary
            )
        )

        binding.buttonRegister.setText(
            when (details.buttonState) {
                ButtonState.REGISTER -> R.string.action_register_event
                ButtonState.REGISTERED -> R.string.action_registered_cancel
                ButtonState.FULL -> R.string.event_full
            }
        )
        if (details.buttonState == ButtonState.REGISTERED) {
            binding.buttonRegister.setIconResource(R.drawable.ic_verified)
        } else {
            binding.buttonRegister.icon = null
        }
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

package com.campusconnect.app.ui.notifications

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.campusconnect.app.databinding.FragmentNotificationSettingsBinding
import com.campusconnect.app.notifications.NotificationKind
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.util.UiState

/** Profile → Notification settings. The switches control phone notifications only. */
class NotificationSettingsFragment : Fragment() {

    private var _binding: FragmentNotificationSettingsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: NotificationSettingsViewModel by viewModels { NotificationSettingsViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentNotificationSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.buttonSystemSettings.setOnClickListener { openSystemSettings(requireContext()) }

        viewModel.prefs.observe(viewLifecycleOwner) { state ->
            binding.content.isVisible = state is UiState.Success
            when (state) {
                is UiState.Loading -> binding.stateView.showLoading()
                is UiState.Success -> {
                    binding.stateView.hide()
                    val prefs = state.data
                    bind(binding.switchMessages, prefs.messages, NotificationKind.MESSAGES)
                    bind(binding.switchEvents, prefs.events, NotificationKind.EVENTS)
                    bind(binding.switchAnnouncements, prefs.announcements, NotificationKind.ANNOUNCEMENTS)
                    bind(binding.switchLostFound, prefs.lostFound, NotificationKind.LOST_FOUND)
                }
                is UiState.Error -> binding.stateView.showError(state.messageRes) { viewModel.load() }
                is UiState.Empty, null -> Unit
            }
        }
        viewModel.message.observe(viewLifecycleOwner) { oneShot ->
            oneShot.getContentIfNotHandled()?.let { showSnackbar(it) }
        }
    }

    override fun onResume() {
        super.onResume()
        // The user may come back from Android's settings with notifications turned on or off.
        binding.cardBlocked.isVisible = !NotificationManagerCompat.from(requireContext()).areNotificationsEnabled()
    }

    /** Sets a switch without triggering its listener, then listens for the user's changes. */
    private fun bind(switch: CompoundButton, checked: Boolean, kind: NotificationKind) {
        switch.setOnCheckedChangeListener(null)
        switch.isChecked = checked
        switch.setOnCheckedChangeListener { _, on -> viewModel.set(kind, on) }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        /** Android's notification settings for this app (channels, permission). */
        fun openSystemSettings(context: Context) {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            context.startActivity(intent)
        }
    }
}

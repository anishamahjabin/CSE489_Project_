package com.campusconnect.app.ui.admin

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.recyclerview.widget.LinearLayoutManager
import com.campusconnect.app.R
import com.campusconnect.app.data.model.AdminLog
import com.campusconnect.app.data.model.AdminStats
import com.campusconnect.app.data.repository.AdminRepository
import com.campusconnect.app.databinding.FragmentAdminDashboardBinding
import com.campusconnect.app.databinding.ViewStatTileBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.setupStyled
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import java.text.NumberFormat
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Admin dashboard (Profile → Admin dashboard, admins only): five live counts, the four
 * management screens and the latest admin actions. Refreshes every time it comes back.
 */
class AdminDashboardFragment : Fragment() {

    private var _binding: FragmentAdminDashboardBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AdminDashboardViewModel by viewModels { AdminDashboardViewModel.Factory }
    private val recentAdapter = AdminRowAdapter { }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAdminDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        requireAdmin()
        listenAdminMessages()
        binding.tileReports.setUp(R.string.admin_tile_reports) { Router.openModeration(this) }
        binding.tileUsers.setUp(R.string.admin_tile_users) { Router.openAdminUsers(this) }
        binding.tileListings.setUp(R.string.admin_tile_listings, null)
        binding.tileLostFound.setUp(R.string.admin_tile_lost_found, null)
        binding.tileEvents.setUp(R.string.admin_tile_events) { Router.openAdminEvents(this) }
        binding.buttonModeration.setOnClickListener { Router.openModeration(this) }
        binding.buttonNotices.setOnClickListener { Router.openAdminNotices(this) }
        binding.buttonEvents.setOnClickListener { Router.openAdminEvents(this) }
        binding.buttonUsers.setOnClickListener { Router.openAdminUsers(this) }
        binding.buttonActivity.setOnClickListener { Router.openAdminActivity(this) }
        binding.recyclerRecent.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerRecent.adapter = recentAdapter
        binding.swipeRefresh.setupStyled(binding.scroll) { viewModel.load(userInitiated = true) }

        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.content.isVisible = state is UiState.Success
            when (state) {
                is UiState.Success -> {
                    binding.stateView.hide()
                    show(state.data)
                }
                is UiState.Error -> binding.stateView.showError(state.messageRes) { viewModel.load() }
                else -> binding.stateView.showLoading()
            }
        }
        viewModel.refreshing.observe(viewLifecycleOwner) { binding.swipeRefresh.isRefreshing = it }
    }

    override fun onResume() {
        super.onResume()
        viewModel.load()
    }

    private fun show(dashboard: AdminDashboardViewModel.Dashboard) {
        val stats = dashboard.stats
        binding.tileReports.show(stats.openReports)
        binding.tileUsers.show(stats.users)
        binding.tileListings.show(stats.availableListings)
        binding.tileLostFound.show(stats.openLostFound)
        binding.tileEvents.show(stats.upcomingEvents)
        recentAdapter.submitList(dashboard.recent.map { AdminLabels.logRow(requireContext(), it) })
        binding.textNoActivity.isVisible = dashboard.recent.isEmpty()
        binding.recyclerRecent.isVisible = dashboard.recent.isNotEmpty()
    }

    private fun ViewStatTileBinding.setUp(@StringRes label: Int, onClick: (() -> Unit)?) {
        textLabel.setText(label)
        tile.isClickable = onClick != null
        tile.isFocusable = true
        tile.setOnClickListener(onClick?.let { action -> View.OnClickListener { action() } })
    }

    private fun ViewStatTileBinding.show(value: Long) {
        val number = NumberFormat.getIntegerInstance().format(value)
        textValue.text = number
        tile.contentDescription = getString(R.string.cd_stat_tile, number, textLabel.text)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recyclerRecent.adapter = null
        _binding = null
    }
}

class AdminDashboardViewModel(private val admin: AdminRepository) : ViewModel() {

    data class Dashboard(val stats: AdminStats, val recent: List<AdminLog>)

    private val _state = MutableLiveData<UiState<Dashboard>>()
    val state: LiveData<UiState<Dashboard>> = _state
    private val _refreshing = MutableLiveData(false)
    val refreshing: LiveData<Boolean> = _refreshing

    /** Keeps the numbers on screen while it refreshes; shows the error only if there is nothing yet. */
    fun load(userInitiated: Boolean = false) {
        if (_state.value !is UiState.Success) _state.value = UiState.Loading
        if (userInitiated) _refreshing.value = true
        viewModelScope.launch {
            try {
                val dashboard = coroutineScope {
                    val stats = async { admin.stats() }
                    val recent = async { admin.recentLogs() }
                    Dashboard(stats.await(), recent.await())
                }
                _state.value = UiState.Success(dashboard)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_state.value !is UiState.Success) _state.value = UiState.Error(ErrorMessages.forData(e))
            } finally {
                if (userInitiated) _refreshing.value = false
            }
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer { AdminDashboardViewModel(appContainer().adminRepository) } }
    }
}

package com.campusconnect.app.ui.admin

import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.data.repository.AdminRepository
import com.campusconnect.app.ui.Router
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.DateFormats
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer

/** Admin: events by start time (latest first, past ones marked); tap to edit, "New event". */
class AdminEventsFragment : AdminListFragment<CampusEvent>() {

    override val viewModel: AdminEventsViewModel by viewModels { AdminEventsViewModel.Factory }
    override val emptyIcon = R.drawable.ic_event

    override fun setUpExtras() {
        binding.fab.isVisible = true
        binding.fab.setText(R.string.admin_new_event)
        binding.fab.setOnClickListener { Router.openAdminEventEditor(this, null) }
    }

    override fun row(item: CampusEvent): AdminRow {
        val past = (item.startTime?.toDate()?.time ?: 0L) < System.currentTimeMillis()
        return AdminRow(
            key = item.id,
            title = item.title,
            subtitle = listOf(DateFormats.dateTime(item.startTime), item.venue).filter { it.isNotBlank() }.joinToString(" · "),
            meta = getString(R.string.admin_event_registered, item.registeredCount, item.capacity),
            tag = if (past) getString(R.string.admin_event_past) else null,
            item = item
        )
    }

    override fun onRowClick(item: CampusEvent) = Router.openAdminEventEditor(this, item.id)
}

class AdminEventsViewModel(private val admin: AdminRepository) : AdminListViewModel<CampusEvent>(ContentChanges.Topic.EVENTS) {

    private var all: List<CampusEvent> = emptyList()

    override suspend fun fetch(cursor: Any?): Page<CampusEvent> {
        if (cursor == null) all = admin.getEvents()
        return all.pageAt(cursor)
    }

    override fun emptyState() = UiState.Empty(R.string.admin_events_empty)

    companion object {
        val Factory = viewModelFactory { initializer { AdminEventsViewModel(appContainer().adminRepository) } }
    }
}

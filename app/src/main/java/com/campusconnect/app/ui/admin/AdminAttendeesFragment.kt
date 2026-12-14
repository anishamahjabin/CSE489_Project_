package com.campusconnect.app.ui.admin

import android.content.ClipData
import android.content.Intent
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import androidx.core.content.FileProvider
import androidx.core.view.MenuProvider
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.admin.AttendeeCsv
import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.data.model.Registration
import com.campusconnect.app.data.repository.AdminRepository
import com.campusconnect.app.data.repository.EventRepository
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.util.DateFormats
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import java.io.File
import java.time.ZoneId

/** Admin: who registered for one event, searchable, with "Share CSV" in the toolbar. */
class AdminAttendeesFragment : AdminListFragment<Registration>() {

    override val viewModel: AdminAttendeesViewModel by viewModels { AdminAttendeesViewModel.Factory }
    override val emptyIcon = R.drawable.ic_group

    override fun setUpExtras() {
        binding.layoutSearch.isVisible = true
        binding.layoutSearch.hint = getString(R.string.admin_search_attendees)
        binding.inputSearch.doAfterTextChanged { viewModel.setQuery(it?.toString().orEmpty()) }
        viewModel.event.observe(viewLifecycleOwner) { event ->
            binding.textSummary.isVisible = event != null
            if (event != null) {
                binding.textSummary.text = getString(R.string.admin_attendees_summary, event.title, event.registeredCount, event.capacity)
            }
        }
        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) = menuInflater.inflate(R.menu.menu_admin_attendees, menu)

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                if (menuItem.itemId != R.id.action_share_csv) return false
                shareCsv()
                return true
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)
    }

    override fun clearFilters() {
        binding.inputSearch.text = null
    }

    override fun row(item: Registration) = AdminRow(
        key = item.uid,
        title = item.name,
        subtitle = item.studentId,
        meta = getString(R.string.admin_registered_at, DateFormats.dateTime(item.registeredAt)),
        clickable = false,
        item = item
    )

    /** Writes the CSV to the app's cache and offers it to other apps (read-only link). */
    private fun shareCsv() {
        val attendees = viewModel.attendees
        if (attendees.isEmpty()) {
            showSnackbar(R.string.admin_attendees_none_to_export)
            return
        }
        val context = requireContext()
        val folder = File(context.cacheDir, EXPORT_FOLDER).apply { mkdirs() }
        val file = File(folder, AttendeeCsv.fileName(viewModel.event.value?.title.orEmpty()))
        file.writeText(AttendeeCsv.build(attendees, ZoneId.systemDefault()))
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/csv")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, file.name)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(file.name, uri)
        startActivity(Intent.createChooser(send, getString(R.string.admin_share_csv)))
    }

    private companion object {
        const val EXPORT_FOLDER = "exports"
    }
}

class AdminAttendeesViewModel(
    private val admin: AdminRepository,
    private val events: EventRepository,
    private val eventId: String
) : AdminListViewModel<Registration>() {

    private val _event = MutableLiveData<CampusEvent?>()
    val event: LiveData<CampusEvent?> = _event

    /** Everyone registered (the CSV), whatever the search. */
    var attendees: List<Registration> = emptyList()
        private set
    private var query = ""

    override suspend fun fetch(cursor: Any?): Page<Registration> {
        if (cursor == null && (_event.value == null || attendees.isEmpty())) {
            _event.value = events.getEvent(eventId)
            attendees = admin.getAttendees(eventId)
        }
        val shown = if (query.isEmpty()) attendees else attendees.filter {
            it.name.contains(query, ignoreCase = true) || it.studentId.startsWith(query, ignoreCase = true)
        }
        return shown.pageAt(cursor)
    }

    override fun invalidate() {
        attendees = emptyList()
    }

    fun setQuery(text: String) {
        val trimmed = text.trim()
        if (trimmed == query) return
        query = trimmed
        restart()
    }

    override fun emptyState() =
        if (query.isEmpty()) UiState.Empty(R.string.admin_attendees_empty) else UiState.Empty(R.string.admin_attendees_no_match, filtered = true)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val handle: SavedStateHandle = createSavedStateHandle()
                val c = appContainer()
                AdminAttendeesViewModel(c.adminRepository, c.eventRepository, handle.get<String>(Router.ARG_EVENT_ID).orEmpty())
            }
        }
    }
}

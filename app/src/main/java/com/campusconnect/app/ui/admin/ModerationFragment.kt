package com.campusconnect.app.ui.admin

import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.data.model.Report
import com.campusconnect.app.data.model.ReportTarget
import com.campusconnect.app.data.repository.AdminRepository
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.setSingleChoices
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer

/** Admin: the report queue, newest first, filtered by status (Open by default) and type. */
class ModerationFragment : AdminListFragment<Report>() {

    override val viewModel: ModerationViewModel by viewModels { ModerationViewModel.Factory }
    override val emptyIcon = R.drawable.ic_shield
    override val emptyTitle = R.string.moderation_empty_title

    override fun setUpExtras() {
        binding.scrollStatus.isVisible = true
        binding.scrollType.isVisible = true
        showChips()
    }

    private fun showChips() {
        binding.chipsStatus.setSingleChoices(
            values = ModerationViewModel.STATUSES,
            selected = viewModel.status,
            allLabel = getString(R.string.filter_all),
            labelFor = { getString(AdminLabels.status(it)) }
        ) { viewModel.setStatus(it) }
        binding.chipsType.setSingleChoices(
            values = ReportTarget.entries.map { it.code },
            selected = viewModel.type,
            allLabel = getString(R.string.moderation_all_types),
            labelFor = { getString(AdminLabels.target(it)) }
        ) { viewModel.setType(it) }
    }

    override fun clearFilters() {
        viewModel.clearFilters()
        showChips()
    }

    override fun row(item: Report) = AdminRow(
        key = item.id,
        title = getString(R.string.moderation_row_title, getString(AdminLabels.reason(item.reason)), getString(AdminLabels.target(item.targetType))),
        subtitle = item.details.ifBlank { getString(R.string.moderation_no_details) },
        meta = AdminLabels.ago(requireContext(), item.createdAt),
        tag = getString(AdminLabels.status(item.status)),
        item = item
    )

    override fun onRowClick(item: Report) = Router.openReport(this, item.id)
}

class ModerationViewModel(private val admin: AdminRepository) : AdminListViewModel<Report>(ContentChanges.Topic.REPORTS) {

    /** null = every status / every type. */
    var status: String? = Report.STATUS_OPEN
        private set
    var type: String? = null
        private set

    override suspend fun fetch(cursor: Any?): Page<Report> = admin.getReports(status, type, cursor)

    fun setStatus(value: String?) {
        if (value == status) return
        status = value
        restart()
    }

    fun setType(value: String?) {
        if (value == type) return
        type = value
        restart()
    }

    fun clearFilters() {
        status = null
        type = null
        restart()
    }

    override fun emptyState() = when {
        status == Report.STATUS_OPEN && type == null -> UiState.Empty(R.string.moderation_empty_open)
        status == null && type == null -> UiState.Empty(R.string.moderation_empty)
        else -> UiState.Empty(R.string.moderation_empty_filtered, filtered = true)
    }

    companion object {
        val STATUSES = listOf(Report.STATUS_OPEN, Report.STATUS_DISMISSED, Report.STATUS_RESOLVED)

        val Factory = viewModelFactory { initializer { ModerationViewModel(appContainer().adminRepository) } }
    }
}

package com.campusconnect.app.ui.admin

import androidx.fragment.app.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.AdminLog
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.data.repository.AdminRepository
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer

/** Admin: the whole admin log, newest first, 20 per page. Entries are never changed. */
class AdminActivityFragment : AdminListFragment<AdminLog>() {

    override val viewModel: AdminActivityViewModel by viewModels { AdminActivityViewModel.Factory }
    override val emptyIcon = R.drawable.ic_history

    override fun row(item: AdminLog) = AdminLabels.logRow(requireContext(), item)
}

class AdminActivityViewModel(private val admin: AdminRepository) : AdminListViewModel<AdminLog>() {

    override suspend fun fetch(cursor: Any?): Page<AdminLog> = admin.getLogs(cursor)

    override fun emptyState() = UiState.Empty(R.string.admin_no_activity)

    companion object {
        val Factory = viewModelFactory { initializer { AdminActivityViewModel(appContainer().adminRepository) } }
    }
}

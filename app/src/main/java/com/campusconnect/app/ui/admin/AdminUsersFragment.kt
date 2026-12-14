package com.campusconnect.app.ui.admin

import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.admin.AdminRules
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.repository.AdminRepository
import com.campusconnect.app.ui.Router
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer

/** Admin: the newest accounts, searchable by name, student ID or email; tap for details. */
class AdminUsersFragment : AdminListFragment<User>() {

    override val viewModel: AdminUsersViewModel by viewModels { AdminUsersViewModel.Factory }
    override val emptyIcon = R.drawable.ic_group

    override fun setUpExtras() {
        binding.layoutSearch.isVisible = true
        binding.layoutSearch.hint = getString(R.string.admin_search_users)
        binding.inputSearch.doAfterTextChanged { viewModel.setQuery(it?.toString().orEmpty()) }
    }

    override fun clearFilters() {
        binding.inputSearch.text = null
    }

    override fun row(item: User) = AdminRow(
        key = item.uid,
        title = item.name,
        subtitle = listOf(item.studentId, item.department).filter { it.isNotBlank() }.joinToString(" · "),
        tag = when {
            item.suspended -> getString(R.string.admin_user_suspended)
            item.role == Constants.ROLE_ADMIN -> getString(R.string.role_admin)
            else -> null
        },
        item = item
    )

    override fun onRowClick(item: User) = Router.openAdminUser(this, item.uid)
}

class AdminUsersViewModel(private val admin: AdminRepository) : AdminListViewModel<User>(ContentChanges.Topic.USERS) {

    private var all: List<User>? = null
    private var query = ""

    override suspend fun fetch(cursor: Any?): Page<User> {
        val users = all ?: admin.getUsers().also { all = it }
        return AdminRules.searchUsers(users, query).pageAt(cursor)
    }

    override fun invalidate() {
        all = null
    }

    fun setQuery(text: String) {
        val trimmed = text.trim()
        if (trimmed == query) return
        query = trimmed
        restart()
    }

    override fun emptyState() =
        if (query.isEmpty()) UiState.Empty(R.string.admin_users_empty) else UiState.Empty(R.string.admin_users_no_match, filtered = true)

    companion object {
        val Factory = viewModelFactory { initializer { AdminUsersViewModel(appContainer().adminRepository) } }
    }
}

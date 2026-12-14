package com.campusconnect.app.ui.admin

import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.data.repository.NoticeRepository
import com.campusconnect.app.data.repository.pinnedFirst
import com.campusconnect.app.ui.Router
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.DateFormats
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer

/** Admin: every notice, pinned first; tap to edit, "New notice" to write one. */
class AdminNoticesFragment : AdminListFragment<Notice>() {

    override val viewModel: AdminNoticesViewModel by viewModels { AdminNoticesViewModel.Factory }
    override val emptyIcon = R.drawable.ic_campaign

    override fun setUpExtras() {
        binding.fab.isVisible = true
        binding.fab.setText(R.string.admin_new_notice)
        binding.fab.setOnClickListener { Router.openAdminNoticeEditor(this, null) }
    }

    override fun row(item: Notice) = AdminRow(
        key = item.id,
        title = item.title,
        subtitle = item.category,
        meta = DateFormats.dateTime(item.createdAt),
        tag = if (item.pinned) getString(R.string.pinned) else null,
        item = item
    )

    override fun onRowClick(item: Notice) = Router.openAdminNoticeEditor(this, item.id)
}

class AdminNoticesViewModel(private val notices: NoticeRepository) : AdminListViewModel<Notice>(ContentChanges.Topic.NOTICES) {

    private var all: List<Notice> = emptyList()

    override suspend fun fetch(cursor: Any?): Page<Notice> {
        if (cursor == null) all = notices.getNotices().pinnedFirst()
        return all.pageAt(cursor)
    }

    override fun emptyState() = UiState.Empty(R.string.admin_notices_empty)

    companion object {
        val Factory = viewModelFactory { initializer { AdminNoticesViewModel(appContainer().noticeRepository) } }
    }
}

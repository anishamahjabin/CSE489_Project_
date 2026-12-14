package com.campusconnect.app.ui.admin

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.admin.ModerationPlan
import com.campusconnect.app.data.model.ModerationAction
import com.campusconnect.app.data.model.Report
import com.campusconnect.app.data.model.ReportTarget
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.repository.AdminRepository
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.databinding.FragmentReportDetailBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Admin: one report. Shows who reported what and why, a preview of the reported item (or the
 * chat lines the reporter's app copied, since admins cannot read chats) and the decisions
 * that fit the target. Every decision asks for confirmation and an optional note.
 */
class ReportDetailFragment : Fragment() {

    private var _binding: FragmentReportDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ReportDetailViewModel by viewModels { ReportDetailViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentReportDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        requireAdmin()
        binding.buttonDismiss.setOnClickListener { decide(ModerationAction.DISMISS) }
        binding.buttonRemove.setOnClickListener { decide(ModerationAction.REMOVE_CONTENT) }
        binding.buttonWarn.setOnClickListener { decide(ModerationAction.WARN) }
        binding.buttonSuspend.setOnClickListener { decide(ModerationAction.SUSPEND) }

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
        viewModel.working.observe(viewLifecycleOwner) { working ->
            binding.progressWorking.isVisible = working
            listOf(binding.buttonDismiss, binding.buttonRemove, binding.buttonWarn, binding.buttonSuspend).forEach { it.isEnabled = !working }
        }
        viewModel.message.observe(viewLifecycleOwner) { oneShot -> oneShot.getContentIfNotHandled()?.let { showSnackbar(it) } }
    }

    private fun show(detail: ReportDetailViewModel.Detail) {
        val report = detail.report
        binding.textStatus.text = getString(AdminLabels.status(report.status))
        binding.textReason.text = getString(
            R.string.moderation_row_title,
            getString(AdminLabels.reason(report.reason)),
            getString(AdminLabels.target(report.targetType))
        )
        binding.textDetails.text = report.details.ifBlank { getString(R.string.moderation_no_details) }
        binding.textPeople.text = listOfNotNull(
            getString(R.string.report_reported_by, detail.reporterName ?: getString(R.string.report_unknown_user), AdminLabels.ago(requireContext(), report.createdAt)),
            detail.owner?.let { getString(R.string.report_owner, it.name) }
        ).joinToString("\n")

        // The reported thing: a card that opens it, or "no longer exists".
        val target = ReportTarget.fromCode(report.targetType)
        val preview = detail.preview
        binding.textPreviewTitle.text = preview?.title ?: getString(R.string.report_target_gone)
        binding.textPreviewSubtitle.text = preview?.subtitle.orEmpty()
        binding.textPreviewSubtitle.isVisible = !preview?.subtitle.isNullOrBlank()
        val opens = preview != null && target != ReportTarget.CHAT
        binding.imagePreviewChevron.isVisible = opens
        binding.cardTarget.isClickable = opens
        binding.cardTarget.setOnClickListener(if (opens) View.OnClickListener { openTarget(report) } else null)

        // Chat reports carry the last messages, copied when the student reported.
        binding.textEvidenceTitle.isVisible = report.evidence.isNotEmpty()
        binding.textEvidence.isVisible = report.evidence.isNotEmpty()
        binding.textEvidence.text = report.evidence.joinToString("\n")

        // Already handled: who decided, when and why; no buttons.
        val handled = report.status != Report.STATUS_OPEN
        binding.textHandled.isVisible = handled
        if (handled) {
            val action = ModerationAction.fromCode(report.action)
            binding.textHandled.text = listOfNotNull(
                getString(
                    R.string.report_handled_by,
                    action?.let { getString(ReportDetailViewModel.doneMessage(it)) } ?: getString(AdminLabels.status(report.status)),
                    detail.handlerName ?: getString(R.string.report_unknown_user),
                    AdminLabels.ago(requireContext(), report.handledAt)
                ),
                report.note.takeIf { it.isNotBlank() }?.let { getString(R.string.report_note, it) }
            ).joinToString("\n")
        }
        binding.actions.isVisible = detail.actions.isNotEmpty()
        binding.buttonDismiss.isVisible = ModerationAction.DISMISS in detail.actions
        binding.buttonRemove.isVisible = ModerationAction.REMOVE_CONTENT in detail.actions
        binding.buttonWarn.isVisible = ModerationAction.WARN in detail.actions
        binding.buttonSuspend.isVisible = ModerationAction.SUSPEND in detail.actions
    }

    private fun openTarget(report: Report) {
        when (ReportTarget.fromCode(report.targetType)) {
            ReportTarget.LISTING -> Router.openListing(this, report.targetId)
            ReportTarget.LOST_FOUND -> Router.openLostFound(this, report.targetId)
            ReportTarget.USER -> Router.openAdminUser(this, report.targetId)
            ReportTarget.CHAT, null -> Unit
        }
    }

    private fun decide(action: ModerationAction) {
        val (title, message) = when (action) {
            ModerationAction.DISMISS -> R.string.moderation_confirm_dismiss_title to R.string.moderation_confirm_dismiss
            ModerationAction.REMOVE_CONTENT -> R.string.moderation_confirm_remove_title to R.string.moderation_confirm_remove
            ModerationAction.WARN -> R.string.moderation_confirm_warn_title to R.string.moderation_confirm_warn
            ModerationAction.SUSPEND -> R.string.moderation_confirm_suspend_title to R.string.moderation_confirm_suspend
        }
        confirmWithNote(
            title = title,
            message = getString(message),
            positive = AdminLabels.decision(action),
            hint = R.string.hint_admin_note,
            required = action == ModerationAction.SUSPEND
        ) { note -> viewModel.handle(action, note) }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

class ReportDetailViewModel(
    handle: SavedStateHandle,
    private val admin: AdminRepository,
    private val users: UserRepository,
    private val auth: AuthRepository
) : ViewModel() {

    data class Detail(
        val report: Report,
        val preview: AdminRepository.TargetPreview?,
        val reporterName: String?,
        val owner: User?,
        val handlerName: String?,
        val actions: List<ModerationAction>
    )

    private val reportId: String = handle[Router.ARG_REPORT_ID] ?: ""

    private val _state = MutableLiveData<UiState<Detail>>()
    val state: LiveData<UiState<Detail>> = _state
    private val _working = MutableLiveData(false)
    val working: LiveData<Boolean> = _working
    private val _message = MutableLiveData<OneShot<Int>>()
    val message: LiveData<OneShot<Int>> = _message

    init {
        load()
    }

    fun load() {
        if (_state.value !is UiState.Success) _state.value = UiState.Loading
        viewModelScope.launch {
            try {
                val report = admin.getReport(reportId)
                _state.value = if (report == null) UiState.Error(R.string.error_not_found) else UiState.Success(detailOf(report))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = UiState.Error(ErrorMessages.forData(e))
            }
        }
    }

    private suspend fun detailOf(report: Report): Detail = coroutineScope {
        val preview = async { admin.targetPreview(report) }
        val reporter = async { quietly { users.getUser(report.reporterUid) } }
        val owner = async { report.targetOwnerUid.takeIf { it.isNotBlank() }?.let { uid -> quietly { users.getUser(uid) } } }
        val handler = async { report.handledBy.takeIf { it.isNotBlank() }?.let { uid -> quietly { users.getUser(uid) } } }
        val previewValue = preview.await()
        Detail(
            report = report,
            preview = previewValue,
            reporterName = reporter.await()?.name,
            owner = owner.await(),
            handlerName = handler.await()?.name,
            actions = allowedActions(report, owner.await(), previewValue != null, auth.currentUserId)
        )
    }

    fun handle(action: ModerationAction, note: String) {
        val report = (_state.value as? UiState.Success)?.data?.report ?: return
        if (_working.value == true) return
        _working.value = true
        viewModelScope.launch {
            try {
                admin.handleReport(report, action, note)
                ContentChanges.bump(ContentChanges.Topic.REPORTS)
                if (action == ModerationAction.SUSPEND) ContentChanges.bump(ContentChanges.Topic.USERS)
                _message.value = OneShot(doneMessage(action))
                load()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = OneShot(ErrorMessages.forData(e))
            } finally {
                _working.value = false
            }
        }
    }

    private suspend fun <T> quietly(block: suspend () -> T?): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null // a missing name must not hide the report
    }

    companion object {
        /**
         * The buttons for an OPEN report: what fits the target type, minus Remove when the item
         * is already gone, minus Suspend when the owner is an admin, yourself or unknown.
         */
        fun allowedActions(report: Report, owner: User?, targetExists: Boolean, myUid: String?): List<ModerationAction> {
            if (report.status != Report.STATUS_OPEN) return emptyList()
            return ModerationPlan.actionsFor(ReportTarget.fromCode(report.targetType)).filter { action ->
                when (action) {
                    ModerationAction.REMOVE_CONTENT -> targetExists
                    ModerationAction.WARN -> owner != null
                    ModerationAction.SUSPEND -> owner != null && owner.role != Constants.ROLE_ADMIN && owner.uid != myUid
                    ModerationAction.DISMISS -> true
                }
            }
        }

        fun doneMessage(action: ModerationAction): Int = when (action) {
            ModerationAction.DISMISS -> R.string.moderation_done_dismiss
            ModerationAction.REMOVE_CONTENT -> R.string.moderation_done_remove
            ModerationAction.WARN -> R.string.moderation_done_warn
            ModerationAction.SUSPEND -> R.string.moderation_done_suspend
        }

        val Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                ReportDetailViewModel(createSavedStateHandle(), c.adminRepository, c.userRepository, c.authRepository)
            }
        }
    }
}

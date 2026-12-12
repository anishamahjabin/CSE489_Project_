package com.campusconnect.app.ui.report

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.IdRes
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResult
import androidx.fragment.app.viewModels
import com.campusconnect.app.R
import com.campusconnect.app.data.model.ReportReason
import com.campusconnect.app.data.model.ReportTarget
import com.campusconnect.app.databinding.SheetReportBinding
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.ui.common.expandOnOpen
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

/**
 * "Report" bottom sheet: one reason chip (Spam, Scam, Prohibited item, Offensive, Other)
 * plus optional details. Creates reports/{reporterUid}_{targetType}_{targetId}.
 *
 * Open it with [show] and call [listenForResult] in the host's onViewCreated: the host
 * shows the "Thanks" Snackbar after the sheet closes.
 */
class ReportBottomSheet : BottomSheetDialogFragment() {

    private var _binding: SheetReportBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ReportViewModel by viewModels { ReportViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = SheetReportBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        expandOnOpen()
        binding.textTitle.setText(
            when (viewModel.target) {
                ReportTarget.LISTING -> R.string.report_title_listing
                ReportTarget.LOST_FOUND -> R.string.report_title_lost_found
                ReportTarget.CHAT -> R.string.report_title_chat
                ReportTarget.USER, null -> R.string.report_title_user
            }
        )
        binding.chipsReason.setOnCheckedStateChangeListener { _, _ -> updateSubmitEnabled() }
        binding.buttonSubmit.setOnClickListener {
            val reason = reasonFor(binding.chipsReason.checkedChipId) ?: return@setOnClickListener
            binding.textError.isVisible = false
            viewModel.submit(reason, binding.inputDetails.text?.toString().orEmpty())
        }

        viewModel.sending.observe(viewLifecycleOwner) { sending ->
            binding.progress.isVisible = sending
            binding.buttonSubmit.text = if (sending) "" else getString(R.string.action_send_report)
            binding.chipsReason.isEnabled = !sending
            binding.layoutDetails.isEnabled = !sending
            updateSubmitEnabled()
        }
        viewModel.outcome.observe(viewLifecycleOwner) { event ->
            when (val outcome = event.getContentIfNotHandled()) {
                is ReportViewModel.Outcome.Done -> {
                    setFragmentResult(REQUEST_KEY, bundleOf(RESULT_MESSAGE to outcome.messageRes))
                    dismiss()
                }
                is ReportViewModel.Outcome.Failed -> {
                    binding.textError.setText(outcome.messageRes)
                    binding.textError.isVisible = true
                }
                null -> Unit
            }
        }
    }

    private fun updateSubmitEnabled() {
        binding.buttonSubmit.isEnabled =
            viewModel.sending.value != true && reasonFor(binding.chipsReason.checkedChipId) != null
    }

    private fun reasonFor(@IdRes chipId: Int): ReportReason? = when (chipId) {
        R.id.chipSpam -> ReportReason.SPAM
        R.id.chipScam -> ReportReason.SCAM
        R.id.chipProhibited -> ReportReason.PROHIBITED
        R.id.chipOffensive -> ReportReason.OFFENSIVE
        R.id.chipOther -> ReportReason.OTHER
        else -> null
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_TARGET_TYPE = "targetType"
        const val ARG_TARGET_ID = "targetId"
        const val ARG_TARGET_OWNER = "targetOwnerUid"
        private const val TAG = "report"
        private const val REQUEST_KEY = "report_result"
        private const val RESULT_MESSAGE = "message"

        /** Opens the sheet to report [targetId] (of type [target], owned by [targetOwnerUid]). */
        fun show(host: Fragment, target: ReportTarget, targetId: String, targetOwnerUid: String) {
            if (host.childFragmentManager.findFragmentByTag(TAG) != null) return // already open
            ReportBottomSheet().apply {
                arguments = bundleOf(
                    ARG_TARGET_TYPE to target.code,
                    ARG_TARGET_ID to targetId,
                    ARG_TARGET_OWNER to targetOwnerUid
                )
            }.show(host.childFragmentManager, TAG)
        }

        /** Call from the host's onViewCreated: shows the result Snackbar when the sheet closes. */
        fun listenForResult(host: Fragment) {
            host.childFragmentManager.setFragmentResultListener(REQUEST_KEY, host.viewLifecycleOwner) { _, result ->
                host.showSnackbar(result.getInt(RESULT_MESSAGE))
            }
        }
    }
}

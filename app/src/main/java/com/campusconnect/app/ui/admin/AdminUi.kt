package com.campusconnect.app.ui.admin

import android.content.Context
import android.text.format.DateUtils
import android.view.LayoutInflater
import androidx.annotation.StringRes
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import com.campusconnect.app.R
import com.campusconnect.app.data.model.AdminLog
import com.campusconnect.app.data.model.ModerationAction
import com.campusconnect.app.data.model.Report
import com.campusconnect.app.data.model.ReportReason
import com.campusconnect.app.data.model.ReportTarget
import com.campusconnect.app.databinding.DialogAdminNoteBinding
import com.campusconnect.app.ui.SessionViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.Timestamp

/*
 * Shared pieces of the admin screens: the live role guard, labels for stored codes,
 * the note dialog and the "saved" message passed back to the previous screen.
 */

/**
 * Leaves the admin screens as soon as the signed-in user is not an active admin any more
 * (role changed or suspended while the screen is open). The rules block the writes anyway.
 */
fun Fragment.requireAdmin() {
    val session = ViewModelProvider(requireActivity(), SessionViewModel.Factory)[SessionViewModel::class.java]
    session.user.observe(viewLifecycleOwner) { user ->
        if (!SessionViewModel.isAdmin(user)) {
            val nav = findNavController()
            if (!nav.popBackStack(R.id.profileFragment, false)) nav.navigateUp()
        }
    }
}

/** A short message for the screen underneath (e.g. "Notice saved" after the editor closes). */
fun Fragment.sendAdminMessage(text: String) {
    parentFragmentManager.setFragmentResult(RESULT_ADMIN_MESSAGE, bundleOf(KEY_TEXT to text))
}

/** Shows messages sent with [sendAdminMessage] while this screen is visible. */
fun Fragment.listenAdminMessages() {
    parentFragmentManager.setFragmentResultListener(RESULT_ADMIN_MESSAGE, viewLifecycleOwner) { _, bundle ->
        val text = bundle.getString(KEY_TEXT) ?: return@setFragmentResultListener
        view?.let { Snackbar.make(it, text, Snackbar.LENGTH_LONG).show() }
    }
}

private const val RESULT_ADMIN_MESSAGE = "adminMessage"
private const val KEY_TEXT = "text"

/**
 * A confirmation dialog with a note / reason field. [required] = the action button only works
 * once something is typed. Losing the dialog on rotation is harmless: nothing happened yet.
 */
fun Fragment.confirmWithNote(
    @StringRes title: Int,
    message: CharSequence,
    @StringRes positive: Int,
    @StringRes hint: Int,
    required: Boolean,
    onConfirm: (String) -> Unit
) {
    val note = DialogAdminNoteBinding.inflate(LayoutInflater.from(requireContext()))
    note.layoutNote.hint = getString(hint)
    val dialog = MaterialAlertDialogBuilder(requireContext())
        .setTitle(title)
        .setMessage(message)
        .setView(note.root)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(positive, null)
        .create()
    dialog.setOnShowListener {
        dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
            val text = note.inputNote.text?.toString()?.trim().orEmpty()
            if (required && text.isEmpty()) {
                note.layoutNote.error = getString(R.string.error_required)
                return@setOnClickListener
            }
            dialog.dismiss()
            onConfirm(text)
        }
    }
    dialog.show()
}

/** Labels for the codes stored in reports and admin logs. */
object AdminLabels {

    @StringRes
    fun reason(code: String): Int = when (ReportReason.fromCode(code)) {
        ReportReason.SPAM -> R.string.report_reason_spam
        ReportReason.SCAM -> R.string.report_reason_scam
        ReportReason.PROHIBITED -> R.string.report_reason_prohibited
        ReportReason.OFFENSIVE -> R.string.report_reason_offensive
        ReportReason.OTHER, null -> R.string.report_reason_other
    }

    @StringRes
    fun target(code: String): Int = when (ReportTarget.fromCode(code)) {
        ReportTarget.LISTING -> R.string.report_type_listing
        ReportTarget.LOST_FOUND -> R.string.report_type_lost_found
        ReportTarget.USER -> R.string.report_type_user
        ReportTarget.CHAT -> R.string.report_type_chat
        null -> R.string.report_type_other
    }

    @StringRes
    fun status(code: String): Int = when (code) {
        Report.STATUS_DISMISSED -> R.string.report_status_dismissed
        Report.STATUS_RESOLVED -> R.string.report_status_resolved
        else -> R.string.report_status_open
    }

    @StringRes
    fun decision(action: ModerationAction): Int = when (action) {
        ModerationAction.DISMISS -> R.string.moderation_dismiss
        ModerationAction.REMOVE_CONTENT -> R.string.moderation_remove
        ModerationAction.WARN -> R.string.moderation_warn
        ModerationAction.SUSPEND -> R.string.moderation_suspend
    }

    @StringRes
    fun logAction(action: String): Int = when (action) {
        AdminLog.Actions.CREATE_NOTICE -> R.string.admin_log_create_notice
        AdminLog.Actions.EDIT_NOTICE -> R.string.admin_log_edit_notice
        AdminLog.Actions.PIN_NOTICE -> R.string.admin_log_pin_notice
        AdminLog.Actions.UNPIN_NOTICE -> R.string.admin_log_unpin_notice
        AdminLog.Actions.DELETE_NOTICE -> R.string.admin_log_delete_notice
        AdminLog.Actions.CREATE_EVENT -> R.string.admin_log_create_event
        AdminLog.Actions.EDIT_EVENT -> R.string.admin_log_edit_event
        AdminLog.Actions.DELETE_EVENT -> R.string.admin_log_delete_event
        AdminLog.Actions.DISMISS_REPORT -> R.string.admin_log_dismiss_report
        AdminLog.Actions.REMOVE_CONTENT -> R.string.admin_log_remove_content
        AdminLog.Actions.WARN_USER -> R.string.admin_log_warn_user
        AdminLog.Actions.SUSPEND_USER -> R.string.admin_log_suspend_user
        AdminLog.Actions.UNSUSPEND_USER -> R.string.admin_log_unsuspend_user
        else -> R.string.admin_log_other
    }

    /**
     * "Just now" / "5 minutes ago", in the device's language and time zone. A server time a little ahead
     * of the phone's clock counts as "now" (never "in 0 minutes").
     */
    fun ago(context: Context, timestamp: Timestamp?): String = timestamp?.let {
        val now = System.currentTimeMillis()
        val time = minOf(it.toDate().time, now)
        if (now - time < DateUtils.MINUTE_IN_MILLIS) context.getString(R.string.time_just_now)
        else DateUtils.getRelativeTimeSpanString(time, now, DateUtils.MINUTE_IN_MILLIS).toString()
    }.orEmpty()

    /** An admin log entry as a list row (dashboard and Activity screen). */
    fun logRow(context: Context, log: AdminLog): AdminRow = AdminRow(
        key = log.id,
        title = context.getString(logAction(log.action)),
        subtitle = log.note.ifBlank { null },
        meta = listOf(log.adminName, ago(context, log.createdAt)).filter { it.isNotBlank() }.joinToString(" · "),
        clickable = false,
        item = log
    )
}

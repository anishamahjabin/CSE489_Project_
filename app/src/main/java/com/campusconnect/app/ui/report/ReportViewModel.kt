package com.campusconnect.app.ui.report

import androidx.annotation.StringRes
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Report
import com.campusconnect.app.data.model.ReportReason
import com.campusconnect.app.data.model.ReportTarget
import com.campusconnect.app.data.repository.ChatRepository
import com.campusconnect.app.data.repository.ReportRepository
import com.campusconnect.app.util.ChatEvidence
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.appContainer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Sends one report. Lives as long as the sheet, so a rotation does not cancel the request. */
class ReportViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: ReportRepository,
    private val chats: ChatRepository
) : ViewModel() {

    val target: ReportTarget? = ReportTarget.fromCode(savedStateHandle[ReportBottomSheet.ARG_TARGET_TYPE])
    private val targetId: String = savedStateHandle[ReportBottomSheet.ARG_TARGET_ID] ?: ""
    private val targetOwnerUid: String = savedStateHandle[ReportBottomSheet.ARG_TARGET_OWNER] ?: ""

    /** What happened after Send: done (close the sheet and show [messageRes]) or failed (stay open). */
    sealed class Outcome(@StringRes val messageRes: Int) {
        class Done(@StringRes messageRes: Int) : Outcome(messageRes)
        class Failed(@StringRes messageRes: Int) : Outcome(messageRes)
    }

    private val _sending = MutableLiveData(false)
    val sending: LiveData<Boolean> = _sending

    private val _outcome = MutableLiveData<OneShot<Outcome>>()
    val outcome: LiveData<OneShot<Outcome>> = _outcome

    fun submit(reason: ReportReason, details: String) {
        val target = target ?: return
        if (_sending.value == true || targetId.isEmpty()) return
        _sending.value = true
        viewModelScope.launch {
            val outcome = try {
                val evidence = if (target == ReportTarget.CHAT) chatEvidence() else emptyList()
                val created = repository.submit(target, targetId, targetOwnerUid, reason, details, evidence)
                Outcome.Done(if (created) R.string.report_sent else R.string.report_already)
            } catch (e: Exception) {
                Outcome.Failed(ErrorMessages.forData(e))
            }
            _sending.value = false
            _outcome.value = OneShot(outcome)
        }
    }

    /** The last text messages of the reported chat, read from what this user can already see. */
    private suspend fun chatEvidence(): List<String> {
        val chat = chats.chat(targetId).first().value ?: return emptyList()
        val messages = chats.messages(targetId, Report.MAX_EVIDENCE).first()
        return ChatEvidence.lines(messages, chat.participantNames)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                ReportViewModel(createSavedStateHandle(), c.reportRepository, c.chatRepository)
            }
        }
    }
}

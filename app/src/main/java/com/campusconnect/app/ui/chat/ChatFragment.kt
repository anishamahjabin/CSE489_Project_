package com.campusconnect.app.ui.chat

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.CalendarContract
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.MenuProvider
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Chat
import com.campusconnect.app.data.model.ChatMessage
import com.campusconnect.app.data.model.Meetup
import com.campusconnect.app.data.model.OutgoingMessage
import com.campusconnect.app.data.model.ReportTarget
import com.campusconnect.app.databinding.FragmentChatBinding
import com.campusconnect.app.notifications.ChatPresence
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.ImageLoader
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.ui.report.ReportBottomSheet
import com.campusconnect.app.util.ChatRow
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer

/**
 * One conversation: the item it is about (tap to open), a safety tip, the messages (live) and
 * the text box with "Propose a meetup". Older messages load when scrolling to the top.
 */
class ChatFragment : Fragment() {

    private var _binding: FragmentChatBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ChatViewModel by viewModels { ChatViewModel.Factory }

    private var header: ChatViewModel.Header? = null
    private var hasMessages = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentChatBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val adapter = MessageAdapter(
            onAnswer = { message, accept -> viewModel.answerMeetup(message, accept) },
            onAddToCalendar = ::addToCalendar
        )
        val layoutManager = LinearLayoutManager(requireContext()).apply { stackFromEnd = true }
        binding.recyclerMessages.layoutManager = layoutManager
        binding.recyclerMessages.adapter = adapter
        binding.recyclerMessages.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy < 0 && layoutManager.findFirstVisibleItemPosition() <= LOAD_OLDER_THRESHOLD &&
                    viewModel.hasOlder.value == true
                ) {
                    viewModel.loadOlder()
                }
            }
        })

        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.content.isVisible = state is UiState.Success
            when (state) {
                is UiState.Success -> {
                    binding.stateView.hide()
                    showHeader(state.data)
                    adapter.otherName = state.data.otherName.ifBlank { getString(R.string.chat_unknown_user) }
                }
                is UiState.Error -> binding.stateView.showError(state.messageRes) { viewModel.retry() }
                is UiState.Empty, is UiState.Loading, null -> binding.stateView.showLoading()
            }
            requireActivity().invalidateMenu()
        }

        viewModel.rows.observe(viewLifecycleOwner) { rows ->
            val atBottom = !binding.recyclerMessages.canScrollVertically(1)
            val newestIsMine = (rows.lastOrNull() as? ChatRow.Message)?.mine == true
            val grew = rows.size > adapter.itemCount
            adapter.submitList(rows) {
                // Follow new messages when already at the bottom, or when I just sent one.
                if (_binding != null && rows.isNotEmpty() && grew && (atBottom || newestIsMine)) {
                    binding.recyclerMessages.scrollToPosition(rows.lastIndex)
                }
            }
            hasMessages = rows.isNotEmpty()
            binding.textNoMessages.isVisible = rows.isEmpty()
            requireActivity().invalidateMenu()
        }

        binding.inputMessage.doAfterTextChanged { updateSendButton() }
        viewModel.sending.observe(viewLifecycleOwner) { updateSendButton() }
        binding.buttonSend.setOnClickListener { viewModel.sendText(binding.inputMessage.text?.toString().orEmpty()) }
        binding.buttonMeetup.setOnClickListener { MeetupSheet.show(this) }
        MeetupSheet.listen(this) { place, startMs -> viewModel.proposeMeetup(place, startMs) }

        viewModel.sent.observe(viewLifecycleOwner) { event ->
            if (event.getContentIfNotHandled() is OutgoingMessage.Text) binding.inputMessage.text = null
        }
        viewModel.failed.observe(viewLifecycleOwner) { event ->
            event.getContentIfNotHandled()?.let { failure ->
                showSnackbar(R.string.chat_send_failed, R.string.action_retry) { viewModel.retrySend(failure.message) }
            }
        }
        viewModel.message.observe(viewLifecycleOwner) { event ->
            event.getContentIfNotHandled()?.let { showSnackbar(it) }
        }

        ReportBottomSheet.listenForResult(this)
        addMenu()
    }

    private fun showHeader(header: ChatViewModel.Header) {
        this.header = header
        val name = header.otherName.ifBlank { getString(R.string.chat_unknown_user) }
        (activity as? AppCompatActivity)?.supportActionBar?.title = name
        binding.textItemType.text = ChatUi.contextTypeLabel(requireContext(), header.contextType)
        binding.textItemTitle.text = header.title
        ImageLoader.loadBase64(binding.imageItem, "chat/${header.contextType}/${header.contextId}", header.thumb, R.drawable.placeholder_photo)
        binding.itemHeader.contentDescription = getString(R.string.cd_open_item, header.title)
        binding.itemHeader.setOnClickListener {
            if (header.contextType == Chat.CONTEXT_LOST_FOUND) Router.openLostFound(this, header.contextId)
            else Router.openListing(this, header.contextId)
        }
    }

    private fun updateSendButton() {
        val binding = _binding ?: return
        binding.buttonSend.isEnabled = !binding.inputMessage.text.isNullOrBlank() && viewModel.sending.value != true
    }

    /** An accepted meetup: opens the calendar app with the place and time filled in. */
    private fun addToCalendar(message: ChatMessage) {
        val meetup = message.meetup ?: return
        val start = meetup.startTime?.toDate()?.time ?: return
        val intent = Intent(Intent.ACTION_INSERT)
            .setData(CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + Meetup.DURATION_MS)
            .putExtra(CalendarContract.Events.TITLE, getString(R.string.meetup_calendar_title, header?.title.orEmpty()))
            .putExtra(CalendarContract.Events.EVENT_LOCATION, meetup.location)
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            showSnackbar(R.string.error_no_calendar)
        }
    }

    private fun addMenu() {
        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) =
                menuInflater.inflate(R.menu.menu_chat, menu)

            override fun onPrepareMenu(menu: Menu) {
                // A conversation can be reported once it exists (has messages).
                menu.findItem(R.id.action_report).isVisible = header != null && hasMessages
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                val current = header ?: return false
                if (menuItem.itemId != R.id.action_report) return false
                ReportBottomSheet.show(this@ChatFragment, ReportTarget.CHAT, viewModel.chatId, current.otherUid)
                return true
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)
    }

    override fun onStart() {
        super.onStart()
        viewModel.onScreenStarted()
        // While this chat is on screen its new messages make no banner or notification.
        val chatId = viewModel.chatId
        if (chatId.isNotEmpty()) {
            ChatPresence.openChatId = chatId
            appContainer().systemNotifier.cancelChat(chatId)
        }
    }

    override fun onStop() {
        if (ChatPresence.openChatId == viewModel.chatId) ChatPresence.openChatId = null
        viewModel.onScreenStopped()
        super.onStop()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recyclerMessages.adapter = null
        _binding = null
    }

    private companion object {
        const val LOAD_OLDER_THRESHOLD = 3
    }
}

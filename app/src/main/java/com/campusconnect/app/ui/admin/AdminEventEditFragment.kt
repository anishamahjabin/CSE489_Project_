package com.campusconnect.app.ui.admin

import android.os.Bundle
import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.MenuProvider
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.fragment.findNavController
import com.campusconnect.app.R
import com.campusconnect.app.admin.AdminForms
import com.campusconnect.app.admin.AdminForms.Field
import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.model.EventDraft
import com.campusconnect.app.data.repository.AdminRepository
import com.campusconnect.app.data.repository.EventRepository
import com.campusconnect.app.databinding.FragmentAdminEventEditBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.ui.common.toMessage
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.DateFormats
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.FieldError
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import com.campusconnect.app.util.hideKeyboard
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.google.firebase.Timestamp
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/**
 * Admin: create or edit an event. Moving the date/time or venue notifies the registered
 * students; the capacity can never go below the number already registered.
 */
class AdminEventEditFragment : Fragment() {

    private var _binding: FragmentAdminEventEditBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AdminEventEditViewModel by viewModels { AdminEventEditViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAdminEventEditBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        requireAdmin()
        if (viewModel.isEditing) {
            (activity as? AppCompatActivity)?.supportActionBar?.setTitle(R.string.title_admin_event_edit)
            requireActivity().addMenuProvider(object : MenuProvider {
                override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                    menuInflater.inflate(R.menu.menu_admin_event_edit, menu)
                }

                override fun onMenuItemSelected(menuItem: MenuItem): Boolean = when (menuItem.itemId) {
                    R.id.action_attendees -> {
                        viewModel.eventId?.let { Router.openAdminAttendees(this@AdminEventEditFragment, it) }
                        true
                    }
                    R.id.action_delete -> {
                        confirmDelete()
                        true
                    }
                    else -> false
                }
            }, viewLifecycleOwner, Lifecycle.State.RESUMED)
        }
        binding.inputCategory.setAdapter(ArrayAdapter(requireContext(), R.layout.item_dropdown, Constants.EVENT_CATEGORIES))
        binding.inputCategory.setOnItemClickListener { _, _, _, _ -> binding.layoutCategory.error = null }
        binding.buttonDate.setOnClickListener { pickDate() }
        binding.buttonTime.setOnClickListener { pickTime() }
        (childFragmentManager.findFragmentByTag(TAG_DATE) as? MaterialDatePicker<*>)?.let(::listenToDate)
        (childFragmentManager.findFragmentByTag(TAG_TIME) as? MaterialTimePicker)?.let(::listenToTime)
        binding.buttonSave.setOnClickListener {
            it.hideKeyboard()
            viewModel.save(
                title = binding.inputTitle.text?.toString().orEmpty(),
                description = binding.inputDescription.text?.toString().orEmpty(),
                venue = binding.inputVenue.text?.toString().orEmpty(),
                organizer = binding.inputOrganizer.text?.toString().orEmpty(),
                category = binding.inputCategory.text?.toString(),
                capacity = binding.inputCapacity.text?.toString().orEmpty()
            )
        }

        viewModel.loadState.observe(viewLifecycleOwner) { state ->
            binding.content.isVisible = state is UiState.Success
            when (state) {
                is UiState.Success -> binding.stateView.hide()
                is UiState.Error -> binding.stateView.showError(state.messageRes) { viewModel.load() }
                else -> binding.stateView.showLoading()
            }
        }
        viewModel.prefill.observe(viewLifecycleOwner) { oneShot ->
            oneShot.getContentIfNotHandled()?.let { event ->
                binding.inputTitle.setText(event.title)
                binding.inputDescription.setText(event.description)
                binding.inputVenue.setText(event.venue)
                binding.inputOrganizer.setText(event.organizer)
                binding.inputCategory.setText(event.category, false)
                // Plain digits (not localised): the field is parsed back with toIntOrNull().
                binding.inputCapacity.setText(String.format(Locale.ROOT, "%d", event.capacity))
            }
        }
        viewModel.registered.observe(viewLifecycleOwner) { count ->
            binding.textRegistered.isVisible = viewModel.isEditing
            binding.textRegistered.text = resources.getQuantityString(R.plurals.admin_event_registered_now, count, count)
        }
        viewModel.start.observe(viewLifecycleOwner) { start ->
            val timestamp = viewModel.timestampOf(start)
            binding.buttonDate.text = DateFormats.shortDate(timestamp)
            binding.buttonTime.text = DateFormats.time(timestamp)
        }
        viewModel.errors.observe(viewLifecycleOwner) { errors ->
            val context = requireContext()
            binding.layoutTitle.error = errors[Field.TITLE].toMessage(context)
            binding.layoutDescription.error = errors[Field.DESCRIPTION].toMessage(context)
            binding.layoutVenue.error = errors[Field.VENUE].toMessage(context)
            binding.layoutOrganizer.error = errors[Field.ORGANIZER].toMessage(context)
            binding.layoutCategory.error = errors[Field.CATEGORY].toMessage(context)
            binding.layoutCapacity.error = errors[Field.CAPACITY].toMessage(context)
            binding.textTimeError.isVisible = errors.containsKey(Field.START)
        }
        viewModel.saving.observe(viewLifecycleOwner) { saving ->
            binding.progressWorking.isVisible = saving
            binding.buttonSave.isEnabled = !saving
        }
        viewModel.done.observe(viewLifecycleOwner) { oneShot ->
            oneShot.getContentIfNotHandled()?.let { result ->
                sendAdminMessage(doneText(result))
                findNavController().navigateUp()
            }
        }
        viewModel.message.observe(viewLifecycleOwner) { oneShot -> oneShot.getContentIfNotHandled()?.let { showSnackbar(it) } }
    }

    private fun doneText(result: AdminEventEditViewModel.Done): String = when {
        result.deleted && result.notified > 0 ->
            resources.getQuantityString(R.plurals.admin_event_deleted_notified, result.notified, result.notified)
        result.deleted -> getString(R.string.admin_event_deleted)
        result.notified > 0 -> resources.getQuantityString(R.plurals.admin_event_saved_notified, result.notified, result.notified)
        else -> getString(R.string.admin_event_saved)
    }

    private fun confirmDelete() {
        val registered = viewModel.registered.value ?: 0
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.admin_delete_event_title)
            .setMessage(resources.getQuantityString(R.plurals.admin_delete_event_message, registered, registered))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ -> viewModel.delete() }
            .show()
    }

    private fun pickDate() {
        if (childFragmentManager.findFragmentByTag(TAG_DATE) != null) return
        val current = viewModel.start.value ?: return
        // The date picker works in UTC midnight milliseconds.
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.admin_pick_date)
            .setSelection(current.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
            .build()
        listenToDate(picker)
        picker.show(childFragmentManager, TAG_DATE)
    }

    private fun listenToDate(picker: MaterialDatePicker<*>) {
        picker.addOnPositiveButtonClickListener { selection ->
            val millis = selection as? Long ?: return@addOnPositiveButtonClickListener
            viewModel.setDate(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
        }
    }

    private fun pickTime() {
        if (childFragmentManager.findFragmentByTag(TAG_TIME) != null) return
        val current = viewModel.start.value ?: return
        val format = if (DateFormat.is24HourFormat(requireContext())) TimeFormat.CLOCK_24H else TimeFormat.CLOCK_12H
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(format)
            .setHour(current.hour)
            .setMinute(current.minute)
            .setTitleText(R.string.admin_pick_time)
            .build()
        listenToTime(picker)
        picker.show(childFragmentManager, TAG_TIME)
    }

    private fun listenToTime(picker: MaterialTimePicker) {
        picker.addOnPositiveButtonClickListener { viewModel.setTime(LocalTime.of(picker.hour, picker.minute)) }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val TAG_DATE = "eventDate"
        const val TAG_TIME = "eventTime"
    }
}

class AdminEventEditViewModel(
    handle: SavedStateHandle,
    private val admin: AdminRepository,
    private val events: EventRepository,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val now: () -> Long = System::currentTimeMillis
) : ViewModel() {

    /** What happened, for the message on the list: [notified] students got a notification. */
    data class Done(val deleted: Boolean, val notified: Int)

    val eventId: String? = handle[Router.ARG_EVENT_ID]
    val isEditing get() = eventId != null
    private var original: CampusEvent? = null

    private val _loadState = MutableLiveData<UiState<Unit>>()
    val loadState: LiveData<UiState<Unit>> = _loadState
    private val _prefill = MutableLiveData<OneShot<CampusEvent>>()
    val prefill: LiveData<OneShot<CampusEvent>> = _prefill
    private val _start = MutableLiveData(defaultStart())
    val start: LiveData<LocalDateTime> = _start
    private val _registered = MutableLiveData(0)
    val registered: LiveData<Int> = _registered
    private val _errors = MutableLiveData<Map<Field, FieldError>>(emptyMap())
    val errors: LiveData<Map<Field, FieldError>> = _errors
    private val _saving = MutableLiveData(false)
    val saving: LiveData<Boolean> = _saving
    private val _done = MutableLiveData<OneShot<Done>>()
    val done: LiveData<OneShot<Done>> = _done
    private val _message = MutableLiveData<OneShot<Int>>()
    val message: LiveData<OneShot<Int>> = _message

    init {
        load()
    }

    fun load() {
        val id = eventId ?: run {
            _loadState.value = UiState.Success(Unit)
            return
        }
        _loadState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val event = events.getEvent(id)
                if (event == null) {
                    _loadState.value = UiState.Error(R.string.error_not_found)
                } else {
                    original = event
                    event.startTime?.let { _start.value = LocalDateTime.ofInstant(it.toDate().toInstant(), zone) }
                    _registered.value = event.registeredCount
                    _prefill.value = OneShot(event)
                    _loadState.value = UiState.Success(Unit)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _loadState.value = UiState.Error(ErrorMessages.forData(e))
            }
        }
    }

    fun setDate(date: java.time.LocalDate) {
        val current = _start.value ?: return
        _start.value = LocalDateTime.of(date, current.toLocalTime())
        clearStartError()
    }

    fun setTime(time: LocalTime) {
        val current = _start.value ?: return
        _start.value = LocalDateTime.of(current.toLocalDate(), time)
        clearStartError()
    }

    private fun clearStartError() {
        val errors = _errors.value.orEmpty()
        if (Field.START in errors) _errors.value = errors - Field.START
    }

    fun timestampOf(start: LocalDateTime): Timestamp = Timestamp(start.atZone(zone).toInstant())

    fun save(title: String, description: String, venue: String, organizer: String, category: String?, capacity: String) {
        if (_saving.value == true) return
        val start = _start.value ?: return
        val startTime = timestampOf(start)
        val startChanged = original?.startTime?.seconds != startTime.seconds
        val errors = AdminForms.eventErrors(
            title, description, venue, organizer, category,
            startMillis = startTime.toDate().time,
            startChanged = startChanged,
            capacityText = capacity,
            registered = original?.registeredCount ?: 0,
            nowMillis = now()
        )
        _errors.value = errors
        if (errors.isNotEmpty()) return
        val draft = EventDraft(
            title = title.trim(),
            description = description.trim(),
            venue = venue.trim(),
            category = category.orEmpty().trim(),
            organizer = organizer.trim(),
            startTime = startTime,
            capacity = capacity.trim().toInt()
        )
        run(deleted = false) { admin.saveEvent(eventId, draft) }
    }

    fun delete() {
        val event = original ?: return
        run(deleted = true) { admin.deleteEvent(event) }
    }

    private fun run(deleted: Boolean, action: suspend () -> Int) {
        _saving.value = true
        viewModelScope.launch {
            try {
                val notified = action()
                ContentChanges.bump(ContentChanges.Topic.EVENTS)
                _done.value = OneShot(Done(deleted, notified))
            } catch (e: CancellationException) {
                throw e
            } catch (_: IllegalArgumentException) {
                // Someone registered meanwhile and the capacity is now too low.
                _message.value = OneShot(R.string.error_capacity_changed)
                load()
            } catch (e: Exception) {
                _message.value = OneShot(ErrorMessages.forData(e))
            } finally {
                _saving.value = false
            }
        }
    }

    /** Tomorrow at the next full hour. */
    private fun defaultStart(): LocalDateTime =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(now()), zone).plusDays(1).plusHours(1).withMinute(0).withSecond(0).withNano(0)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                AdminEventEditViewModel(createSavedStateHandle(), c.adminRepository, c.eventRepository)
            }
        }
    }
}

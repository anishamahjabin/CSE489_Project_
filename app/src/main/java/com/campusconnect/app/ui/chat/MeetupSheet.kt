package com.campusconnect.app.ui.chat

import android.os.Bundle
import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResult
import com.campusconnect.app.R
import com.campusconnect.app.databinding.SheetMeetupBinding
import com.campusconnect.app.ui.common.expandOnOpen
import com.campusconnect.app.ui.common.selectedValue
import com.campusconnect.app.ui.common.setSingleChoices
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.DateFormats
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.google.firebase.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * "Propose a meetup": one of the public campus places, a date (today or later) and a time.
 * The choice survives rotation; the result goes back to the chat, whose ViewModel checks it again.
 */
class MeetupSheet : BottomSheetDialogFragment() {

    private var _binding: SheetMeetupBinding? = null
    private val binding get() = _binding!!

    private var date: LocalDate = LocalDate.now()
    private var time: LocalTime = defaultTime()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = SheetMeetupBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        expandOnOpen()
        ViewCompat.setAccessibilityHeading(binding.textSheetTitle, true)
        if (savedInstanceState != null) {
            date = LocalDate.ofEpochDay(savedInstanceState.getLong(STATE_DATE))
            time = LocalTime.ofSecondOfDay(savedInstanceState.getLong(STATE_TIME))
        } else if (time.hour < LocalTime.now().hour) {
            // Late in the evening the default hour (next full hour) is tomorrow morning.
            date = date.plusDays(1)
        }
        binding.chipsPlace.setSingleChoices(Constants.CAMPUS_LOCATIONS, savedInstanceState?.getString(STATE_PLACE), null) {
            binding.textPlaceError.isVisible = false
        }
        binding.textPlaceError.isVisible = false
        binding.textTimeError.isVisible = false
        showDateTime()

        binding.buttonDate.setOnClickListener { pickDate() }
        binding.buttonTime.setOnClickListener { pickTime() }
        // After rotation an open picker comes back without its listener: attach it again.
        (childFragmentManager.findFragmentByTag(TAG_DATE) as? MaterialDatePicker<*>)?.let(::listenToDate)
        (childFragmentManager.findFragmentByTag(TAG_TIME) as? MaterialTimePicker)?.let(::listenToTime)

        binding.buttonPropose.setOnClickListener {
            val place = binding.chipsPlace.selectedValue
            val startMs = startMillis()
            val placeOk = place != null
            val timeOk = startMs > System.currentTimeMillis()
            binding.textPlaceError.isVisible = !placeOk
            binding.textTimeError.isVisible = !timeOk
            if (!placeOk || !timeOk) return@setOnClickListener
            setFragmentResult(REQUEST_KEY, bundleOf(RESULT_PLACE to place, RESULT_START to startMs))
            dismiss()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(STATE_DATE, date.toEpochDay())
        outState.putLong(STATE_TIME, time.toSecondOfDay().toLong())
        _binding?.chipsPlace?.selectedValue?.let { outState.putString(STATE_PLACE, it) }
    }

    private fun startMillis(): Long =
        LocalDateTime.of(date, time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun showDateTime() {
        val start = Timestamp(Instant.ofEpochMilli(startMillis()))
        binding.buttonDate.text = DateFormats.shortDate(start)
        binding.buttonTime.text = DateFormats.time(start)
        binding.textTimeError.isVisible = false
    }

    private fun pickDate() {
        if (childFragmentManager.findFragmentByTag(TAG_DATE) != null) return
        // The date picker works in UTC midnight milliseconds.
        val todayUtc = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.meetup_pick_date)
            .setSelection(date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
            .setCalendarConstraints(CalendarConstraints.Builder().setValidator(DateValidatorPointForward.from(todayUtc)).build())
            .build()
        listenToDate(picker)
        picker.show(childFragmentManager, TAG_DATE)
    }

    private fun listenToDate(picker: MaterialDatePicker<*>) {
        picker.addOnPositiveButtonClickListener { selection ->
            val millis = selection as? Long ?: return@addOnPositiveButtonClickListener
            date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
            if (_binding != null) showDateTime()
        }
    }

    private fun pickTime() {
        if (childFragmentManager.findFragmentByTag(TAG_TIME) != null) return
        val format = if (DateFormat.is24HourFormat(requireContext())) TimeFormat.CLOCK_24H else TimeFormat.CLOCK_12H
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(format)
            .setHour(time.hour)
            .setMinute(time.minute)
            .setTitleText(R.string.meetup_pick_time)
            .build()
        listenToTime(picker)
        picker.show(childFragmentManager, TAG_TIME)
    }

    private fun listenToTime(picker: MaterialTimePicker) {
        picker.addOnPositiveButtonClickListener {
            time = LocalTime.of(picker.hour, picker.minute)
            if (_binding != null) showDateTime()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val TAG = "meetup"
        private const val TAG_DATE = "meetupDate"
        private const val TAG_TIME = "meetupTime"
        private const val STATE_DATE = "date"
        private const val STATE_TIME = "time"
        private const val STATE_PLACE = "place"
        private const val REQUEST_KEY = "meetup"
        private const val RESULT_PLACE = "place"
        private const val RESULT_START = "start"

        /** The next full hour, e.g. 15:00 at 14:20. */
        private fun defaultTime(): LocalTime = LocalTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0)

        fun show(host: Fragment) {
            if (host.childFragmentManager.findFragmentByTag(TAG) != null) return
            MeetupSheet().show(host.childFragmentManager, TAG)
        }

        /** Call from the host's onViewCreated: [onProposed] receives the place and start time. */
        fun listen(host: Fragment, onProposed: (place: String, startTimeMs: Long) -> Unit) {
            host.childFragmentManager.setFragmentResultListener(REQUEST_KEY, host.viewLifecycleOwner) { _, result ->
                onProposed(result.getString(RESULT_PLACE).orEmpty(), result.getLong(RESULT_START))
            }
        }
    }
}

package com.campusconnect.app.ui.notifications

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.fragment.app.setFragmentResult
import com.campusconnect.app.databinding.SheetNotificationPermissionBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

/**
 * Explains why we would like to send notifications BEFORE Android asks (Android 13+).
 * "Allow" returns [RESULT_KEY] with [KEY_ALLOW] = true; MainActivity then shows the system prompt.
 */
class NotificationPermissionSheet : BottomSheetDialogFragment() {

    private var _binding: SheetNotificationPermissionBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = SheetNotificationPermissionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        ViewCompat.setAccessibilityHeading(binding.textTitle, true)
        binding.buttonAllow.setOnClickListener { answer(true) }
        binding.buttonNotNow.setOnClickListener { answer(false) }
    }

    private fun answer(allow: Boolean) {
        setFragmentResult(RESULT_KEY, bundleOf(KEY_ALLOW to allow))
        dismiss()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "NotificationPermissionSheet"
        const val RESULT_KEY = "notificationPermission"
        const val KEY_ALLOW = "allow"
    }
}

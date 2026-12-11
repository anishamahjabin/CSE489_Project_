package com.campusconnect.app.ui.common

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.campusconnect.app.R
import com.campusconnect.app.databinding.FragmentPlaceholderBinding

/**
 * Temporary screen for a bottom-bar tab whose feature is built in a later phase.
 * The icon and message come from navigation arguments ("icon", "message").
 */
class PlaceholderFragment : Fragment() {

    private var _binding: FragmentPlaceholderBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPlaceholderBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val args = arguments ?: Bundle.EMPTY
        binding.stateView.showEmpty(
            icon = args.getInt(ARG_ICON, R.drawable.ic_school),
            title = R.string.coming_soon_title,
            message = args.getInt(ARG_MESSAGE, R.string.coming_soon_title)
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_ICON = "icon"
        const val ARG_MESSAGE = "message"
    }
}

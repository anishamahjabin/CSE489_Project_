package com.campusconnect.app.ui.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.campusconnect.app.CampusConnectApp
import com.campusconnect.app.databinding.FragmentProfileBinding
import com.campusconnect.app.ui.auth.AuthActivity
import com.campusconnect.app.util.startFresh

/** Profile tab (step 2: logout only; the full profile comes in step 3). */
class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.buttonLogout.setOnClickListener {
            (requireActivity().application as CampusConnectApp).container.authRepository.logout()
            // Clear the back stack so "Back" cannot return to signed-in screens.
            requireActivity().startFresh(AuthActivity::class.java)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

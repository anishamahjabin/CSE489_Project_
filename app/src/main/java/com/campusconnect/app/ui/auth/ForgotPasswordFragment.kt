package com.campusconnect.app.ui.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.campusconnect.app.databinding.FragmentForgotPasswordBinding
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.clearErrorOnEdit

/** Asks for an email and sends a Firebase password-reset link to it. */
class ForgotPasswordFragment : Fragment() {

    private var _binding: FragmentForgotPasswordBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ForgotPasswordViewModel by viewModels { ForgotPasswordViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentForgotPasswordBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        // Pre-fill once with the email typed on the login screen (not again after rotation).
        if (savedInstanceState == null) {
            binding.inputEmail.setText(arguments?.getString("email").orEmpty())
        }
        binding.buttonSend.setOnClickListener {
            viewModel.sendResetEmail(binding.inputEmail.text.toString())
        }
        binding.layoutEmail.clearErrorOnEdit()
        binding.buttonBackToLogin.setOnClickListener { findNavController().popBackStack() }

        viewModel.emailError.observe(viewLifecycleOwner) {
            binding.layoutEmail.error = it.toMessage(requireContext())
        }
        viewModel.state.observe(viewLifecycleOwner) { state ->
            val loading = state is UiState.Loading
            binding.progress.isVisible = loading
            binding.buttonSend.isEnabled = !loading
            binding.textError.isVisible = state is UiState.Error
            binding.textSuccess.isVisible = state is UiState.Success
            if (state is UiState.Error) binding.textError.setText(state.messageRes)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

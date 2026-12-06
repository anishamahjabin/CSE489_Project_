package com.campusconnect.app.ui.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.campusconnect.app.CampusConnectApp
import com.campusconnect.app.R
import com.campusconnect.app.databinding.FragmentLoginBinding
import com.campusconnect.app.ui.MainActivity
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.clearErrorOnEdit
import com.campusconnect.app.util.startFresh

/** Email + password login. All logic lives in [LoginViewModel]; this class only draws the UI. */
class LoginFragment : Fragment() {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!
    private val viewModel: LoginViewModel by viewModels { LoginViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLoginBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.buttonLogin.setOnClickListener { submit() }
        binding.layoutEmail.clearErrorOnEdit()
        binding.layoutPassword.clearErrorOnEdit()
        binding.inputPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) { submit(); true } else false
        }
        binding.buttonRegister.setOnClickListener {
            findNavController().navigate(R.id.action_login_to_register)
        }
        // Password reset needs an email service, so it is hidden in the phone-only version.
        val app = requireActivity().application as CampusConnectApp
        binding.buttonForgotPassword.isVisible = app.container.authRepository.supportsPasswordReset
        binding.buttonForgotPassword.setOnClickListener {
            findNavController().navigate(
                R.id.action_login_to_forgotPassword,
                Bundle().apply { putString("email", binding.inputEmail.text.toString().trim()) }
            )
        }

        viewModel.fieldErrors.observe(viewLifecycleOwner) { errors ->
            binding.layoutEmail.error = errors.email.toMessage(requireContext())
            binding.layoutPassword.error = errors.password.toMessage(requireContext())
        }
        viewModel.state.observe(viewLifecycleOwner) { render(it) }
    }

    private fun submit() {
        viewModel.login(binding.inputEmail.text.toString(), binding.inputPassword.text.toString())
    }

    private fun render(state: UiState<Unit>?) {
        val loading = state is UiState.Loading
        binding.progress.isVisible = loading
        binding.buttonLogin.isEnabled = !loading
        binding.textError.isVisible = state is UiState.Error
        when (state) {
            is UiState.Error -> binding.textError.setText(state.messageRes)
            is UiState.Success -> requireActivity().startFresh(MainActivity::class.java)
            else -> Unit
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

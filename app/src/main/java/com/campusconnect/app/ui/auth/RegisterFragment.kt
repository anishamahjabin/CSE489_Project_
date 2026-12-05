package com.campusconnect.app.ui.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.campusconnect.app.R
import com.campusconnect.app.databinding.FragmentRegisterBinding
import com.campusconnect.app.ui.MainActivity
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.clearErrorOnEdit
import com.campusconnect.app.util.startFresh

/** Registration form. Input text survives rotation automatically (views with ids save their state). */
class RegisterFragment : Fragment() {

    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!
    private val viewModel: RegisterViewModel by viewModels { RegisterViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentRegisterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.buttonRegister.setOnClickListener { submit() }
        binding.inputConfirmPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) { submit(); true } else false
        }
        listOf(
            binding.layoutName, binding.layoutStudentId, binding.layoutDepartment,
            binding.layoutEmail, binding.layoutPassword, binding.layoutConfirmPassword
        ).forEach { it.clearErrorOnEdit() }
        binding.buttonBackToLogin.setOnClickListener { findNavController().popBackStack() }

        viewModel.fieldErrors.observe(viewLifecycleOwner) { e ->
            val ctx = requireContext()
            binding.layoutName.error = e.name.toMessage(ctx)
            binding.layoutStudentId.error = e.studentId.toMessage(ctx)
            binding.layoutDepartment.error = e.department.toMessage(ctx)
            binding.layoutEmail.error = e.email.toMessage(ctx)
            binding.layoutPassword.error = e.password.toMessage(ctx)
            binding.layoutConfirmPassword.error = e.confirmPassword.toMessage(ctx)
        }
        viewModel.state.observe(viewLifecycleOwner) { render(it) }
    }

    private fun submit() {
        viewModel.register(
            RegisterViewModel.Form(
                name = binding.inputName.text.toString(),
                studentId = binding.inputStudentId.text.toString(),
                department = binding.inputDepartment.text.toString(),
                email = binding.inputEmail.text.toString(),
                password = binding.inputPassword.text.toString(),
                confirmPassword = binding.inputConfirmPassword.text.toString()
            )
        )
    }

    private fun render(state: UiState<Unit>?) {
        val loading = state is UiState.Loading
        binding.progress.isVisible = loading
        binding.buttonRegister.isEnabled = !loading
        binding.textError.isVisible = state is UiState.Error
        when (state) {
            is UiState.Error -> binding.textError.setText(state.messageRes)
            is UiState.Success -> {
                Toast.makeText(requireContext(), R.string.register_success, Toast.LENGTH_LONG).show()
                requireActivity().startFresh(MainActivity::class.java)
            }
            else -> Unit
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

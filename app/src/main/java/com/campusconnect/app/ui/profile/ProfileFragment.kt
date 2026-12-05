package com.campusconnect.app.ui.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.campusconnect.app.BuildConfig
import com.campusconnect.app.data.model.User
import com.campusconnect.app.databinding.FragmentProfileBinding
import com.campusconnect.app.ui.auth.AuthActivity
import com.campusconnect.app.ui.auth.toMessage
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showMessage
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.clearErrorOnEdit
import com.campusconnect.app.util.startFresh
import com.google.android.material.snackbar.Snackbar

/** Shows the signed-in student's profile, lets them edit name/department, and log out. */
class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ProfileViewModel by viewModels { ProfileViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.layoutName.clearErrorOnEdit()
        binding.layoutDepartment.clearErrorOnEdit()

        binding.buttonSave.setOnClickListener {
            viewModel.saveProfile(
                binding.inputName.text.toString(),
                binding.inputDepartment.text.toString()
            )
        }
        binding.buttonSampleData.setOnClickListener { viewModel.loadSampleData() }
        binding.buttonResend.setOnClickListener { viewModel.resendVerificationEmail() }
        binding.buttonIveVerified.setOnClickListener { viewModel.refreshVerificationStatus() }
        binding.buttonLogout.setOnClickListener {
            viewModel.logout()
            // Clear the back stack so "Back" cannot return to signed-in screens.
            requireActivity().startFresh(AuthActivity::class.java)
        }

        viewModel.profile.observe(viewLifecycleOwner) { state ->
            when (state) {
                is UiState.Loading -> {
                    binding.content.isVisible = false
                    binding.stateView.showLoading()
                }
                is UiState.Success -> {
                    binding.stateView.hide()
                    binding.content.isVisible = true
                    showProfile(state.data)
                }
                is UiState.Error -> {
                    binding.content.isVisible = false
                    binding.stateView.showMessage(state.messageRes) { viewModel.loadProfile() }
                }
                is UiState.Empty, null -> Unit // not used on this screen
            }
        }
        viewModel.emailVerified.observe(viewLifecycleOwner) { verified ->
            binding.cardVerify.isVisible = !verified
            binding.textVerified.isVisible = verified
        }
        viewModel.saving.observe(viewLifecycleOwner) { saving ->
            binding.progressSave.isVisible = saving
            binding.buttonSave.isEnabled = !saving
            binding.buttonSampleData.isEnabled = !saving
        }
        viewModel.nameError.observe(viewLifecycleOwner) {
            binding.layoutName.error = it.toMessage(requireContext())
        }
        viewModel.departmentError.observe(viewLifecycleOwner) {
            binding.layoutDepartment.error = it.toMessage(requireContext())
        }
        viewModel.message.observe(viewLifecycleOwner) { oneShot ->
            oneShot.getContentIfNotHandled()?.let { Snackbar.make(binding.root, it, Snackbar.LENGTH_LONG).show() }
        }
    }

    private fun showProfile(user: User) {
        binding.textHeaderName.text = user.name
        binding.inputStudentId.setText(user.studentId)
        binding.inputEmail.setText(user.email)
        // Demo helper: only in debug builds AND only for admins.
        binding.buttonSampleData.isVisible = BuildConfig.DEBUG && user.role == Constants.ROLE_ADMIN
        // Fill the editable fields only once; after rotation the views restore what the user typed.
        if (!viewModel.formFilled) {
            binding.inputName.setText(user.name)
            binding.inputDepartment.setText(user.department, false) // false = don't filter the list
            viewModel.formFilled = true
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

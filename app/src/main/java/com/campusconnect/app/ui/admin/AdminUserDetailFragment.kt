package com.campusconnect.app.ui.admin

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.admin.AdminRules
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.model.UserCounts
import com.campusconnect.app.data.repository.AdminRepository
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.databinding.FragmentAdminUserDetailBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.DateFormats
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import java.text.NumberFormat
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Admin: one account (private details are visible to admins only), how many listings it has
 * and how many reports are about it, and Suspend / Restore with a reason.
 * Never yourself and never another admin (the rules refuse it too).
 */
class AdminUserDetailFragment : Fragment() {

    private var _binding: FragmentAdminUserDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AdminUserDetailViewModel by viewModels { AdminUserDetailViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAdminUserDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        requireAdmin()
        binding.tileListings.textLabel.setText(R.string.admin_user_listings)
        binding.tileReports.textLabel.setText(R.string.admin_user_reports)

        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.content.isVisible = state is UiState.Success
            when (state) {
                is UiState.Success -> {
                    binding.stateView.hide()
                    show(state.data)
                }
                is UiState.Error -> binding.stateView.showError(state.messageRes) { viewModel.load() }
                else -> binding.stateView.showLoading()
            }
        }
        viewModel.working.observe(viewLifecycleOwner) { working ->
            binding.progressWorking.isVisible = working
            binding.buttonSuspend.isEnabled = !working
        }
        viewModel.message.observe(viewLifecycleOwner) { oneShot -> oneShot.getContentIfNotHandled()?.let { showSnackbar(it) } }
    }

    private fun show(detail: AdminUserDetailViewModel.Detail) {
        val user = detail.user
        binding.textName.text = user.name
        binding.textStatus.setText(
            when {
                user.suspended -> R.string.admin_user_suspended
                user.role == Constants.ROLE_ADMIN -> R.string.role_admin
                else -> R.string.role_student
            }
        )
        binding.textInfo.text = listOf(
            getString(R.string.admin_user_student_id, user.studentId),
            getString(R.string.admin_user_department, user.department),
            getString(R.string.admin_user_email, user.email),
            getString(R.string.admin_user_joined, DateFormats.fullDate(user.createdAt))
        ).joinToString("\n")
        val numbers = NumberFormat.getIntegerInstance()
        binding.tileListings.textValue.text = detail.counts?.listings?.let(numbers::format) ?: getString(R.string.admin_count_unknown)
        binding.tileReports.textValue.text = detail.counts?.reportsAgainst?.let(numbers::format) ?: getString(R.string.admin_count_unknown)

        val block = detail.block
        binding.textBlocked.isVisible = block != null
        binding.buttonSuspend.isVisible = block == null
        binding.textBlocked.setText(
            when (block) {
                AdminRules.SuspendBlock.SELF -> R.string.admin_cannot_suspend_self
                AdminRules.SuspendBlock.ADMIN, null -> R.string.admin_cannot_suspend_admin
            }
        )
        binding.buttonSuspend.setText(if (user.suspended) R.string.admin_restore_account else R.string.admin_suspend_account)
        binding.buttonSuspend.setOnClickListener {
            val suspend = !user.suspended
            confirmWithNote(
                title = if (suspend) R.string.admin_suspend_title else R.string.admin_restore_title,
                message = getString(if (suspend) R.string.admin_suspend_message else R.string.admin_restore_message, user.name),
                positive = if (suspend) R.string.admin_suspend_account else R.string.admin_restore_account,
                hint = R.string.hint_admin_reason,
                required = suspend
            ) { reason -> viewModel.setSuspended(suspend, reason) }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

class AdminUserDetailViewModel(
    handle: SavedStateHandle,
    private val admin: AdminRepository,
    private val users: UserRepository,
    private val auth: AuthRepository
) : ViewModel() {

    data class Detail(val user: User, val counts: UserCounts?, val block: AdminRules.SuspendBlock?)

    private val uid: String = handle[Router.ARG_USER_ID] ?: ""

    private val _state = MutableLiveData<UiState<Detail>>()
    val state: LiveData<UiState<Detail>> = _state
    private val _working = MutableLiveData(false)
    val working: LiveData<Boolean> = _working
    private val _message = MutableLiveData<OneShot<Int>>()
    val message: LiveData<OneShot<Int>> = _message

    init {
        load()
    }

    fun load() {
        if (_state.value !is UiState.Success) _state.value = UiState.Loading
        viewModelScope.launch {
            try {
                _state.value = coroutineScope {
                    val user = async { users.getUser(uid) }
                    val counts = async {
                        try {
                            admin.getUserCounts(uid)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null // counts are extra; the account itself still shows
                        }
                    }
                    val found = user.await()
                    if (found == null) {
                        UiState.Error(R.string.error_not_found)
                    } else {
                        UiState.Success(Detail(found, counts.await(), AdminRules.suspendBlock(auth.currentUserId.orEmpty(), found)))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = UiState.Error(ErrorMessages.forData(e))
            }
        }
    }

    fun setSuspended(suspended: Boolean, reason: String) {
        val user = (_state.value as? UiState.Success)?.data?.user ?: return
        if (_working.value == true) return
        _working.value = true
        viewModelScope.launch {
            try {
                admin.setSuspended(user, suspended, reason)
                ContentChanges.bump(ContentChanges.Topic.USERS)
                _message.value = OneShot(if (suspended) R.string.admin_user_suspended_done else R.string.admin_user_restored_done)
                load()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = OneShot(ErrorMessages.forData(e))
            } finally {
                _working.value = false
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                AdminUserDetailViewModel(createSavedStateHandle(), c.adminRepository, c.userRepository, c.authRepository)
            }
        }
    }
}

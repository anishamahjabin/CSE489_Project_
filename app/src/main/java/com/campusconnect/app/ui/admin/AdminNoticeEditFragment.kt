package com.campusconnect.app.ui.admin

import android.os.Bundle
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
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.data.model.NoticeDraft
import com.campusconnect.app.data.repository.AdminRepository
import com.campusconnect.app.data.repository.NoticeRepository
import com.campusconnect.app.databinding.FragmentAdminNoticeEditBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.ui.common.toMessage
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.FieldError
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import com.campusconnect.app.util.hideKeyboard
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/** Admin: write a new notice or edit one (title, category, text, pinned); Delete in the menu. */
class AdminNoticeEditFragment : Fragment() {

    private var _binding: FragmentAdminNoticeEditBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AdminNoticeEditViewModel by viewModels { AdminNoticeEditViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAdminNoticeEditBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        requireAdmin()
        if (viewModel.isEditing) {
            (activity as? AppCompatActivity)?.supportActionBar?.setTitle(R.string.title_admin_notice_edit)
            requireActivity().addMenuProvider(object : MenuProvider {
                override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) = menuInflater.inflate(R.menu.menu_admin_edit, menu)

                override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                    if (menuItem.itemId != R.id.action_delete) return false
                    confirmDelete()
                    return true
                }
            }, viewLifecycleOwner, Lifecycle.State.RESUMED)
        }
        binding.inputCategory.setAdapter(ArrayAdapter(requireContext(), R.layout.item_dropdown, Constants.NOTICE_CATEGORIES))
        binding.inputCategory.setOnItemClickListener { _, _, _, _ -> binding.layoutCategory.error = null }
        binding.inputTitle.setOnFocusChangeListener { _, _ -> binding.layoutTitle.error = null }
        binding.inputBody.setOnFocusChangeListener { _, _ -> binding.layoutBody.error = null }
        binding.buttonSave.setOnClickListener {
            it.hideKeyboard()
            viewModel.save(
                title = binding.inputTitle.text?.toString().orEmpty(),
                body = binding.inputBody.text?.toString().orEmpty(),
                category = binding.inputCategory.text?.toString(),
                pinned = binding.switchPinned.isChecked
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
            oneShot.getContentIfNotHandled()?.let { notice ->
                binding.inputTitle.setText(notice.title)
                binding.inputBody.setText(notice.body)
                binding.inputCategory.setText(notice.category, false)
                binding.switchPinned.isChecked = notice.pinned
            }
        }
        viewModel.errors.observe(viewLifecycleOwner) { errors ->
            binding.layoutTitle.error = errors[Field.TITLE].toMessage(requireContext())
            binding.layoutBody.error = errors[Field.BODY].toMessage(requireContext())
            binding.layoutCategory.error = errors[Field.CATEGORY].toMessage(requireContext())
        }
        viewModel.saving.observe(viewLifecycleOwner) { saving ->
            binding.progressWorking.isVisible = saving
            binding.buttonSave.isEnabled = !saving
        }
        viewModel.done.observe(viewLifecycleOwner) { oneShot ->
            oneShot.getContentIfNotHandled()?.let { message ->
                sendAdminMessage(getString(message))
                findNavController().navigateUp()
            }
        }
        viewModel.message.observe(viewLifecycleOwner) { oneShot -> oneShot.getContentIfNotHandled()?.let { showSnackbar(it) } }
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.admin_delete_notice_title)
            .setMessage(R.string.admin_delete_notice_message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ -> viewModel.delete() }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

class AdminNoticeEditViewModel(
    handle: SavedStateHandle,
    private val admin: AdminRepository,
    private val notices: NoticeRepository
) : ViewModel() {

    private val noticeId: String? = handle[Router.ARG_NOTICE_ID]
    val isEditing get() = noticeId != null
    private var original: Notice? = null

    private val _loadState = MutableLiveData<UiState<Unit>>()
    val loadState: LiveData<UiState<Unit>> = _loadState
    private val _prefill = MutableLiveData<OneShot<Notice>>()
    val prefill: LiveData<OneShot<Notice>> = _prefill
    private val _errors = MutableLiveData<Map<Field, FieldError>>(emptyMap())
    val errors: LiveData<Map<Field, FieldError>> = _errors
    private val _saving = MutableLiveData(false)
    val saving: LiveData<Boolean> = _saving
    private val _done = MutableLiveData<OneShot<Int>>()
    val done: LiveData<OneShot<Int>> = _done
    private val _message = MutableLiveData<OneShot<Int>>()
    val message: LiveData<OneShot<Int>> = _message

    init {
        load()
    }

    fun load() {
        val id = noticeId ?: run {
            _loadState.value = UiState.Success(Unit)
            return
        }
        _loadState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val notice = notices.getNotice(id)
                if (notice == null) {
                    _loadState.value = UiState.Error(R.string.error_not_found)
                } else {
                    original = notice
                    _prefill.value = OneShot(notice)
                    _loadState.value = UiState.Success(Unit)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _loadState.value = UiState.Error(ErrorMessages.forData(e))
            }
        }
    }

    fun save(title: String, body: String, category: String?, pinned: Boolean) {
        if (_saving.value == true) return
        val errors = AdminForms.noticeErrors(title, body, category)
        _errors.value = errors
        if (errors.isNotEmpty()) return
        run(R.string.admin_notice_saved) {
            admin.saveNotice(noticeId, NoticeDraft(title.trim(), body.trim(), category.orEmpty().trim(), pinned))
        }
    }

    fun delete() {
        val notice = original ?: return
        run(R.string.admin_notice_deleted) { admin.deleteNotice(notice) }
    }

    private fun run(doneMessage: Int, action: suspend () -> Unit) {
        _saving.value = true
        viewModelScope.launch {
            try {
                action()
                ContentChanges.bump(ContentChanges.Topic.NOTICES)
                _done.value = OneShot(doneMessage)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = OneShot(ErrorMessages.forData(e))
            } finally {
                _saving.value = false
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                AdminNoticeEditViewModel(createSavedStateHandle(), c.adminRepository, c.noticeRepository)
            }
        }
    }
}

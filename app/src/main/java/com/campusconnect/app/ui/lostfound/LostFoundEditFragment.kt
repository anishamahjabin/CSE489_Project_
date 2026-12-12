package com.campusconnect.app.ui.lostfound

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.campusconnect.app.R
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.databinding.FragmentLostFoundEditBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.PhotoEditAdapter
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.selectedValue
import com.campusconnect.app.ui.common.setSingleChoices
import com.campusconnect.app.ui.common.setup
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.ui.common.toMessage
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.DateFormats
import com.campusconnect.app.util.UiState
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.MaterialDatePicker
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Create or edit a Lost & Found post: type, title, description, category, place, date, photos. */
class LostFoundEditFragment : Fragment() {

    private var _binding: FragmentLostFoundEditBinding? = null
    private val binding get() = _binding!!
    private val viewModel: LostFoundEditViewModel by viewModels { LostFoundEditViewModel.Factory }

    // System Photo Picker: no storage permission needed. Persist read access so the picked
    // photos can still be read if Android restarts the app before Save.
    private val pickPhotos = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(com.campusconnect.app.util.image.ImageLimits.MAX_PHOTOS)
    ) { uris -> onPicked(uris) }
    private val pickOnePhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        onPicked(listOfNotNull(uri))
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLostFoundEditBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        if (viewModel.isEditing) (activity as? AppCompatActivity)?.supportActionBar?.setTitle(R.string.title_lost_found_edit)

        binding.verifyBanner.setup(this, viewModel.emailVerification) { canPost -> binding.buttonSave.isEnabled = canPost }

        // Type (create only)
        binding.textTypeLabel.isVisible = !viewModel.isEditing
        binding.toggleType.isVisible = !viewModel.isEditing
        binding.toggleType.check(if (viewModel.type == LostFoundPost.TYPE_FOUND) R.id.buttonFound else R.id.buttonLost)
        binding.toggleType.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            viewModel.setType(if (checkedId == R.id.buttonFound) LostFoundPost.TYPE_FOUND else LostFoundPost.TYPE_LOST)
            updateTypeDependentViews()
        }
        updateTypeDependentViews()

        // Category chips
        binding.chipsCategory.setSingleChoices(Constants.LOST_FOUND_CATEGORIES, viewModel.category, allLabel = null) {
            viewModel.setCategory(it)
        }

        // Location dropdown
        binding.inputLocation.setAdapter(ArrayAdapter(requireContext(), R.layout.item_dropdown, Constants.CAMPUS_LOCATIONS))
        viewModel.location?.let { binding.inputLocation.setText(it, false) }
        binding.inputLocation.setOnItemClickListener { _, _, position, _ ->
            viewModel.setLocation(Constants.CAMPUS_LOCATIONS[position])
        }

        // Date
        showDate()
        binding.inputDate.setOnClickListener { pickDate() }
        binding.layoutDate.setEndIconOnClickListener { pickDate() }

        // Photos
        val photoAdapter = PhotoEditAdapter(onAdd = ::launchPicker, onRemove = { viewModel.removePhoto(it) })
        binding.recyclerPhotos.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.recyclerPhotos.adapter = photoAdapter

        // Clear an error as soon as the field is edited.
        binding.inputTitle.doAfterTextChanged { viewModel.clearError(LostFoundEditViewModel.Field.TITLE) }
        binding.inputDescription.doAfterTextChanged { viewModel.clearError(LostFoundEditViewModel.Field.DESCRIPTION) }
        binding.inputProof.doAfterTextChanged { viewModel.clearError(LostFoundEditViewModel.Field.PROOF) }

        binding.buttonSave.setText(if (viewModel.isEditing) R.string.action_save_changes else R.string.action_post)
        binding.buttonSave.setOnClickListener {
            viewModel.save(
                binding.inputTitle.text?.toString().orEmpty(),
                binding.inputDescription.text?.toString().orEmpty(),
                binding.inputProof.text?.toString().orEmpty()
            )
        }

        viewModel.loadState.observe(viewLifecycleOwner) { state ->
            binding.content.isVisible = state is UiState.Success
            when (state) {
                is UiState.Loading -> binding.stateView.showLoading()
                is UiState.Success -> binding.stateView.hide()
                is UiState.Error -> binding.stateView.showError(state.messageRes) { viewModel.load() }
                is UiState.Empty, null -> Unit
            }
        }
        viewModel.prefill.observe(viewLifecycleOwner) { event ->
            val post = event.getContentIfNotHandled() ?: return@observe
            binding.inputTitle.setText(post.title)
            binding.inputDescription.setText(post.description)
            binding.inputProof.setText(post.proofQuestion)
            binding.chipsCategory.setSingleChoices(Constants.LOST_FOUND_CATEGORIES, viewModel.category, allLabel = null) {
                viewModel.setCategory(it)
            }
            binding.inputLocation.setText(post.locationName, false)
            showDate()
            updateTypeDependentViews()
        }
        viewModel.photos.observe(viewLifecycleOwner) { photos ->
            photoAdapter.submit(photos, canAdd = viewModel.photoSlotsLeft > 0)
        }
        viewModel.errors.observe(viewLifecycleOwner) { errors -> showErrors(errors) }
        viewModel.saving.observe(viewLifecycleOwner) { saving ->
            binding.progressSave.isVisible = saving
            binding.buttonSave.isEnabled = !saving && !viewModel.emailVerification.mustVerify
            binding.formFields.isEnabled = !saving
        }
        viewModel.message.observe(viewLifecycleOwner) { event ->
            event.getContentIfNotHandled()?.let { showSnackbar(it) }
        }
        viewModel.saved.observe(viewLifecycleOwner) { event ->
            val saved = event.getContentIfNotHandled() ?: return@observe
            onSaved(saved)
        }
    }

    private fun updateTypeDependentViews() {
        val found = viewModel.type == LostFoundPost.TYPE_FOUND
        binding.layoutProof.isVisible = found
        binding.layoutDate.hint = getString(if (found) R.string.hint_date_found else R.string.hint_date_lost)
        binding.layoutTitle.helperText = getString(if (found) R.string.helper_title_found else R.string.helper_title_lost)
    }

    private fun showDate() {
        binding.inputDate.setText(DateFormats.mediumDate(viewModel.date))
    }

    private fun pickDate() {
        if (childFragmentManager.findFragmentByTag(TAG_DATE) != null) return
        // The date picker works in UTC midnight milliseconds.
        val selection = viewModel.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(binding.layoutDate.hint)
            .setSelection(selection)
            .setCalendarConstraints(CalendarConstraints.Builder().setValidator(DateValidatorPointBackward.now()).build())
            .build()
        picker.addOnPositiveButtonClickListener { millis ->
            viewModel.setDate(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
            showDate()
        }
        picker.show(childFragmentManager, TAG_DATE)
    }

    private fun launchPicker() {
        val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        if (viewModel.photoSlotsLeft > 1) pickPhotos.launch(request) else pickOnePhoto.launch(request)
    }

    private fun onPicked(uris: List<Uri>) {
        val resolver = requireContext().contentResolver
        uris.forEach { uri ->
            runCatching { resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        viewModel.addPhotos(uris)
    }

    private fun showErrors(errors: Map<LostFoundEditViewModel.Field, com.campusconnect.app.util.FieldError>) {
        val context = requireContext()
        binding.layoutTitle.error = errors[LostFoundEditViewModel.Field.TITLE].toMessage(context)
        binding.layoutDescription.error = errors[LostFoundEditViewModel.Field.DESCRIPTION].toMessage(context)
        binding.layoutLocation.error = errors[LostFoundEditViewModel.Field.LOCATION].toMessage(context)
        binding.layoutDate.error = errors[LostFoundEditViewModel.Field.DATE].toMessage(context)
        binding.layoutProof.error = errors[LostFoundEditViewModel.Field.PROOF].toMessage(context)
        val categoryError = errors[LostFoundEditViewModel.Field.CATEGORY]
        binding.textCategoryError.isVisible = categoryError != null
        binding.textCategoryError.text = if (categoryError != null) getString(R.string.error_choose_category) else null
        // Scroll to and announce the first problem.
        val first = listOf(
            binding.layoutTitle to LostFoundEditViewModel.Field.TITLE,
            binding.layoutDescription to LostFoundEditViewModel.Field.DESCRIPTION,
            binding.textCategoryLabel to LostFoundEditViewModel.Field.CATEGORY,
            binding.layoutLocation to LostFoundEditViewModel.Field.LOCATION,
            binding.layoutDate to LostFoundEditViewModel.Field.DATE,
            binding.layoutProof to LostFoundEditViewModel.Field.PROOF
        ).firstOrNull { it.second in errors }?.first ?: return
        binding.scroll.post { binding.scroll.smoothScrollTo(0, first.top) }
        first.requestFocus()
    }

    private fun onSaved(saved: LostFoundEditViewModel.Saved) {
        if (saved.offline) Toast.makeText(requireContext(), R.string.saved_offline_upload_later, Toast.LENGTH_LONG).show()
        if (viewModel.isEditing) {
            findNavController().navigateUp()
        } else {
            // Replace the form with the new post's detail screen.
            val options = NavOptions.Builder().setPopUpTo(R.id.lostFoundEditFragment, inclusive = true).build()
            findNavController().navigate(R.id.lostFoundDetailFragment,
                Bundle().apply { putString(Router.ARG_POST_ID, saved.postId) }, options)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recyclerPhotos.adapter = null
        _binding = null
    }

    private companion object {
        const val TAG_DATE = "date"
    }
}

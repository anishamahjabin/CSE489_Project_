package com.campusconnect.app.ui.market

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.databinding.FragmentListingEditBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.PhotoEditAdapter
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.setSingleChoices
import com.campusconnect.app.ui.common.setup
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.ui.common.toMessage
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.FieldError
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.image.ImageLimits
import com.google.android.material.chip.Chip
import com.campusconnect.app.ui.market.ListingEditViewModel.Field
import java.util.Locale

/** Create or edit a listing: details, price, condition, category, meetup spots, photos, then a preview. */
class ListingEditFragment : Fragment() {

    private var _binding: FragmentListingEditBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ListingEditViewModel by viewModels { ListingEditViewModel.Factory }

    // System Photo Picker: no storage permission needed (see LostFoundEditFragment).
    private val pickPhotos = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(ImageLimits.MAX_PHOTOS)
    ) { uris -> onPicked(uris) }
    private val pickOnePhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        onPicked(listOfNotNull(uri))
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentListingEditBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        if (viewModel.isEditing) (activity as? AppCompatActivity)?.supportActionBar?.setTitle(R.string.title_listing_edit)

        binding.verifyBanner.setup(this, viewModel.emailVerification) { canPost -> binding.buttonPreview.isEnabled = canPost }
        ListingPreviewSheet.listen(this) { viewModel.save(title(), description(), price()) }

        bindChoices()
        binding.switchNegotiable.setOnCheckedChangeListener { _, checked -> viewModel.setNegotiable(checked) }

        val photoAdapter = PhotoEditAdapter(onAdd = ::launchPicker, onRemove = { viewModel.removePhoto(it) })
        binding.recyclerPhotos.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.recyclerPhotos.adapter = photoAdapter

        binding.inputTitle.doAfterTextChanged { viewModel.clearError(Field.TITLE) }
        binding.inputDescription.doAfterTextChanged { viewModel.clearError(Field.DESCRIPTION) }
        binding.inputPrice.doAfterTextChanged { viewModel.clearError(Field.PRICE) }
        binding.buttonPreview.setOnClickListener { viewModel.showPreview(title(), description(), price()) }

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
            val listing = event.getContentIfNotHandled() ?: return@observe
            binding.inputTitle.setText(listing.title)
            binding.inputDescription.setText(listing.description)
            // Plain ASCII digits: the field (and PostValidators.price) take digits 0-9 only.
            binding.inputPrice.setText(String.format(Locale.ROOT, "%d", listing.priceBdt))
            bindChoices()
        }
        viewModel.photos.observe(viewLifecycleOwner) { photos ->
            photoAdapter.submit(photos, canAdd = viewModel.photoSlotsLeft > 0)
        }
        viewModel.errors.observe(viewLifecycleOwner) { showErrors(it) }
        viewModel.preview.observe(viewLifecycleOwner) { event ->
            event.getContentIfNotHandled()?.let { ListingPreviewSheet.show(this, it, viewModel.isEditing) }
        }
        viewModel.saving.observe(viewLifecycleOwner) { saving ->
            binding.progressSave.isVisible = saving
            binding.buttonPreview.isEnabled = !saving && !viewModel.emailVerification.mustVerify
        }
        viewModel.message.observe(viewLifecycleOwner) { event ->
            event.getContentIfNotHandled()?.let { showSnackbar(it) }
        }
        viewModel.saved.observe(viewLifecycleOwner) { event ->
            event.getContentIfNotHandled()?.let { onSaved(it) }
        }
    }

    private fun title() = binding.inputTitle.text?.toString().orEmpty()
    private fun description() = binding.inputDescription.text?.toString().orEmpty()
    private fun price() = binding.inputPrice.text?.toString().orEmpty()

    /** Condition, category and meetup chips and the switch, from the ViewModel's current values. */
    private fun bindChoices() {
        val context = requireContext()
        binding.chipsCondition.setSingleChoices(
            Listing.CONDITIONS, viewModel.condition, allLabel = null,
            labelFor = { MarketUi.conditionLabel(context, it) }
        ) { viewModel.setCondition(it) }
        binding.chipsCategory.setSingleChoices(Constants.LISTING_CATEGORIES, viewModel.category, allLabel = null) {
            viewModel.setCategory(it)
        }
        binding.chipsMeetup.removeAllViews()
        Constants.CAMPUS_LOCATIONS.forEach { spot ->
            val chip = layoutInflater.inflate(R.layout.item_filter_chip, binding.chipsMeetup, false) as Chip
            chip.id = View.generateViewId()
            chip.text = spot
            chip.isChecked = spot in viewModel.meetupSpots
            chip.setOnCheckedChangeListener { _, checked -> viewModel.setMeetupSpot(spot, checked) }
            binding.chipsMeetup.addView(chip)
        }
        binding.switchNegotiable.isChecked = viewModel.negotiable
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

    private fun showErrors(errors: Map<Field, FieldError>) {
        val context = requireContext()
        binding.layoutTitle.error = errors[Field.TITLE].toMessage(context)
        binding.layoutDescription.error = errors[Field.DESCRIPTION].toMessage(context)
        binding.layoutPrice.error = errors[Field.PRICE].toMessage(context)
        showChoiceError(binding.textConditionError, Field.CONDITION in errors, R.string.error_choose_condition)
        showChoiceError(binding.textCategoryError, Field.CATEGORY in errors, R.string.error_choose_category)
        showChoiceError(binding.textMeetupError, Field.MEETUP in errors, R.string.error_choose_meetup)
        // Scroll to and focus the first problem.
        val first = listOf(
            binding.layoutTitle to Field.TITLE,
            binding.layoutDescription to Field.DESCRIPTION,
            binding.layoutPrice to Field.PRICE,
            binding.textConditionLabel to Field.CONDITION,
            binding.textCategoryLabel to Field.CATEGORY,
            binding.textMeetupLabel to Field.MEETUP
        ).firstOrNull { it.second in errors }?.first ?: return
        binding.scroll.post { binding.scroll.smoothScrollTo(0, first.top) }
        first.requestFocus()
    }

    private fun showChoiceError(view: android.widget.TextView, show: Boolean, message: Int) {
        view.isVisible = show
        view.text = if (show) getString(message) else null
    }

    private fun onSaved(saved: ListingEditViewModel.Saved) {
        if (saved.offline) Toast.makeText(requireContext(), R.string.saved_offline_upload_later, Toast.LENGTH_LONG).show()
        if (viewModel.isEditing) {
            findNavController().navigateUp()
        } else {
            // Replace the form with the new listing's detail screen.
            val options = NavOptions.Builder().setPopUpTo(R.id.listingEditFragment, inclusive = true).build()
            findNavController().navigate(R.id.listingDetailFragment,
                Bundle().apply { putString(Router.ARG_LISTING_ID, saved.listingId) }, options)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recyclerPhotos.adapter = null
        _binding = null
    }
}

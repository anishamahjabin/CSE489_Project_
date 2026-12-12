package com.campusconnect.app.ui.market

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResult
import androidx.fragment.app.viewModels
import com.campusconnect.app.R
import com.campusconnect.app.data.model.ListingDraft
import com.campusconnect.app.databinding.SheetListingPreviewBinding
import com.campusconnect.app.ui.common.ImageLoader
import com.campusconnect.app.ui.common.PhotoItem
import com.campusconnect.app.util.PriceFormat
import com.campusconnect.app.ui.common.expandOnOpen
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

/**
 * The preview before posting: the grid card exactly as buyers will see it, plus category,
 * meetup spots and the start of the description. "Post" sends a result to the form, which
 * validates once more and saves. The draft travels in the arguments (survives process death);
 * the cover photo comes from the form's ViewModel.
 */
class ListingPreviewSheet : BottomSheetDialogFragment() {

    private var _binding: SheetListingPreviewBinding? = null
    private val binding get() = _binding!!
    private val formViewModel: ListingEditViewModel by viewModels(
        ownerProducer = { requireParentFragment() },
        factoryProducer = { ListingEditViewModel.Factory }
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = SheetListingPreviewBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        expandOnOpen()
        ViewCompat.setAccessibilityHeading(binding.textSheetTitle, true)
        val args = requireArguments()
        val context = requireContext()
        val title = args.getString(ARG_TITLE).orEmpty()

        with(binding.card) {
            textPrice.text = PriceFormat.format(args.getLong(ARG_PRICE))
            textTitle.text = title
            textCondition.text = MarketUi.conditionLabel(context, args.getString(ARG_CONDITION).orEmpty())
            textStatus.isVisible = false
            buttonFavorite.isVisible = false
            card.isClickable = false
            card.contentDescription = listOf(title, textPrice.text, textCondition.text).joinToString(", ")
        }
        formViewModel.photos.observe(viewLifecycleOwner) { photos ->
            when (val cover = photos.firstOrNull()) {
                is PhotoItem.Saved -> ImageLoader.loadBase64(binding.card.imageThumb, "edit/${cover.index}", cover.base64, R.drawable.placeholder_photo)
                is PhotoItem.Picked -> ImageLoader.loadUri(binding.card.imageThumb, context.contentResolver, cover.uri, R.drawable.placeholder_photo)
                null -> binding.card.imageThumb.setImageResource(R.drawable.placeholder_photo)
            }
        }
        binding.textCategory.text = args.getString(ARG_CATEGORY)
        binding.textNegotiable.isVisible = args.getBoolean(ARG_NEGOTIABLE)
        binding.textMeetup.text = args.getStringArrayList(ARG_MEETUP).orEmpty().joinToString(", ")
        binding.textMeetup.contentDescription = getString(R.string.cd_meetup_spots, binding.textMeetup.text)
        binding.textDescription.text = args.getString(ARG_DESCRIPTION)

        binding.buttonPost.setText(if (args.getBoolean(ARG_EDITING)) R.string.action_save_changes else R.string.action_post)
        binding.buttonPost.setOnClickListener {
            setFragmentResult(REQUEST_KEY, Bundle.EMPTY)
            dismiss()
        }
        binding.buttonKeepEditing.setOnClickListener { dismiss() }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val TAG = "listingPreview"
        private const val REQUEST_KEY = "listing_preview"
        private const val ARG_TITLE = "title"
        private const val ARG_DESCRIPTION = "description"
        private const val ARG_PRICE = "price"
        private const val ARG_NEGOTIABLE = "negotiable"
        private const val ARG_CONDITION = "condition"
        private const val ARG_CATEGORY = "category"
        private const val ARG_MEETUP = "meetup"
        private const val ARG_EDITING = "editing"

        fun show(host: Fragment, draft: ListingDraft, editing: Boolean) {
            if (host.childFragmentManager.findFragmentByTag(TAG) != null) return
            ListingPreviewSheet().apply {
                arguments = bundleOf(
                    ARG_TITLE to draft.title, ARG_DESCRIPTION to draft.description, ARG_PRICE to draft.priceBdt,
                    ARG_NEGOTIABLE to draft.negotiable, ARG_CONDITION to draft.condition, ARG_CATEGORY to draft.category,
                    ARG_MEETUP to ArrayList(draft.meetupSpots), ARG_EDITING to editing
                )
            }.show(host.childFragmentManager, TAG)
        }

        /** Call from the form's onViewCreated: [onConfirm] runs when "Post" is tapped. */
        fun listen(host: Fragment, onConfirm: () -> Unit) {
            host.childFragmentManager.setFragmentResultListener(REQUEST_KEY, host.viewLifecycleOwner) { _, _ -> onConfirm() }
        }
    }
}

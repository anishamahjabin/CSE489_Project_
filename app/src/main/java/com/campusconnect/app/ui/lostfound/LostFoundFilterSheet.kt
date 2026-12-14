package com.campusconnect.app.ui.lostfound

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResult
import com.campusconnect.app.R
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.data.model.LostFoundSearchFilter
import com.campusconnect.app.databinding.SheetLostFoundFilterBinding
import com.campusconnect.app.ui.common.expandOnOpen
import com.campusconnect.app.ui.common.setSingleChoices
import com.campusconnect.app.util.Constants
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

/**
 * Lost & Found filters (category and place, plus Lost / Found / Any in Search), used by the
 * Lost & Found tab and by Search. The choices apply only with "Show results". In-progress
 * choices survive rotation (onSaveInstanceState).
 */
class LostFoundFilterSheet : BottomSheetDialogFragment() {

    private var _binding: SheetLostFoundFilterBinding? = null
    private val binding get() = _binding!!

    /** The filter as currently chosen on the sheet. */
    private lateinit var draft: LostFoundSearchFilter
    private var showType = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        draft = fromBundle(savedInstanceState?.getBundle(KEY_DRAFT) ?: arguments)
        showType = arguments?.getBoolean(ARG_SHOW_TYPE) ?: false
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = SheetLostFoundFilterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        expandOnOpen()
        ViewCompat.setAccessibilityHeading(binding.textSheetTitle, true)
        binding.typeBlock.isVisible = showType
        bindChoices()
        binding.buttonClear.setOnClickListener {
            // The tab's type is not a filter here (it is not shown), so only Search clears it.
            draft = LostFoundSearchFilter(type = if (showType) null else draft.type)
            bindChoices()
        }
        binding.buttonApply.setOnClickListener {
            setFragmentResult(REQUEST_KEY, toBundle(draft))
            dismiss()
        }
    }

    /** Shows [draft] on the chips. */
    private fun bindChoices() {
        val context = requireContext()
        binding.chipsType.setSingleChoices(
            listOf(LostFoundPost.TYPE_LOST, LostFoundPost.TYPE_FOUND), draft.type, getString(R.string.filter_any),
            labelFor = { LostFoundUi.typeLabel(context, it) }
        ) { draft = draft.copy(type = it) }
        binding.chipsCategory.setSingleChoices(Constants.LOST_FOUND_CATEGORIES, draft.category, getString(R.string.filter_any)) {
            draft = draft.copy(category = it)
        }
        binding.chipsLocation.setSingleChoices(Constants.CAMPUS_LOCATIONS, draft.locationName, getString(R.string.lf_any_location)) {
            draft = draft.copy(locationName = it)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBundle(KEY_DRAFT, toBundle(draft))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val TAG = "lostFoundFilter"
        private const val REQUEST_KEY = "lost_found_filter"
        private const val KEY_DRAFT = "draft"
        private const val ARG_SHOW_TYPE = "showType"
        private const val KEY_TYPE = "type"
        private const val KEY_CATEGORY = "category"
        private const val KEY_LOCATION = "location"

        /** Opens the sheet on [current]. [showType] adds the Lost / Found / Any row (Search). */
        fun show(host: Fragment, current: LostFoundSearchFilter, showType: Boolean) {
            if (host.childFragmentManager.findFragmentByTag(TAG) != null) return
            LostFoundFilterSheet().apply {
                arguments = toBundle(current).apply { putBoolean(ARG_SHOW_TYPE, showType) }
            }.show(host.childFragmentManager, TAG)
        }

        /** Call from the host's onViewCreated: [onApply] receives the chosen filter. */
        fun listen(host: Fragment, onApply: (LostFoundSearchFilter) -> Unit) {
            host.childFragmentManager.setFragmentResultListener(REQUEST_KEY, host.viewLifecycleOwner) { _, result ->
                onApply(fromBundle(result))
            }
        }

        private fun toBundle(filter: LostFoundSearchFilter) = bundleOf(
            KEY_TYPE to filter.type,
            KEY_CATEGORY to filter.category,
            KEY_LOCATION to filter.locationName
        )

        private fun fromBundle(bundle: Bundle?) = LostFoundSearchFilter(
            type = bundle?.getString(KEY_TYPE),
            category = bundle?.getString(KEY_CATEGORY),
            locationName = bundle?.getString(KEY_LOCATION)
        )
    }
}

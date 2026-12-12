package com.campusconnect.app.ui.market

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResult
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.ListingFilter
import com.campusconnect.app.databinding.SheetMarketFilterBinding
import com.campusconnect.app.ui.common.setSingleChoices
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.PriceFormat
import com.campusconnect.app.ui.common.expandOnOpen
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

/**
 * Marketplace filters (category, price range, condition, availability), used by the Market tab
 * and by Search. The choices are applied only with "Show results"; the sort order is kept.
 * The sheet keeps its in-progress choices across rotation (onSaveInstanceState).
 */
class MarketFilterSheet : BottomSheetDialogFragment() {

    private var _binding: SheetMarketFilterBinding? = null
    private val binding get() = _binding!!

    /** The filter as currently chosen on the sheet. */
    private lateinit var draft: ListingFilter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        draft = MarketUi.fromBundle(savedInstanceState?.getBundle(KEY_DRAFT) ?: arguments)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = SheetMarketFilterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        expandOnOpen()
        ViewCompat.setAccessibilityHeading(binding.textSheetTitle, true)
        bindChoices()
        binding.sliderPrice.addOnChangeListener { slider, _, _ ->
            val (low, high) = slider.values.let { it[0].toLong() to it[1].toLong() }
            draft = draft.copy(
                minPrice = low.takeIf { it > 0 },
                maxPrice = high.takeIf { it < SLIDER_MAX }
            )
            showPriceLabel()
        }
        binding.sliderPrice.setLabelFormatter { value -> PriceFormat.format(value.toLong()) }
        binding.switchUnavailable.setOnCheckedChangeListener { _, checked ->
            draft = draft.copy(includeUnavailable = checked)
        }
        binding.buttonClear.setOnClickListener {
            draft = draft.cleared()
            bindChoices()
        }
        binding.buttonApply.setOnClickListener {
            setFragmentResult(REQUEST_KEY, MarketUi.toBundle(draft))
            dismiss()
        }
    }

    /** Shows [draft] on the chips, slider and switch. */
    private fun bindChoices() {
        val context = requireContext()
        binding.chipsCategory.setSingleChoices(Constants.LISTING_CATEGORIES, draft.category, getString(R.string.filter_any)) {
            draft = draft.copy(category = it)
        }
        binding.chipsCondition.setSingleChoices(
            Listing.CONDITIONS, draft.condition, getString(R.string.filter_any),
            labelFor = { MarketUi.conditionLabel(context, it) }
        ) { draft = draft.copy(condition = it) }
        val low = (draft.minPrice ?: 0L).coerceIn(0L, SLIDER_MAX).toFloat()
        val high = (draft.maxPrice ?: SLIDER_MAX).coerceIn(0L, SLIDER_MAX).toFloat()
        binding.sliderPrice.values = listOf(low.roundToStep(), high.roundToStep())
        binding.switchUnavailable.isChecked = draft.includeUnavailable
        showPriceLabel()
    }

    private fun showPriceLabel() {
        binding.textPriceRange.text = priceLabel(requireContext(), draft)
    }

    /** Slider values must sit on a step (500). */
    private fun Float.roundToStep(): Float = (Math.round(this / STEP) * STEP).coerceIn(0f, SLIDER_MAX.toFloat())

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBundle(KEY_DRAFT, MarketUi.toBundle(draft))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val TAG = "marketFilter"
        private const val REQUEST_KEY = "market_filter"
        private const val KEY_DRAFT = "draft"
        /** The slider's top end; at the end it means "no upper limit". */
        const val SLIDER_MAX = 50_000L
        private const val STEP = 500f

        fun show(host: Fragment, current: ListingFilter) {
            if (host.childFragmentManager.findFragmentByTag(TAG) != null) return
            MarketFilterSheet().apply { arguments = MarketUi.toBundle(current) }.show(host.childFragmentManager, TAG)
        }

        /** Call from the host's onViewCreated: [onApply] receives the chosen filter. */
        fun listen(host: Fragment, onApply: (ListingFilter) -> Unit) {
            host.childFragmentManager.setFragmentResultListener(REQUEST_KEY, host.viewLifecycleOwner) { _, result ->
                onApply(MarketUi.fromBundle(result))
            }
        }

        /** "Any price", "৳500 – ৳5,000", "From ৳500" or "Up to ৳5,000". */
        fun priceLabel(context: android.content.Context, filter: ListingFilter): String =
            PriceFormat.range(
                filter.minPrice, filter.maxPrice,
                from = context.getString(R.string.price_from), upTo = context.getString(R.string.price_up_to)
            ) ?: context.getString(R.string.price_any)
    }
}

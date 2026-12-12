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
import com.campusconnect.app.R
import com.campusconnect.app.databinding.SheetRateSellerBinding
import com.campusconnect.app.ui.common.toMessage
import com.campusconnect.app.util.PostValidators
import com.campusconnect.app.util.Ratings
import com.campusconnect.app.util.clearErrorOnEdit
import com.campusconnect.app.ui.common.expandOnOpen
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

/**
 * After buying, the buyer rates the seller once: 1–5 stars and an optional comment.
 * The result goes back to the listing screen, whose ViewModel saves it.
 */
class RateSellerSheet : BottomSheetDialogFragment() {

    private var _binding: SheetRateSellerBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = SheetRateSellerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        expandOnOpen()
        ViewCompat.setAccessibilityHeading(binding.textSheetTitle, true)
        binding.textSubtitle.text = getString(R.string.rate_subtitle, requireArguments().getString(ARG_SELLER).orEmpty())
        binding.layoutComment.clearErrorOnEdit()
        binding.ratingBar.setOnRatingBarChangeListener { _, rating, _ ->
            if (rating >= Ratings.MIN_STARS) binding.textStarsError.isVisible = false
        }
        binding.buttonSend.setOnClickListener {
            val stars = binding.ratingBar.rating.toInt()
            val comment = binding.inputComment.text?.toString().orEmpty()
            val starsOk = Ratings.isValidStars(stars)
            binding.textStarsError.isVisible = !starsOk
            val commentError = PostValidators.ratingComment(comment)
            binding.layoutComment.error = commentError.toMessage(requireContext())
            if (!starsOk || commentError != null) return@setOnClickListener
            setFragmentResult(REQUEST_KEY, bundleOf(RESULT_STARS to stars, RESULT_COMMENT to comment.trim()))
            dismiss()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val TAG = "rateSeller"
        private const val ARG_SELLER = "seller"
        private const val REQUEST_KEY = "rate_seller"
        private const val RESULT_STARS = "stars"
        private const val RESULT_COMMENT = "comment"

        fun show(host: Fragment, sellerName: String) {
            if (host.childFragmentManager.findFragmentByTag(TAG) != null) return
            RateSellerSheet().apply { arguments = bundleOf(ARG_SELLER to sellerName) }.show(host.childFragmentManager, TAG)
        }

        /** Call from the host's onViewCreated: [onRated] receives the validated stars and comment. */
        fun listen(host: Fragment, onRated: (stars: Int, comment: String) -> Unit) {
            host.childFragmentManager.setFragmentResultListener(REQUEST_KEY, host.viewLifecycleOwner) { _, result ->
                onRated(result.getInt(RESULT_STARS), result.getString(RESULT_COMMENT).orEmpty())
            }
        }
    }
}

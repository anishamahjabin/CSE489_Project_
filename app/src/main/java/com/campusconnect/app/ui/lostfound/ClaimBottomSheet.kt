package com.campusconnect.app.ui.lostfound

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResult
import com.campusconnect.app.databinding.SheetClaimBinding
import com.campusconnect.app.ui.common.toMessage
import com.campusconnect.app.util.PostValidators
import com.campusconnect.app.util.clearErrorOnEdit
import com.campusconnect.app.ui.common.expandOnOpen
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

/**
 * "This is mine": shows the finder's proof question and asks for an answer.
 * The answer goes back to the detail screen, whose ViewModel sends the claim.
 */
class ClaimBottomSheet : BottomSheetDialogFragment() {

    private var _binding: SheetClaimBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = SheetClaimBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        expandOnOpen()
        binding.textQuestion.text = requireArguments().getString(ARG_QUESTION).orEmpty()
        binding.layoutAnswer.clearErrorOnEdit()
        binding.buttonSend.setOnClickListener {
            val answer = binding.inputAnswer.text?.toString().orEmpty()
            val error = PostValidators.claimAnswer(answer)
            if (error != null) {
                binding.layoutAnswer.error = error.toMessage(requireContext())
                return@setOnClickListener
            }
            setFragmentResult(REQUEST_KEY, bundleOf(RESULT_ANSWER to answer.trim()))
            dismiss()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val TAG = "claim"
        private const val ARG_QUESTION = "question"
        private const val REQUEST_KEY = "claim_answer"
        private const val RESULT_ANSWER = "answer"

        fun show(host: Fragment, proofQuestion: String) {
            if (host.childFragmentManager.findFragmentByTag(TAG) != null) return
            ClaimBottomSheet().apply { arguments = bundleOf(ARG_QUESTION to proofQuestion) }
                .show(host.childFragmentManager, TAG)
        }

        /** Call from the host's onViewCreated: [onAnswer] receives the validated answer. */
        fun listenForAnswer(host: Fragment, onAnswer: (String) -> Unit) {
            host.childFragmentManager.setFragmentResultListener(REQUEST_KEY, host.viewLifecycleOwner) { _, result ->
                onAnswer(result.getString(RESULT_ANSWER).orEmpty())
            }
        }
    }
}

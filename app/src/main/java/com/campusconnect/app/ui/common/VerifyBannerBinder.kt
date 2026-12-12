package com.campusconnect.app.ui.common

import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.campusconnect.app.R
import com.campusconnect.app.databinding.ViewVerifyBannerBinding
import com.campusconnect.app.util.ErrorMessages
import kotlinx.coroutines.launch

/**
 * Shows the "Verify your email to post" banner while [verification] blocks posting.
 * [onCanPostChanged] is called with the current answer and again after a successful re-check.
 */
fun ViewVerifyBannerBinding.setup(fragment: Fragment, verification: EmailVerification, onCanPostChanged: (Boolean) -> Unit) {
    fun render() {
        root.isVisible = verification.mustVerify
        onCanPostChanged(!verification.mustVerify)
    }
    render()
    buttonSendLink.setOnClickListener {
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            try {
                verification.sendLink()
                fragment.showSnackbar(R.string.verify_email_sent)
            } catch (e: Exception) {
                fragment.showSnackbar(ErrorMessages.forAuth(e))
            }
        }
    }
    buttonRecheck.setOnClickListener {
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            try {
                val canPost = verification.recheck()
                fragment.showSnackbar(if (canPost) R.string.verify_email_done else R.string.verify_email_pending)
                render()
            } catch (e: Exception) {
                fragment.showSnackbar(ErrorMessages.forAuth(e))
            }
        }
    }
}

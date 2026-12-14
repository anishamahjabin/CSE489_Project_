package com.campusconnect.app.ui.lostfound

import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.core.view.MenuProvider
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.viewpager2.widget.ViewPager2
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Chat
import com.campusconnect.app.data.model.Claim
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.data.model.ReportTarget
import com.campusconnect.app.databinding.FragmentLostFoundDetailBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.PhotoPagerAdapter
import com.campusconnect.app.ui.common.bind
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.ui.common.useContainerTransformEnter
import com.campusconnect.app.ui.report.ReportBottomSheet
import com.campusconnect.app.util.DateFormats
import com.campusconnect.app.util.UiState
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** One Lost & Found post with its photos, poster, claims (owner) and possible matches. */
class LostFoundDetailFragment : Fragment() {

    private var _binding: FragmentLostFoundDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: LostFoundDetailViewModel by viewModels { LostFoundDetailViewModel.Factory }

    private val photoAdapter = PhotoPagerAdapter("lfPhoto")
    private var detail: LostFoundDetailViewModel.Detail? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useContainerTransformEnter()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLostFoundDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.root.transitionName = LostFoundAdapter.transitionName(viewModel.postId)
        ViewCompat.setAccessibilityHeading(binding.textTitle, true)
        ReportBottomSheet.listenForResult(this)
        ClaimBottomSheet.listenForAnswer(this) { viewModel.submitClaim(it) }
        addMenu()

        binding.photoPager.adapter = photoAdapter
        binding.photoPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) = updatePhotoCounter()
        })

        val claimAdapter = ClaimAdapter { claim, approve -> confirmDecision(claim, approve) }
        binding.recyclerClaims.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerClaims.adapter = claimAdapter
        val matchAdapter = MatchAdapter { Router.openLostFound(this, it.id) }
        binding.recyclerMatches.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerMatches.adapter = matchAdapter

        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.content.isVisible = state is UiState.Success
            when (state) {
                is UiState.Loading -> binding.stateView.showLoading()
                is UiState.Success -> {
                    binding.stateView.hide()
                    detail = state.data
                    show(state.data, claimAdapter)
                }
                is UiState.Error -> binding.stateView.showError(state.messageRes) { viewModel.load() }
                is UiState.Empty, null -> Unit
            }
            requireActivity().invalidateMenu()
        }
        viewModel.photos.observe(viewLifecycleOwner) { photos ->
            if (photos.isNotEmpty()) showPhotos(photos)
        }
        viewModel.owner.observe(viewLifecycleOwner) { bindOwner() }
        viewModel.matches.observe(viewLifecycleOwner) { matches ->
            binding.matchesSection.isVisible = matches.isNotEmpty()
            matchAdapter.submitList(matches)
        }
        viewModel.busy.observe(viewLifecycleOwner) { busy ->
            binding.buttonPrimary.isEnabled = !busy
            binding.progressAction.isVisible = busy
            claimAdapter.actionsEnabled = !busy
        }
        viewModel.message.observe(viewLifecycleOwner) { event ->
            event.getContentIfNotHandled()?.let { showSnackbar(it) }
        }
        viewModel.closed.observe(viewLifecycleOwner) { event ->
            if (event.getContentIfNotHandled() != null) findNavController().navigateUp()
        }
    }

    private fun show(detail: LostFoundDetailViewModel.Detail, claimAdapter: ClaimAdapter) {
        val post = detail.post
        val context = requireContext()
        if (viewModel.photos.value.isNullOrEmpty()) {
            showPhotos(if (post.thumbBase64.isNotEmpty()) listOf(post.thumbBase64) else emptyList())
        }
        LostFoundUi.styleType(binding.textType, post.type)
        LostFoundUi.styleStatus(binding.textStatus, post.status)
        binding.textCategory.text = post.category
        binding.textTitle.text = post.title
        binding.textLocation.text = post.locationName
        binding.textDate.text = LostFoundUi.dateLine(context, post, DateFormats.fullDate(post.eventDate))
        binding.textDescription.text = post.description

        binding.proofBlock.isVisible = post.isFound && post.proofQuestion.isNotBlank()
        binding.textProofQuestion.text = post.proofQuestion

        val myClaim = detail.myClaim
        val claimUnknown = !detail.claimsKnown && !detail.isOwner && post.isFound && !post.isReturned
        binding.myClaimCard.isVisible = myClaim != null || claimUnknown
        when {
            myClaim != null -> binding.textMyClaim.setText(
                when (myClaim.status) {
                    Claim.STATUS_APPROVED -> R.string.lf_my_claim_approved
                    Claim.STATUS_REJECTED -> R.string.lf_my_claim_rejected
                    else -> R.string.lf_my_claim_pending
                }
            )
            claimUnknown -> binding.textMyClaim.setText(R.string.lf_claims_offline)
        }

        binding.claimsSection.isVisible = detail.isOwner && post.isFound
        binding.textNoClaims.isVisible = detail.claims.isEmpty()
        binding.textNoClaims.setText(if (detail.claimsKnown) R.string.lf_no_claims else R.string.lf_claims_offline)
        claimAdapter.submitList(detail.claims)

        bindOwner()

        // Bottom buttons: "Message" and "This is mine" for others, "Mark as returned" for the owner.
        val canMessage = !detail.isOwner && !post.isReturned
        binding.buttonMessage.isVisible = canMessage
        binding.buttonMessage.setOnClickListener { Router.openChatAbout(this, Chat.CONTEXT_LOST_FOUND, post.id) }
        val primary = when {
            detail.canClaim -> {
                binding.buttonPrimary.setText(R.string.lf_action_claim)
                binding.buttonPrimary.setOnClickListener { ClaimBottomSheet.show(this, post.proofQuestion) }
                true
            }
            detail.isOwner && !post.isReturned -> {
                binding.buttonPrimary.setText(R.string.lf_action_mark_returned)
                binding.buttonPrimary.setOnClickListener { confirmMarkReturned() }
                true
            }
            else -> false
        }
        binding.primaryBox.isVisible = primary
        // updateLayoutParams also asks for a new layout, so the change shows at once.
        binding.primaryBox.updateLayoutParams<ViewGroup.MarginLayoutParams> {
            marginStart = if (canMessage) resources.getDimensionPixelSize(R.dimen.space_sm) else 0
        }
        binding.actionBar.isVisible = primary || canMessage
    }

    private fun bindOwner() {
        val post = detail?.post ?: return
        val isOwner = detail?.isOwner == true
        binding.ownerCard.bind(post.ownerName, viewModel.owner.value,
            onClick = if (isOwner) null else ({ Router.openPublicProfile(this, post.ownerUid) }))
    }

    private fun showPhotos(photos: List<String>) {
        val title = detail?.post?.title.orEmpty()
        binding.photoPager.isVisible = photos.isNotEmpty()
        binding.imageNoPhoto.isVisible = photos.isEmpty()
        photoAdapter.submit(photos) { position, count ->
            getString(R.string.cd_photo_of, position + 1, count, title)
        }
        updatePhotoCounter()
    }

    private fun updatePhotoCounter() {
        val count = photoAdapter.itemCount
        binding.textPhotoCounter.isVisible = count > 1
        binding.textPhotoCounter.text = getString(R.string.photo_counter, binding.photoPager.currentItem + 1, count)
    }

    private fun confirmDecision(claim: Claim, approve: Boolean) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (approve) R.string.lf_confirm_approve_title else R.string.lf_confirm_reject_title)
            .setMessage(getString(if (approve) R.string.lf_confirm_approve_message else R.string.lf_confirm_reject_message,
                claim.claimantName))
            .setPositiveButton(if (approve) R.string.action_approve else R.string.action_reject) { _, _ ->
                viewModel.decideClaim(claim.claimantUid, approve)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun confirmMarkReturned() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.lf_confirm_returned_title)
            .setMessage(R.string.lf_confirm_returned_message)
            .setPositiveButton(R.string.lf_action_mark_returned) { _, _ -> viewModel.markReturned() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.lf_confirm_delete_title)
            .setMessage(R.string.lf_confirm_delete_message)
            .setPositiveButton(R.string.action_delete) { _, _ -> viewModel.delete() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun addMenu() {
        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) =
                menuInflater.inflate(R.menu.menu_lost_found_detail, menu)

            override fun onPrepareMenu(menu: Menu) {
                val current = detail
                val isOwner = current?.isOwner == true
                val returned = current?.post?.isReturned == true
                menu.findItem(R.id.action_edit).isVisible = isOwner && !returned
                menu.findItem(R.id.action_mark_returned).isVisible = isOwner && !returned
                menu.findItem(R.id.action_delete).isVisible = isOwner
                menu.findItem(R.id.action_report).isVisible = current != null && !isOwner
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                val post: LostFoundPost = detail?.post ?: return false
                when (menuItem.itemId) {
                    R.id.action_edit -> Router.openLostFoundEditor(this@LostFoundDetailFragment, post.id, post.type)
                    R.id.action_mark_returned -> confirmMarkReturned()
                    R.id.action_delete -> confirmDelete()
                    R.id.action_report ->
                        ReportBottomSheet.show(this@LostFoundDetailFragment, ReportTarget.LOST_FOUND, post.id, post.ownerUid)
                    else -> return false
                }
                return true
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)
    }

    override fun onResume() {
        super.onResume()
        // Back from the edit screen: show the changes.
        if (detail != null) viewModel.load(quiet = true)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.photoPager.adapter = null
        _binding = null
    }
}

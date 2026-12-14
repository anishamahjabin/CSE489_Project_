package com.campusconnect.app.ui.market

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
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.navigation.fragment.findNavController
import androidx.viewpager2.widget.ViewPager2
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Chat
import com.campusconnect.app.data.model.ChatPartner
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.ReportTarget
import com.campusconnect.app.databinding.FragmentListingDetailBinding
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
import com.campusconnect.app.util.PriceFormat
import com.campusconnect.app.util.UiState
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** One listing: photos, price, seller, meetup spots, safety banner and buyer/seller actions. */
class ListingDetailFragment : Fragment() {

    private var _binding: FragmentListingDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ListingDetailViewModel by viewModels { ListingDetailViewModel.Factory }

    private val photoAdapter = PhotoPagerAdapter("listingPhoto")
    private var detail: ListingDetailViewModel.Detail? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useContainerTransformEnter()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentListingDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.root.transitionName = ListingAdapter.transitionName(viewModel.listingId)
        ViewCompat.setAccessibilityHeading(binding.textTitle, true)
        ReportBottomSheet.listenForResult(this)
        RateSellerSheet.listen(this) { stars, comment -> viewModel.rateSeller(stars, comment) }
        addMenu()

        binding.photoPager.adapter = photoAdapter
        binding.photoPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) = updatePhotoCounter()
        })
        binding.buttonFavorite.setOnClickListener { viewModel.toggleFavorite() }

        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.content.isVisible = state is UiState.Success
            when (state) {
                is UiState.Loading -> binding.stateView.showLoading()
                is UiState.Success -> {
                    binding.stateView.hide()
                    detail = state.data
                    show(state.data)
                }
                is UiState.Error -> binding.stateView.showError(state.messageRes) { viewModel.load() }
                is UiState.Empty, null -> Unit
            }
            requireActivity().invalidateMenu()
        }
        viewModel.photos.observe(viewLifecycleOwner) { photos -> if (photos.isNotEmpty()) showPhotos(photos) }
        viewModel.seller.observe(viewLifecycleOwner) { bindSeller() }
        viewModel.favorites.ids.observe(viewLifecycleOwner) { bindFavorite() }
        viewModel.busy.observe(viewLifecycleOwner) { busy ->
            binding.buttonPrimary.isEnabled = !busy
            binding.progressAction.isVisible = busy
        }
        viewModel.buyerChoices.observe(viewLifecycleOwner) { event ->
            event.getContentIfNotHandled()?.let { chooseBuyer(it) }
        }
        viewModel.message.observe(viewLifecycleOwner) { event ->
            event.getContentIfNotHandled()?.let { showSnackbar(it) }
        }
        viewModel.closed.observe(viewLifecycleOwner) { event ->
            if (event.getContentIfNotHandled() != null) findNavController().navigateUp()
        }
    }

    private fun show(detail: ListingDetailViewModel.Detail) {
        val listing = detail.listing
        val context = requireContext()
        if (viewModel.photos.value.isNullOrEmpty()) {
            showPhotos(if (listing.thumbBase64.isNotEmpty()) listOf(listing.thumbBase64) else emptyList())
        }
        binding.textPrice.text = PriceFormat.format(listing.priceBdt)
        binding.textNegotiable.isVisible = listing.negotiable
        binding.textTitle.text = listing.title
        MarketUi.styleStatus(binding.textStatus, listing.status)
        binding.textCondition.text = MarketUi.conditionLabel(context, listing.condition)
        binding.textCategory.text = listing.category
        binding.textPosted.text = getString(R.string.listing_posted_on, DateFormats.shortDate(listing.createdAt))
        binding.textDescription.text = listing.description

        binding.chipsMeetup.removeAllViews()
        listing.meetupSpots.forEach { spot ->
            val chip = Chip(context)
            chip.text = spot
            chip.isClickable = false
            chip.isCheckable = false
            chip.setChipIconResource(R.drawable.ic_place_small)
            chip.isChipIconVisible = true
            binding.chipsMeetup.addView(chip)
        }

        // The buyer's card after the sale: rate the seller, or the rating already given.
        binding.buyerCard.isVisible = detail.isBuyer
        val rating = detail.myRating
        binding.textBuyer.text = when {
            rating != null -> resources.getQuantityString(R.plurals.listing_you_rated, rating.stars, rating.stars)
            !detail.ratingKnown -> getString(R.string.listing_rating_offline)
            else -> getString(R.string.listing_you_bought)
        }

        bindSeller()
        bindFavorite()
        bindActionBar(detail)
    }

    /** Buyer: heart + "Message seller" (or "Rate the seller" after buying). Seller: "Mark as sold". */
    private fun bindActionBar(detail: ListingDetailViewModel.Detail) {
        val listing = detail.listing
        binding.buttonFavorite.isVisible = !detail.isSeller
        when {
            detail.canRate -> {
                binding.actionBar.isVisible = true
                binding.buttonPrimary.isVisible = true
                binding.buttonPrimary.setText(R.string.action_rate_seller)
                binding.buttonPrimary.setOnClickListener { RateSellerSheet.show(this, listing.sellerName) }
            }
            detail.isSeller && !listing.isSold -> {
                binding.actionBar.isVisible = true
                binding.buttonPrimary.isVisible = true
                binding.buttonPrimary.setText(R.string.listing_action_mark_sold)
                binding.buttonPrimary.setOnClickListener { viewModel.startMarkSold() }
            }
            !detail.isSeller -> {
                // Buyers ask questions and arrange the hand-over in the chat (not once it is sold).
                binding.actionBar.isVisible = true
                binding.buttonPrimary.isVisible = !listing.isSold
                binding.buttonPrimary.setText(R.string.listing_action_message)
                binding.buttonPrimary.setOnClickListener {
                    Router.openChatAbout(this, Chat.CONTEXT_LISTING, listing.id)
                }
            }
            else -> binding.actionBar.isVisible = false
        }
    }

    private fun bindFavorite() {
        val listing = detail?.listing ?: return
        val saved = viewModel.favorites.isSaved(listing.id)
        (binding.buttonFavorite as MaterialButton).setIconResource(if (saved) R.drawable.ic_favorite else R.drawable.ic_favorite_border)
        binding.buttonFavorite.contentDescription =
            getString(if (saved) R.string.cd_unsave_listing else R.string.cd_save_listing, listing.title)
    }

    private fun bindSeller() {
        val current = detail ?: return
        val listing = current.listing
        binding.sellerCard.bind(listing.sellerName, viewModel.seller.value,
            onClick = if (current.isSeller) null else ({ Router.openPublicProfile(this, listing.sellerUid) }))
    }

    private fun showPhotos(photos: List<String>) {
        val title = detail?.listing?.title.orEmpty()
        binding.photoPager.isVisible = photos.isNotEmpty()
        binding.imageNoPhoto.isVisible = photos.isEmpty()
        photoAdapter.submit(photos) { position, count -> getString(R.string.cd_photo_of, position + 1, count, title) }
        updatePhotoCounter()
    }

    private fun updatePhotoCounter() {
        val count = photoAdapter.itemCount
        binding.textPhotoCounter.isVisible = count > 1
        binding.textPhotoCounter.text = getString(R.string.photo_counter, binding.photoPager.currentItem + 1, count)
    }

    /** "Who bought it?": the people who chatted about the listing, or someone outside the app. */
    private fun chooseBuyer(partners: List<ChatPartner>) {
        val labels = partners.map { it.name.ifBlank { getString(R.string.chat_unknown_user) } } +
            getString(R.string.listing_sold_elsewhere)
        var chosen = -1
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.listing_choose_buyer_title)
            .setSingleChoiceItems(labels.toTypedArray(), -1) { _, which -> chosen = which }
            .setPositiveButton(R.string.listing_action_mark_sold) { _, _ ->
                if (chosen < 0) return@setPositiveButton
                viewModel.markSold(partners.getOrNull(chosen))
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.listing_confirm_delete_title)
            .setMessage(R.string.listing_confirm_delete_message)
            .setPositiveButton(R.string.action_delete) { _, _ -> viewModel.delete() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun addMenu() {
        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) =
                menuInflater.inflate(R.menu.menu_listing_detail, menu)

            override fun onPrepareMenu(menu: Menu) {
                val current = detail
                val seller = current?.isSeller == true
                val status = current?.listing?.status
                val open = seller && status != Listing.STATUS_SOLD
                menu.findItem(R.id.action_edit).isVisible = open
                menu.findItem(R.id.action_reserve).isVisible = open && status == Listing.STATUS_AVAILABLE
                menu.findItem(R.id.action_unreserve).isVisible = open && status == Listing.STATUS_RESERVED
                menu.findItem(R.id.action_mark_sold).isVisible = open
                menu.findItem(R.id.action_delete).isVisible = seller
                menu.findItem(R.id.action_report).isVisible = current != null && !seller
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                val listing = detail?.listing ?: return false
                when (menuItem.itemId) {
                    R.id.action_edit -> Router.openListingEditor(this@ListingDetailFragment, listing.id)
                    R.id.action_reserve -> viewModel.setReserved(true)
                    R.id.action_unreserve -> viewModel.setReserved(false)
                    R.id.action_mark_sold -> viewModel.startMarkSold()
                    R.id.action_delete -> confirmDelete()
                    R.id.action_report ->
                        ReportBottomSheet.show(this@ListingDetailFragment, ReportTarget.LISTING, listing.id, listing.sellerUid)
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

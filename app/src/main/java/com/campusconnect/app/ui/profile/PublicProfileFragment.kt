package com.campusconnect.app.ui.profile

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
import com.campusconnect.app.R
import com.campusconnect.app.data.model.PublicProfile
import com.campusconnect.app.data.model.ReportTarget
import com.campusconnect.app.databinding.FragmentPublicProfileBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.market.ListingAdapter
import com.campusconnect.app.ui.report.ReportBottomSheet
import com.campusconnect.app.util.Names
import com.campusconnect.app.util.Ratings
import com.campusconnect.app.util.UiState

/** A student's public profile: name, department, verified badge, rating and what they are selling. */
class PublicProfileFragment : Fragment() {

    private var _binding: FragmentPublicProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: PublicProfileViewModel by viewModels { PublicProfileViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPublicProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        ViewCompat.setAccessibilityHeading(binding.textName, true)
        ReportBottomSheet.listenForResult(this)
        if (!viewModel.isMe) addReportMenu()

        val listingAdapter = ListingAdapter(carousel = true) { listing, card -> Router.openListing(this, listing.id, card) }
        binding.recyclerListings.adapter = listingAdapter
        ViewCompat.setAccessibilityHeading(binding.textListingsTitle, true)
        viewModel.listings.observe(viewLifecycleOwner) { listings ->
            binding.listingsSection.isVisible = listings != null
            listingAdapter.submitList(listings.orEmpty())
            binding.recyclerListings.isVisible = !listings.isNullOrEmpty()
            binding.textNoListings.isVisible = listings?.isEmpty() == true
        }

        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.content.isVisible = state is UiState.Success
            when (state) {
                is UiState.Loading -> binding.stateView.showLoading()
                is UiState.Success -> {
                    binding.stateView.hide()
                    show(state.data)
                }
                is UiState.Error -> binding.stateView.showError(state.messageRes) { viewModel.load() }
                is UiState.Empty, null -> Unit
            }
        }
    }

    private fun show(profile: PublicProfile) {
        binding.textAvatar.text = Names.initials(profile.name)
        binding.textName.text = profile.name
        binding.textDepartment.text = profile.department
        binding.textDepartment.isVisible = profile.department.isNotBlank()
        binding.textVerified.isVisible = profile.verified

        val count = profile.ratingCount.toInt()
        if (count > 0) {
            val average = Ratings.average(profile.ratingSum, profile.ratingCount)
            val formatted = Ratings.formatAverage(average)
            binding.textAverage.isVisible = true
            binding.textAverage.text = formatted
            binding.ratingBar.rating = Ratings.starsForBar(average)
            binding.textRatingCount.text = resources.getQuantityString(R.plurals.rating_count, count, count)
            binding.ratingCard.contentDescription = resources.getQuantityString(R.plurals.cd_rating, count, formatted, count)
        } else {
            binding.textAverage.isVisible = false
            binding.ratingBar.rating = 0f // empty stars
            binding.textRatingCount.setText(R.string.rating_none)
            binding.ratingCard.contentDescription = getString(R.string.rating_none)
        }
    }

    private fun addReportMenu() {
        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) =
                menuInflater.inflate(R.menu.menu_public_profile, menu)

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                if (menuItem.itemId != R.id.action_report) return false
                ReportBottomSheet.show(this@PublicProfileFragment, ReportTarget.USER, viewModel.uid, viewModel.uid)
                return true
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recyclerListings.adapter = null
        _binding = null
    }
}

package com.campusconnect.app.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.campusconnect.app.R
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.data.model.User
import com.campusconnect.app.databinding.FragmentHomeBinding
import com.campusconnect.app.databinding.ItemQuickActionBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.postponeUntilDrawn
import com.campusconnect.app.ui.common.setupStyled
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.ui.events.EventAdapter
import com.campusconnect.app.ui.lostfound.LostFoundAdapter
import com.campusconnect.app.ui.market.ListingAdapter
import com.campusconnect.app.ui.notices.NoticeAdapter
import com.campusconnect.app.util.DateFormats
import com.campusconnect.app.util.Names
import com.campusconnect.app.util.PartOfDay
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import java.time.LocalDate
import kotlinx.coroutines.launch

/**
 * Home tab: greeting, search entry, quick actions, and carousels of pinned notices
 * and upcoming events. Each carousel has "See all", which opens the Campus screen.
 */
class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by viewModels { HomeViewModel.Factory }

    private val noticeAdapter = NoticeAdapter(carousel = true) { notice, card ->
        Router.openNotice(this, notice.id, card)
    }
    private val eventAdapter = EventAdapter(carousel = true) { event, card ->
        Router.openEvent(this, event.id, card)
    }
    private val listingAdapter = ListingAdapter(carousel = true) { listing, card ->
        Router.openListing(this, listing.id, card)
    }
    private val lostFoundAdapter = LostFoundAdapter(carousel = true) { post, card ->
        Router.openLostFound(this, post.id, card)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.textDate.text = DateFormats.longDate(LocalDate.now())
        showGreeting(null)
        binding.buttonAvatar.setOnClickListener { Router.openTab(this, R.id.profile_graph) }
        binding.buttonNotifications.setOnClickListener { Router.openNotifications(this) }
        binding.searchBar.setOnClickListener { Router.openSearch(this) }

        binding.quickPost.bind(R.drawable.ic_add, R.string.quick_post_item) {
            Router.openListingEditor(this, listingId = null)
        }
        binding.quickLostFound.bind(R.drawable.ic_lost_found, R.string.quick_report_lost_found) {
            Router.openLostFoundEditor(this, postId = null, type = LostFoundPost.TYPE_LOST)
        }
        binding.quickEvents.bind(R.drawable.ic_event, R.string.quick_browse_events) {
            Router.openCampus(this, Router.CAMPUS_TAB_EVENTS)
        }

        with(binding.headerNotices) {
            textSectionTitle.setText(R.string.section_pinned_notices)
            ViewCompat.setAccessibilityHeading(textSectionTitle, true)
            buttonSeeAll.contentDescription = getString(R.string.cd_see_all_notices)
            buttonSeeAll.setOnClickListener { Router.openCampus(this@HomeFragment, Router.CAMPUS_TAB_NOTICES) }
        }
        with(binding.headerEvents) {
            textSectionTitle.setText(R.string.section_upcoming_events)
            ViewCompat.setAccessibilityHeading(textSectionTitle, true)
            buttonSeeAll.contentDescription = getString(R.string.cd_see_all_events)
            buttonSeeAll.setOnClickListener { Router.openCampus(this@HomeFragment, Router.CAMPUS_TAB_EVENTS) }
        }
        with(binding.headerListings) {
            textSectionTitle.setText(R.string.section_latest_listings)
            ViewCompat.setAccessibilityHeading(textSectionTitle, true)
            buttonSeeAll.contentDescription = getString(R.string.cd_see_all_listings)
            buttonSeeAll.setOnClickListener { Router.openTab(this@HomeFragment, R.id.market_graph) }
        }
        with(binding.headerLostFound) {
            textSectionTitle.setText(R.string.section_recent_lost_found)
            ViewCompat.setAccessibilityHeading(textSectionTitle, true)
            buttonSeeAll.contentDescription = getString(R.string.cd_see_all_lost_found)
            buttonSeeAll.setOnClickListener { Router.openTab(this@HomeFragment, R.id.lost_found_graph) }
        }
        binding.recyclerNotices.adapter = noticeAdapter
        binding.recyclerEvents.adapter = eventAdapter
        binding.recyclerListings.adapter = listingAdapter
        binding.recyclerLostFound.adapter = lostFoundAdapter
        binding.swipeRefresh.setupStyled(binding.scroll) { viewModel.refresh(userInitiated = true) }

        viewModel.user.observe(viewLifecycleOwner) { showGreeting(it) }
        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.sections.isVisible = state is UiState.Success
            when (state) {
                is UiState.Loading -> binding.stateView.showLoading(skeleton = true)
                is UiState.Success -> {
                    binding.stateView.hide()
                    val data = state.data
                    noticeAdapter.submitList(data.pinnedNotices)
                    eventAdapter.submitList(data.upcomingEvents)
                    binding.recyclerNotices.isVisible = data.pinnedNotices.isNotEmpty()
                    binding.textNoNotices.isVisible = data.pinnedNotices.isEmpty()
                    binding.recyclerEvents.isVisible = data.upcomingEvents.isNotEmpty()
                    binding.textNoEvents.isVisible = data.upcomingEvents.isEmpty()
                    listingAdapter.submitList(data.latestListings)
                    lostFoundAdapter.submitList(data.recentLostFound)
                    binding.recyclerListings.isVisible = data.latestListings.isNotEmpty()
                    binding.textNoListings.isVisible = data.latestListings.isEmpty()
                    binding.recyclerLostFound.isVisible = data.recentLostFound.isNotEmpty()
                    binding.textNoLostFound.isVisible = data.recentLostFound.isEmpty()
                }
                is UiState.Error -> binding.stateView.showError(state.messageRes) { viewModel.refresh() }
                is UiState.Empty, null -> Unit
            }
        }
        viewModel.refreshing.observe(viewLifecycleOwner) { binding.swipeRefresh.isRefreshing = it }
        viewModel.badge.observe(viewLifecycleOwner) { text ->
            binding.textBadge.text = text
            binding.textBadge.isVisible = text != null
            binding.buttonNotifications.contentDescription = if (text == null) {
                getString(R.string.cd_open_notifications)
            } else {
                getString(R.string.cd_open_notifications_count, text)
            }
        }
        // A new notification arrived (the app-wide listener): refresh the badge.
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                appContainer().notificationWatcher.changes.collect { viewModel.refreshBadge() }
            }
        }
        viewModel.message.observe(viewLifecycleOwner) { oneShot ->
            oneShot.getContentIfNotHandled()?.let { showSnackbar(it) }
        }

        // Coming back from a detail screen: wait for the carousels so the card can "shrink back".
        postponeUntilDrawn(view)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh() // new notices/events appear when you come back to Home
        viewModel.refreshBadge()
    }

    /** "Good morning, Ayesha" (or just "Good morning" until the profile is loaded). */
    private fun showGreeting(user: User?) {
        val firstName = Names.firstName(user?.name)
        binding.textGreeting.text = when (PartOfDay.now()) {
            PartOfDay.MORNING -> greeting(R.string.greeting_morning, R.string.greeting_morning_plain, firstName)
            PartOfDay.AFTERNOON -> greeting(R.string.greeting_afternoon, R.string.greeting_afternoon_plain, firstName)
            PartOfDay.EVENING -> greeting(R.string.greeting_evening, R.string.greeting_evening_plain, firstName)
        }
        binding.buttonAvatar.text = Names.initials(user?.name)
    }

    private fun greeting(@StringRes withName: Int, @StringRes plain: Int, firstName: String?) =
        if (firstName != null) getString(withName, firstName) else getString(plain)

    private fun ItemQuickActionBinding.bind(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit) {
        this.label.setText(label)
        this.label.setCompoundDrawablesRelativeWithIntrinsicBounds(0, icon, 0, 0) // tinted by app:drawableTint
        root.setOnClickListener { onClick() }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recyclerNotices.adapter = null
        binding.recyclerEvents.adapter = null
        binding.recyclerListings.adapter = null
        binding.recyclerLostFound.adapter = null
        _binding = null
    }
}

package com.campusconnect.app.ui.campus

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.campusconnect.app.R
import com.campusconnect.app.databinding.FragmentCampusBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.postponeUntilDrawn
import com.campusconnect.app.ui.events.EventsFragment
import com.campusconnect.app.ui.notices.NoticesFragment
import com.google.android.material.tabs.TabLayoutMediator

/**
 * Campus screen, opened from Home: two swipeable pages, Notices and Events.
 * Each page is the full list screen with its own search, chips and pull-to-refresh.
 */
class CampusFragment : Fragment() {

    private var _binding: FragmentCampusBinding? = null
    private val binding get() = _binding!!

    /** The tab from the navigation argument is applied once; after that the user's choice wins. */
    private var initialTabApplied = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initialTabApplied = savedInstanceState != null
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCampusBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        // Child fragments are tied to the VIEW's lifecycle, so they are recreated with it.
        binding.pager.adapter = PagesAdapter(this)
        TabLayoutMediator(binding.tabs, binding.pager) { tab, position ->
            tab.setText(if (position == Router.CAMPUS_TAB_NOTICES) R.string.title_notices else R.string.title_events)
            tab.setIcon(if (position == Router.CAMPUS_TAB_NOTICES) R.drawable.ic_campaign else R.drawable.ic_event)
        }.attach()

        if (!initialTabApplied) {
            val tab = arguments?.getInt(Router.ARG_CAMPUS_TAB, Router.CAMPUS_TAB_NOTICES) ?: Router.CAMPUS_TAB_NOTICES
            binding.pager.setCurrentItem(tab, false)
            initialTabApplied = true
        }

        // Coming back from a detail screen: wait for the list so the card can "shrink back".
        postponeUntilDrawn(view)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.pager.adapter = null
        _binding = null
    }

    private class PagesAdapter(host: Fragment) :
        FragmentStateAdapter(host.childFragmentManager, host.viewLifecycleOwner.lifecycle) {
        override fun getItemCount() = 2
        override fun createFragment(position: Int): Fragment =
            if (position == Router.CAMPUS_TAB_NOTICES) NoticesFragment() else EventsFragment()
    }
}

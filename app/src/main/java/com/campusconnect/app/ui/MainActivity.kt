package com.campusconnect.app.ui

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.annotation.IdRes
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import com.campusconnect.app.CampusConnectApp
import com.campusconnect.app.R
import com.campusconnect.app.databinding.ActivityMainBinding
import com.campusconnect.app.ui.chat.InboxViewModel

/**
 * The signed-in shell: toolbar, Navigation host and a 5-tab bottom bar
 * (Home, Market, Lost & Found, Inbox, Profile). Each tab keeps its own back stack.
 * Detail screens hide the bottom bar; Home hides the toolbar (it has its own header).
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController

    /** Shared with InboxFragment: one inbox listener feeds both the list and the tab badge. */
    private val inboxViewModel: InboxViewModel by viewModels { InboxViewModel.Factory }

    /** First screen of each tab: no "Up" arrow, bottom bar visible. */
    private val topLevelDestinations = setOf(
        R.id.homeFragment, R.id.marketFragment, R.id.lostFoundFragment, R.id.inboxFragment, R.id.profileFragment
    )

    /** Screens that keep the bottom bar although they are not a tab's first screen. */
    private val screensWithBottomBar = topLevelDestinations + R.id.campusFragment

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        (application as CampusConnectApp).container.syncPublicProfileOnce()

        val navHost = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHost.navController

        setupActionBarWithNavController(navController, AppBarConfiguration(topLevelDestinations))
        binding.bottomNav.setupWithNavController(navController)

        navController.addOnDestinationChangedListener { _, destination, _ ->
            binding.appBar.isVisible = destination.id != R.id.homeFragment
            binding.bottomNav.isVisible = destination.id in screensWithBottomBar
            ViewCompat.requestApplyInsets(binding.root) // re-run the listener below
        }

        // Edge-to-edge: when the toolbar is hidden (Home), keep content below the status bar;
        // when the bottom bar is hidden (details, forms, chat), keep content above the navigation
        // bar and the keyboard, so a chat's input bar rises with the keyboard.
        ViewCompat.setOnApplyWindowInsetsListener(binding.navHostFragment) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val top = if (binding.appBar.isVisible) 0 else bars.top
            val bottom = if (binding.bottomNav.isVisible) 0 else maxOf(bars.bottom, ime.bottom)
            view.setPadding(0, top, 0, bottom)
            insets
        }

        // Inbox tab badge: total unread messages (hidden at 0).
        inboxViewModel.unreadTotal.observe(this) { unread ->
            if (unread > 0) {
                binding.bottomNav.getOrCreateBadge(R.id.inbox_graph).apply {
                    number = unread
                    maxNumber = 99
                    setContentDescriptionQuantityStringsResource(R.plurals.cd_unread_messages)
                    isVisible = true
                }
            } else {
                binding.bottomNav.removeBadge(R.id.inbox_graph)
            }
        }
    }

    /** Switches to a bottom-bar tab (used by Home's quick actions via [Router.openTab]). */
    fun selectTab(@IdRes tabGraphId: Int) {
        binding.bottomNav.selectedItemId = tabGraphId
    }

    override fun onSupportNavigateUp(): Boolean =
        navController.navigateUp() || super.onSupportNavigateUp()
}

package com.campusconnect.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.IdRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import com.campusconnect.app.CampusConnectApp
import com.campusconnect.app.R
import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.databinding.ActivityMainBinding
import com.campusconnect.app.notifications.NotificationFormatter
import com.campusconnect.app.notifications.NotificationRouter
import com.campusconnect.app.ui.auth.AuthActivity
import com.campusconnect.app.ui.chat.InboxViewModel
import com.campusconnect.app.ui.notifications.NotificationPermissionSheet
import com.campusconnect.app.ui.notifications.NotificationSettingsFragment
import com.campusconnect.app.util.startFresh
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * The signed-in shell: toolbar, Navigation host and a 5-tab bottom bar
 * (Home, Market, Lost & Found, Inbox, Profile). Each tab keeps its own back stack.
 * Detail screens hide the bottom bar; Home hides the toolbar (it has its own header).
 *
 * It also starts the notification session, shows in-app banners, opens the screen of a
 * tapped system notification, asks for the notification permission once, and blocks the
 * app when the account is suspended.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController

    private val container get() = (application as CampusConnectApp).container

    /** Shared with InboxFragment: one inbox listener feeds both the list and the tab badge. */
    private val inboxViewModel: InboxViewModel by viewModels { InboxViewModel.Factory }

    /** My own profile, live while visible: the suspended screen (and the admin role check). */
    private val sessionViewModel: SessionViewModel by viewModels { SessionViewModel.Factory }

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) showNotificationsDenied()
    }

    /** First screen of each tab: no "Up" arrow, bottom bar visible. */
    private val topLevelDestinations = setOf(
        R.id.homeFragment, R.id.marketFragment, R.id.lostFoundFragment, R.id.inboxFragment, R.id.profileFragment
    )

    /** Screens that keep the bottom bar although they are not a tab's first screen. */
    private val screensWithBottomBar = topLevelDestinations + R.id.campusFragment

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A notification tapped after logout opens this screen directly: go to login instead.
        if (container.authRepository.currentUserId == null) {
            startFresh(AuthActivity::class.java)
            return
        }
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        container.syncPublicProfileOnce()
        container.startSession()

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

        // Suspended by an admin: cover everything; only Logout remains.
        binding.suspendedView.buttonSuspendedLogout.setOnClickListener {
            container.endSession()
            startFresh(AuthActivity::class.java)
        }
        sessionViewModel.user.observe(this) { user ->
            val suspended = user?.suspended == true
            binding.suspendedView.root.isVisible = suspended
            // TalkBack must not reach the screens underneath the overlay either.
            binding.mainContent.importantForAccessibility =
                if (suspended) View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        }

        // In-app banners for new notifications while this screen is visible.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                container.notificationWatcher.banners.collect { showBanner(it) }
            }
        }

        supportFragmentManager.setFragmentResultListener(NotificationPermissionSheet.RESULT_KEY, this) { _, result ->
            if (result.getBoolean(NotificationPermissionSheet.KEY_ALLOW) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (savedInstanceState == null) {
            openFromNotification(intent)
            askForNotificationsOnce()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openFromNotification(intent)
    }

    /** Switches to a bottom-bar tab (used by Home's quick actions via [Router.openTab]). */
    fun selectTab(@IdRes tabGraphId: Int) {
        binding.bottomNav.selectedItemId = tabGraphId
    }

    override fun onSupportNavigateUp(): Boolean =
        navController.navigateUp() || super.onSupportNavigateUp()

    /** A tapped system notification: its route is in the Intent extras (see SystemNotifier). */
    private fun openFromNotification(intent: Intent?) {
        val extras = intent?.extras ?: return
        val strings = extras.keySet()
            .filter { it.startsWith(NotificationRouter.EXTRA_PREFIX) }
            .mapNotNull { key -> extras.getString(key)?.let { key to it } }
            .toMap()
        val (route, args) = NotificationRouter.fromExtras(strings) ?: return
        intent.replaceExtras(Bundle()) // handled: do not open it again
        openRoute(route, args)
    }

    /** Opens a route on top of its tab, so Back returns to that tab (Inbox for chats, ...). */
    private fun openRoute(route: String, args: Map<String, String>) {
        val destination = RouteResolver.resolve(route, args) ?: return
        selectTab(NotificationRouter.tabFor(destination))
        Router.open(navController, destination)
    }

    private fun showBanner(item: AppNotification) {
        val snackbar = Snackbar.make(binding.root, NotificationFormatter.bannerText(item), Snackbar.LENGTH_LONG)
        if (binding.bottomNav.isVisible) snackbar.anchorView = binding.bottomNav
        if (RouteResolver.resolve(item.route, item.args) != null) {
            snackbar.setAction(R.string.action_view) { openRoute(item.route, item.args) }
        }
        snackbar.show()
    }

    /**
     * Android 13+: after the first login, explain why (bottom sheet) and only then let
     * Android ask. Asked once per install; Notification settings has the system shortcut.
     */
    private fun askForNotificationsOnce() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        if (granted || prefs.getBoolean(KEY_ASKED, false)) return
        prefs.edit { putBoolean(KEY_ASKED, true) }
        NotificationPermissionSheet().show(supportFragmentManager, NotificationPermissionSheet.TAG)
    }

    /** Denied: everything still appears in the notification center; offer Android's settings. */
    private fun showNotificationsDenied() {
        val snackbar = Snackbar.make(binding.root, R.string.notifications_denied, Snackbar.LENGTH_LONG)
        if (binding.bottomNav.isVisible) snackbar.anchorView = binding.bottomNav
        snackbar.setAction(R.string.action_settings) { NotificationSettingsFragment.openSystemSettings(this) }
        snackbar.show()
    }

    private companion object {
        const val PREFS = "notification_permission"
        const val KEY_ASKED = "asked"
    }
}

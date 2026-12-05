package com.campusconnect.app.ui

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import com.campusconnect.app.R
import com.campusconnect.app.databinding.ActivityMainBinding

/**
 * The signed-in shell: a toolbar, the Navigation host, and a bottom bar
 * with three tabs (Notices, Events, Profile). Detail screens hide the bottom bar.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController

    private val topLevelDestinations = setOf(
        R.id.noticesFragment, R.id.eventsFragment, R.id.profileFragment
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        val navHost = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHost.navController

        // Top-level tabs show no "Up" arrow; detail screens do.
        setupActionBarWithNavController(navController, AppBarConfiguration(topLevelDestinations))
        binding.bottomNav.setupWithNavController(navController)

        navController.addOnDestinationChangedListener { _, destination, _ ->
            binding.bottomNav.isVisible = destination.id in topLevelDestinations
            ViewCompat.requestApplyInsets(binding.navHostFragment) // re-run the listener below
        }

        // Edge-to-edge: when the bottom bar is hidden (detail screens), keep content
        // (e.g. the Register button) above the system navigation bar.
        ViewCompat.setOnApplyWindowInsetsListener(binding.navHostFragment) { view, insets ->
            val navBar = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            val bottom = if (binding.bottomNav.isVisible) 0 else navBar.bottom
            view.setPadding(0, 0, 0, bottom)
            insets
        }
    }

    override fun onSupportNavigateUp(): Boolean =
        navController.navigateUp() || super.onSupportNavigateUp()
}

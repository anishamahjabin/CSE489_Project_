package com.campusconnect.app.ui

import android.annotation.SuppressLint
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.campusconnect.app.CampusConnectApp
import com.campusconnect.app.R
import com.campusconnect.app.databinding.ActivityLaunchBinding
import com.campusconnect.app.ui.auth.AuthActivity
import com.campusconnect.app.util.applySystemBarInsets
import com.campusconnect.app.util.startFresh

/**
 * Entry point. Shows the system splash screen (core-splashscreen, same look on every
 * Android version), then: signed in -> MainActivity, otherwise -> AuthActivity.
 * The session is remembered (Firebase Auth or phone-only mode), so returning users skip login.
 */
@SuppressLint("CustomSplashScreen") // uses the official SplashScreen API; this activity only routes
class LaunchActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen() // must run before super.onCreate
        super.onCreate(savedInstanceState)

        val app = application as CampusConnectApp

        // Release build without google-services.json: explain instead of crashing.
        if (!app.backendReady) {
            enableEdgeToEdge()
            val binding = ActivityLaunchBinding.inflate(layoutInflater)
            setContentView(binding.root)
            applySystemBarInsets(binding.root)
            binding.textMessage.setText(R.string.error_firebase_not_configured)
            return
        }

        val signedIn = app.container.authRepository.currentUserId != null
        startFresh(if (signedIn) MainActivity::class.java else AuthActivity::class.java)
    }
}

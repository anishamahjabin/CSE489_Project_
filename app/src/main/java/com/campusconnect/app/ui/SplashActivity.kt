package com.campusconnect.app.ui

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.campusconnect.app.CampusConnectApp
import com.campusconnect.app.databinding.ActivitySplashBinding
import com.campusconnect.app.ui.auth.AuthActivity
import com.campusconnect.app.util.applySystemBarInsets
import com.campusconnect.app.util.startFresh
import com.google.firebase.FirebaseApp

/**
 * Entry point. Signed in -> MainActivity, otherwise -> AuthActivity.
 * Firebase Auth remembers the session, so returning users skip the login screen.
 */
class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySystemBarInsets(binding.root)

        // Without google-services.json Firebase is not configured: explain instead of crashing.
        if (FirebaseApp.getApps(this).isEmpty()) {
            binding.progress.hide()
            binding.textMessage.setText(com.campusconnect.app.R.string.error_firebase_not_configured)
            return
        }

        val signedIn = (application as CampusConnectApp).container.authRepository.currentUser != null
        startFresh(if (signedIn) MainActivity::class.java else AuthActivity::class.java)
    }
}

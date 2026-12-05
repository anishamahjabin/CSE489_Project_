package com.campusconnect.app

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp

/** Application class: owns the [AppContainer] used by every screen. */
class CampusConnectApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer()

        // Firebase normally initialises itself; this call confirms it once.
        // Returns null when app/google-services.json was missing at build time.
        val app = FirebaseApp.initializeApp(this)
        if (app == null) {
            Log.w(TAG, "Firebase NOT initialised: app/google-services.json missing")
        } else if (BuildConfig.DEBUG) {
            Log.d(TAG, "Firebase initialised: projectId=${app.options.projectId}")
        }
    }

    companion object {
        private const val TAG = "CampusConnect"
    }
}

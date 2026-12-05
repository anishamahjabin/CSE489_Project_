package com.campusconnect.app

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp

class CampusConnectApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // FirebaseApp is auto-initialised by its ContentProvider; this just confirms it once.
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

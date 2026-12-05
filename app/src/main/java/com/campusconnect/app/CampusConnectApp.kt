package com.campusconnect.app

import android.app.Application

/** Application class: sets up Firebase once and owns the [AppContainer] used by every screen. */
class CampusConnectApp : Application() {

    lateinit var container: AppContainer
        private set

    /** False when Firebase could not be configured (release build without google-services.json). */
    var firebaseReady = false
        private set

    override fun onCreate() {
        super.onCreate()
        firebaseReady = FirebaseSetup.init(this)
        container = AppContainer()
    }
}

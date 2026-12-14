package com.campusconnect.app

import android.app.Application

/** Application class: picks the backend once and owns the [AppContainer] used by every screen. */
class CampusConnectApp : Application() {

    lateinit var container: AppContainer
        private set

    /** False when no backend could be configured (release Firebase build without google-services.json). */
    var backendReady = false
        private set

    override fun onCreate() {
        super.onCreate()
        // Chosen at build time: -Pbackend=local builds the phone-only app (see app/build.gradle.kts).
        val backend = if (BuildConfig.BACKEND == "local") Backend.LOCAL else Backend.FIREBASE
        backendReady = backend == Backend.LOCAL || FirebaseSetup.init(this)
        container = AppContainer(this, backend)
        registerActivityLifecycleCallbacks(container.foregroundTracker)
        container.systemNotifier.createChannels()
    }
}

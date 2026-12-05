package com.campusconnect.app

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

/**
 * Decides which Firebase backend the app talks to:
 *
 * 1. REAL Firebase: when app/google-services.json was present at build time,
 *    Firebase configures itself automatically from that file.
 * 2. LOCAL EMULATOR (debug builds only): when there is no google-services.json,
 *    we start Firebase with a "demo-" project id and point Auth + Firestore at the
 *    Firebase Local Emulator Suite running on this computer. Demo projects never
 *    touch the internet or a real Google account and cost nothing.
 */
object FirebaseSetup {

    private const val TAG = "CampusConnect"

    /** Project id used by the emulator. Must start with "demo-" (see .firebaserc). */
    const val DEMO_PROJECT_ID = "demo-campusconnect"

    /**
     * Computer running the emulators. Default 10.0.2.2 (how the Android emulator reaches
     * "localhost" on the computer); set with -PemulatorHost=... for a real phone.
     */
    val EMULATOR_HOST: String = BuildConfig.EMULATOR_HOST
    const val AUTH_EMULATOR_PORT = 9099
    const val FIRESTORE_EMULATOR_PORT = 8080

    /** True when the app is using the local emulator instead of real Firebase. */
    var usingEmulator = false
        private set

    /** Returns true when Firebase is ready to use. */
    fun init(context: Context): Boolean {
        val app = FirebaseApp.initializeApp(context)
        if (app != null) {
            if (BuildConfig.DEBUG) Log.d(TAG, "Firebase initialised: projectId=${app.options.projectId}")
            return true
        }
        if (!BuildConfig.DEBUG) {
            Log.w(TAG, "Firebase NOT initialised: app/google-services.json missing")
            return false
        }
        // No google-services.json: start in local-emulator mode with placeholder demo options.
        // These are NOT real credentials; the emulator accepts any values.
        val demoOptions = FirebaseOptions.Builder()
            .setProjectId(DEMO_PROJECT_ID)
            .setApplicationId("1:000000000000:android:0000000000000000")
            .setApiKey("demo-api-key")
            .build()
        FirebaseApp.initializeApp(context, demoOptions)
        usingEmulator = true
        Log.d(TAG, "Firebase initialised in LOCAL EMULATOR mode: projectId=$DEMO_PROJECT_ID")
        return true
    }
}

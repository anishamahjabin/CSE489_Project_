package com.campusconnect.app.notifications

import android.app.Activity
import android.app.Application
import android.os.Bundle

/**
 * Knows whether any of our screens is visible (started activities > 0), so a new
 * notification becomes an in-app banner in the foreground and a system notification
 * in the background. Registered once in CampusConnectApp.
 */
class ForegroundTracker : Application.ActivityLifecycleCallbacks {

    private var started = 0

    val isForeground: Boolean get() = started > 0

    override fun onActivityStarted(activity: Activity) {
        started++
    }

    override fun onActivityStopped(activity: Activity) {
        started = (started - 1).coerceAtLeast(0)
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}

/** The chat on screen right now (set by ChatFragment while it is started), so its messages make no noise. */
object ChatPresence {
    @Volatile
    var openChatId: String? = null
}

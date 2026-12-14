package com.campusconnect.app

import android.content.Context
import android.util.Log
import com.campusconnect.app.data.model.NotificationPrefs
import com.campusconnect.app.data.repository.AdminRepository
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.ChatRepository
import com.campusconnect.app.data.repository.EventRepository
import com.campusconnect.app.data.repository.LostFoundRepository
import com.campusconnect.app.data.repository.MarketplaceRepository
import com.campusconnect.app.data.repository.NoticeRepository
import com.campusconnect.app.data.repository.NotificationRepository
import com.campusconnect.app.data.repository.RecentSearchRepository
import com.campusconnect.app.data.repository.ReportRepository
import com.campusconnect.app.data.repository.SampleDataRepository
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.data.repository.device.PrefsRecentSearchRepository
import com.campusconnect.app.data.repository.firebase.FirebaseAdminRepository
import com.campusconnect.app.data.repository.firebase.FirebaseAuthRepository
import com.campusconnect.app.data.repository.firebase.FirebaseChatRepository
import com.campusconnect.app.data.repository.firebase.FirebaseEventRepository
import com.campusconnect.app.data.repository.firebase.FirebaseLostFoundRepository
import com.campusconnect.app.data.repository.firebase.FirebaseMarketplaceRepository
import com.campusconnect.app.data.repository.firebase.FirebaseNoticeRepository
import com.campusconnect.app.data.repository.firebase.FirebaseNotificationRepository
import com.campusconnect.app.data.repository.firebase.FirebaseReportRepository
import com.campusconnect.app.data.repository.firebase.FirebaseSampleDataRepository
import com.campusconnect.app.data.repository.firebase.FirebaseUserRepository
import com.campusconnect.app.data.repository.local.LocalAdminRepository
import com.campusconnect.app.data.repository.local.LocalAuthRepository
import com.campusconnect.app.data.repository.local.LocalChatRepository
import com.campusconnect.app.data.repository.local.LocalEventRepository
import com.campusconnect.app.data.repository.local.LocalLostFoundRepository
import com.campusconnect.app.data.repository.local.LocalMarketplaceRepository
import com.campusconnect.app.data.repository.local.LocalNoticeRepository
import com.campusconnect.app.data.repository.local.LocalNotificationRepository
import com.campusconnect.app.data.repository.local.LocalReportRepository
import com.campusconnect.app.data.repository.local.LocalSampleDataRepository
import com.campusconnect.app.data.repository.local.LocalStore
import com.campusconnect.app.data.repository.local.LocalUserRepository
import com.campusconnect.app.notifications.AnnouncementTopic
import com.campusconnect.app.notifications.ChatPresence
import com.campusconnect.app.notifications.ForegroundTracker
import com.campusconnect.app.notifications.NotificationWatcher
import com.campusconnect.app.notifications.ReminderReconciler
import com.campusconnect.app.notifications.ReminderScheduler
import com.campusconnect.app.notifications.SystemNotifier
import com.campusconnect.app.notifications.WorkManagerReminderScheduler
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.PostingPolicy
import com.campusconnect.app.util.image.AndroidImagePreparer
import com.campusconnect.app.util.image.ImagePreparer
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Where the app keeps its data. */
enum class Backend {
    /** Firebase Auth + Firestore (real project, or the Local Emulator Suite in debug builds). */
    FIREBASE,

    /** Phone-only mode: everything is saved on this device; no server, no PC, no internet. */
    LOCAL
}

/**
 * Manual dependency injection: creates each dependency once and shares it.
 * (We deliberately avoid Hilt/Dagger to keep the project simple.)
 *
 * ViewModels only see the repository INTERFACES, so the same screens work with
 * either [Backend]. Firestore keeps an offline cache on disk by default on Android,
 * so previously loaded data is still shown when the device is offline.
 */
class AppContainer(context: Context, val backend: Backend) {

    private val appContext = context.applicationContext

    private val auth: FirebaseAuth by lazy {
        FirebaseAuth.getInstance().apply {
            if (FirebaseSetup.usingEmulator) {
                useEmulator(FirebaseSetup.EMULATOR_HOST, FirebaseSetup.AUTH_EMULATOR_PORT)
            }
        }
    }

    private val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance().apply {
            if (FirebaseSetup.usingEmulator) {
                useEmulator(FirebaseSetup.EMULATOR_HOST, FirebaseSetup.FIRESTORE_EMULATOR_PORT)
            }
        }
    }

    private val localStore by lazy { LocalStore(appContext) }

    private val isLocal get() = backend == Backend.LOCAL

    val userRepository: UserRepository by lazy {
        if (isLocal) LocalUserRepository(localStore) else FirebaseUserRepository(firestore)
    }
    val authRepository: AuthRepository by lazy {
        if (isLocal) LocalAuthRepository(localStore) else FirebaseAuthRepository(auth, userRepository)
    }
    val noticeRepository: NoticeRepository by lazy {
        if (isLocal) LocalNoticeRepository(localStore) else FirebaseNoticeRepository(firestore)
    }
    val eventRepository: EventRepository by lazy {
        if (isLocal) LocalEventRepository(localStore) else FirebaseEventRepository(firestore)
    }
    val sampleDataRepository: SampleDataRepository by lazy {
        if (isLocal) LocalSampleDataRepository(localStore) else FirebaseSampleDataRepository(firestore)
    }
    val notificationRepository: NotificationRepository by lazy {
        if (isLocal) LocalNotificationRepository(localStore) else FirebaseNotificationRepository(firestore, authRepository)
    }
    val reportRepository: ReportRepository by lazy {
        if (isLocal) LocalReportRepository(localStore) else FirebaseReportRepository(firestore, authRepository)
    }
    private val notificationTexts by lazy { AndroidNotificationTexts(appContext) }

    val lostFoundRepository: LostFoundRepository by lazy {
        if (isLocal) LocalLostFoundRepository(localStore, notificationTexts)
        else FirebaseLostFoundRepository(firestore, authRepository, userRepository, notificationTexts)
    }
    val marketplaceRepository: MarketplaceRepository by lazy {
        if (isLocal) LocalMarketplaceRepository(localStore, notificationTexts)
        else FirebaseMarketplaceRepository(firestore, authRepository, userRepository, notificationTexts)
    }
    /** Admin dashboard reads and writes (Feature 9); the security rules allow them only for admins. */
    val adminRepository: AdminRepository by lazy {
        if (isLocal) LocalAdminRepository(localStore, notificationTexts)
        else FirebaseAdminRepository(firestore, authRepository, userRepository, notificationTexts)
    }
    val imagePreparer: ImagePreparer by lazy { AndroidImagePreparer(appContext) }

    val chatRepository: ChatRepository by lazy {
        if (isLocal) LocalChatRepository(localStore, notificationTexts, imagePreparer)
        else FirebaseChatRepository(firestore, authRepository, notificationTexts, imagePreparer)
    }

    /** Recent searches stay on the phone in both backends. */
    val recentSearchRepository: RecentSearchRepository by lazy { PrefsRecentSearchRepository(appContext, authRepository) }

    val postingPolicy: PostingPolicy by lazy {
        PostingPolicy(authRepository, Constants.REQUIRE_VERIFIED_EMAIL_TO_POST)
    }

    /** For short background work that must finish even if the screen that started it closes. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var syncedUid: String? = null

    // ---------- Notifications (Feature 8) ----------

    /** Counts visible activities; registered by [CampusConnectApp]. */
    val foregroundTracker = ForegroundTracker()

    val systemNotifier: SystemNotifier by lazy { SystemNotifier(appContext) }

    val reminderScheduler: ReminderScheduler by lazy { WorkManagerReminderScheduler(appContext) }

    private val reminderReconciler by lazy { ReminderReconciler(eventRepository, authRepository, reminderScheduler) }

    /** The one app-wide listener (new notification items). */
    val notificationWatcher: NotificationWatcher by lazy {
        NotificationWatcher(notificationRepository, systemNotifier, foregroundTracker, appScope)
    }

    private var sessionUid: String? = null

    /**
     * After login and on every app start (MainActivity calls it; repeated calls do nothing):
     * starts the notification listener, (un)subscribes the announcements topic to match the
     * preferences, and reconciles event reminders with the user's registrations.
     */
    fun startSession() {
        val uid = authRepository.currentUserId ?: return
        if (sessionUid == uid) return
        sessionUid = uid
        appScope.launch {
            val prefs = try {
                userRepository.getNotificationPrefs(uid)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                NotificationPrefs() // offline: defaults; corrected next start
            }
            notificationWatcher.start(prefs)
            applyAnnouncementTopic(prefs.announcements)
            try {
                reminderReconciler.reconcile()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("AppContainer", "Reminder reconcile failed (${e.javaClass.simpleName})")
            }
        }
    }

    /** Called when the user changes Notification settings. */
    fun applyNotificationPrefs(prefs: NotificationPrefs) {
        notificationWatcher.prefs = prefs
        applyAnnouncementTopic(prefs.announcements)
    }

    /** Logout: stop the listener, drop reminders, topic and status-bar items, then sign out. */
    fun endSession() {
        notificationWatcher.stop()
        reminderScheduler.cancelAll()
        applyAnnouncementTopic(false)
        systemNotifier.cancelAll()
        ChatPresence.openChatId = null
        sessionUid = null
        syncedUid = null
        authRepository.logout()
    }

    /** FCM exists only with Firebase; the calls are safe (try/catch) on the emulators. */
    private fun applyAnnouncementTopic(subscribed: Boolean) {
        if (isLocal) return
        if (subscribed) AnnouncementTopic.subscribe() else AnnouncementTopic.unsubscribe()
    }

    /**
     * Once per signed-in account and app start: creates or repairs the user's public profile
     * (accounts made before public profiles existed get one). Failures are retried next start.
     */
    fun syncPublicProfileOnce() {
        val uid = authRepository.currentUserId ?: return
        if (syncedUid == uid) return
        syncedUid = uid
        appScope.launch {
            try {
                userRepository.syncPublicProfile(uid, authRepository.isEmailVerified)
            } catch (e: Exception) {
                syncedUid = null
                Log.w("AppContainer", "Public profile sync failed (${e.javaClass.simpleName})")
            }
        }
    }
}

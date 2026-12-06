package com.campusconnect.app

import android.content.Context
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.EventRepository
import com.campusconnect.app.data.repository.NoticeRepository
import com.campusconnect.app.data.repository.SampleDataRepository
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.data.repository.firebase.FirebaseAuthRepository
import com.campusconnect.app.data.repository.firebase.FirebaseEventRepository
import com.campusconnect.app.data.repository.firebase.FirebaseNoticeRepository
import com.campusconnect.app.data.repository.firebase.FirebaseSampleDataRepository
import com.campusconnect.app.data.repository.firebase.FirebaseUserRepository
import com.campusconnect.app.data.repository.local.LocalAuthRepository
import com.campusconnect.app.data.repository.local.LocalEventRepository
import com.campusconnect.app.data.repository.local.LocalNoticeRepository
import com.campusconnect.app.data.repository.local.LocalSampleDataRepository
import com.campusconnect.app.data.repository.local.LocalStore
import com.campusconnect.app.data.repository.local.LocalUserRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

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
}

package com.campusconnect.app

import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.EventRepository
import com.campusconnect.app.data.repository.NoticeRepository
import com.campusconnect.app.data.repository.SampleDataRepository
import com.campusconnect.app.data.repository.UserRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Manual dependency injection: creates each dependency once and shares it.
 * (We deliberately avoid Hilt/Dagger to keep the project simple.)
 *
 * Firestore keeps an offline cache on disk by default on Android,
 * so previously loaded data is still shown when the device is offline.
 */
class AppContainer {

    val auth: FirebaseAuth by lazy {
        FirebaseAuth.getInstance().apply {
            if (FirebaseSetup.usingEmulator) {
                useEmulator(FirebaseSetup.EMULATOR_HOST, FirebaseSetup.AUTH_EMULATOR_PORT)
            }
        }
    }

    val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance().apply {
            if (FirebaseSetup.usingEmulator) {
                useEmulator(FirebaseSetup.EMULATOR_HOST, FirebaseSetup.FIRESTORE_EMULATOR_PORT)
            }
        }
    }

    val userRepository by lazy { UserRepository(firestore) }
    val authRepository by lazy { AuthRepository(auth, userRepository) }
    val noticeRepository by lazy { NoticeRepository(firestore) }
    val eventRepository by lazy { EventRepository(firestore) }
    val sampleDataRepository by lazy { SampleDataRepository(firestore) }
}

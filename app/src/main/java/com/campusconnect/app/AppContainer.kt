package com.campusconnect.app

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
    val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
}

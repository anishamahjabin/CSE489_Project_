package com.campusconnect.app.ui

import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.data.model.User
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.appContainer
import kotlinx.coroutines.flow.catch

/**
 * The signed-in user's own profile, live, shared by MainActivity and the admin screens
 * (activity scope). It drives the suspended screen and the admin role check.
 * asLiveData() stops the listener 5 s after the last observer stops (app in background).
 */
class SessionViewModel(uid: String?, observe: (String) -> kotlinx.coroutines.flow.Flow<User?>) : ViewModel() {

    val user: LiveData<User?> = if (uid == null) {
        MutableLiveData(null)
    } else {
        observe(uid)
            .catch { Log.w("SessionViewModel", "Profile listener failed (${it.javaClass.simpleName})") }
            .asLiveData()
    }

    companion object {
        fun isAdmin(user: User?): Boolean = user != null && user.role == Constants.ROLE_ADMIN && !user.suspended

        val Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                SessionViewModel(c.authRepository.currentUserId, c.userRepository::observeUser)
            }
        }
    }
}

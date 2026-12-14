package com.campusconnect.app.util

import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import com.campusconnect.app.AppContainer
import com.campusconnect.app.CampusConnectApp

/** Gives ViewModel factories access to our manual dependency container. */
fun CreationExtras.appContainer(): AppContainer =
    (this[APPLICATION_KEY] as CampusConnectApp).container

/** The app's [AppContainer] from a Fragment (for app-wide objects such as the notification listener). */
fun Fragment.appContainer(): AppContainer = (requireActivity().application as CampusConnectApp).container

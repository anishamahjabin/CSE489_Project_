package com.campusconnect.app.data.model

/**
 * One emission of a live (real-time) query. [fromCache] = the server has not confirmed it yet
 * (offline, or the first answer from the on-device cache): an empty or missing result may still
 * change, so screens do not show "nothing here" for it. [pendingWrites] = it contains this
 * phone's changes that the server does not have yet (e.g. a conversation just created).
 */
data class Live<out T>(val value: T, val fromCache: Boolean = false, val pendingWrites: Boolean = false)

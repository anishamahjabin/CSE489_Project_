package com.campusconnect.app.util

import java.util.concurrent.atomic.AtomicIntegerArray

/**
 * A tiny "something changed" counter per kind of content. Screens that create, edit or delete
 * items call [bump]; list screens compare [version] in onResume and reload only when it moved,
 * so going back to a long list does not throw away the pages already loaded.
 */
object ContentChanges {
    enum class Topic { LOST_FOUND, LISTINGS, FAVORITES, NOTICES, EVENTS, REPORTS, USERS }

    private val versions = AtomicIntegerArray(Topic.entries.size)

    fun bump(topic: Topic) {
        versions.incrementAndGet(topic.ordinal)
    }

    fun version(topic: Topic): Int = versions.get(topic.ordinal)
}

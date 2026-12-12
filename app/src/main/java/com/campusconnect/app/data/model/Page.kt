package com.campusconnect.app.data.model

/**
 * One page of a longer list. [nextCursor] is an opaque bookmark for the next page
 * (a Firestore document snapshot, or a position in phone-only mode); null = no more pages.
 */
class Page<T>(val items: List<T>, val nextCursor: Any?) {
    val hasMore: Boolean get() = nextCursor != null

    companion object {
        const val DEFAULT_SIZE = 20
    }
}

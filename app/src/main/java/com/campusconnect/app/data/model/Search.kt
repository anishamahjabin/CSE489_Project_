package com.campusconnect.app.data.model

/** Where Search looks: everywhere, or one kind of content (the scope chips). */
enum class SearchScope { ALL, NOTICES, EVENTS, LOST_FOUND, MARKET }

/**
 * Lost & Found filters on the shared filter sheet. Unlike [LostFoundFilter] (the tab, which
 * always shows one type), [type] may be null here: Search can look at lost and found posts together.
 */
data class LostFoundSearchFilter(
    val type: String? = null,
    val category: String? = null,
    val locationName: String? = null
) {
    /** How many filters are set (the number on the "Filters" button). */
    val activeCount: Int
        get() = listOfNotNull(type, category, locationName).size

    /** The list query for one type, with this category and place. */
    fun forType(type: String) = LostFoundFilter(type, category, locationName)
}

/** One search result, with the character ranges of its title that matched the query. */
sealed class SearchResult {
    abstract val id: String
    abstract val titleMatches: List<IntRange>

    data class NoticeResult(val notice: Notice, override val titleMatches: List<IntRange>) : SearchResult() {
        override val id get() = notice.id
    }

    data class EventResult(val event: CampusEvent, override val titleMatches: List<IntRange>) : SearchResult() {
        override val id get() = event.id
    }

    data class LostFoundResult(val post: LostFoundPost, override val titleMatches: List<IntRange>) : SearchResult() {
        override val id get() = post.id
    }

    data class ListingResult(val listing: Listing, override val titleMatches: List<IntRange>) : SearchResult() {
        override val id get() = listing.id
    }
}

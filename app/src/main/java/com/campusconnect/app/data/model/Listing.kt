package com.campusconnect.app.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

/**
 * A Marketplace listing, stored at listings/{id}. Full photos live in listings/{id}/photos/{0..2}.
 *
 * - [priceBdt]: whole taka (৳), 0..[MAX_PRICE_BDT].
 * - [status]: [STATUS_AVAILABLE] ⇄ [STATUS_RESERVED] → [STATUS_SOLD] (final).
 * - [soldToUid]: the buyer chosen by the seller when marking it sold ("" = sold outside the app).
 *   Only that buyer may rate the seller for this listing.
 * - [meetupSpots]: the seller's preferred public places on campus (Constants.CAMPUS_LOCATIONS).
 */
data class Listing(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val priceBdt: Long = 0,
    val negotiable: Boolean = false,
    val condition: String = CONDITION_GOOD,
    val category: String = "",
    val meetupSpots: List<String> = emptyList(),
    val thumbBase64: String = "",
    val photoCount: Int = 0,
    val sellerUid: String = "",
    val sellerName: String = "",
    val status: String = STATUS_AVAILABLE,
    val soldToUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isSold: Boolean get() = status == STATUS_SOLD
    val isReserved: Boolean get() = status == STATUS_RESERVED

    companion object {
        const val STATUS_AVAILABLE = "available"
        const val STATUS_RESERVED = "reserved"
        const val STATUS_SOLD = "sold"
        val STATUSES = listOf(STATUS_AVAILABLE, STATUS_RESERVED, STATUS_SOLD)

        const val CONDITION_NEW = "new"
        const val CONDITION_LIKE_NEW = "like_new"
        const val CONDITION_GOOD = "good"
        const val CONDITION_FAIR = "fair"
        /** Stored values, best first. */
        val CONDITIONS = listOf(CONDITION_NEW, CONDITION_LIKE_NEW, CONDITION_GOOD, CONDITION_FAIR)

        const val MAX_PRICE_BDT = 1_000_000L
    }
}

/** The fields a seller fills in on the create / edit screen. */
data class ListingDraft(
    val title: String,
    val description: String,
    val priceBdt: Long,
    val negotiable: Boolean,
    val condition: String,
    val category: String,
    val meetupSpots: List<String>
)

/** How the Marketplace list is sorted. */
enum class ListingSort { NEWEST, PRICE_LOW_HIGH, PRICE_HIGH_LOW }

/**
 * Marketplace filters (null = any). [minPrice] / [maxPrice] are inclusive bounds in taka.
 * By default only available items are shown; [includeUnavailable] adds reserved and sold ones.
 */
data class ListingFilter(
    val category: String? = null,
    val condition: String? = null,
    val minPrice: Long? = null,
    val maxPrice: Long? = null,
    val includeUnavailable: Boolean = false,
    val sort: ListingSort = ListingSort.NEWEST
) {
    /** The statuses the list shows. */
    val statuses: List<String>
        get() = if (includeUnavailable) Listing.STATUSES else listOf(Listing.STATUS_AVAILABLE)

    /** How many filters differ from the defaults (the number on the "Filters" button). Sort is not a filter. */
    val activeCount: Int
        get() = listOf(category != null, condition != null, minPrice != null || maxPrice != null, includeUnavailable)
            .count { it }

    fun cleared(): ListingFilter = ListingFilter(sort = sort)
}

/**
 * A buyer's rating of a seller, stored at users/{sellerUid}/ratings/{raterUid}_{listingId}
 * (the id makes it one rating per buyer and listing).
 */
data class Rating(
    val stars: Int = 0,
    val comment: String = "",
    val listingId: String = "",
    val raterUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    companion object {
        const val MAX_COMMENT_LENGTH = 300
        fun idFor(raterUid: String, listingId: String) = "${raterUid}_$listingId"
    }
}

/** Someone who chatted with the seller about a listing: a possible buyer when marking it sold. */
data class ChatPartner(val uid: String, val name: String)

package com.campusconnect.app.data.repository

import com.campusconnect.app.data.model.ChatPartner
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.ListingDraft
import com.campusconnect.app.data.model.ListingFilter
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.data.model.Rating
import com.campusconnect.app.util.image.PreparedImages

/** Marketplace listings, their photos, favorites ("Saved") and seller ratings. All functions throw on failure. */
interface MarketplaceRepository {

    /** Listings matching [filter], sorted by [ListingFilter.sort], [Page.DEFAULT_SIZE] at a time. */
    suspend fun getListings(filter: ListingFilter, cursor: Any? = null, pageSize: Int = Page.DEFAULT_SIZE): Page<Listing>

    /** The newest available listings (Home). */
    suspend fun getLatestListings(limit: Int): List<Listing>

    /** [sellerUid]'s listings, newest first. [activeOnly] = available or reserved (public profile). */
    suspend fun getListingsBySeller(
        sellerUid: String,
        activeOnly: Boolean,
        cursor: Any? = null,
        pageSize: Int = Page.DEFAULT_SIZE
    ): Page<Listing>

    suspend fun getListing(id: String): Listing?

    /** The full photos (Base64 JPEG), in order. */
    suspend fun getPhotos(listingId: String): List<String>

    /** Creates a listing with its photos in one batch. */
    suspend fun createListing(draft: ListingDraft, images: PreparedImages): SaveResult

    /** Updates the seller's listing. [images] null = keep the current photos. */
    suspend fun updateListing(id: String, draft: ListingDraft, images: PreparedImages?): SaveResult

    /** Available ⇄ reserved. */
    suspend fun setReserved(listing: Listing, reserved: Boolean)

    /**
     * Marks the listing sold to [buyer] (null = sold outside the app; nobody can rate).
     * The buyer is notified so they can rate the seller.
     */
    suspend fun markSold(listing: Listing, buyer: ChatPartner?)

    /** Deletes the listing and its photos. */
    suspend fun deleteListing(id: String)

    /** People who chatted with the signed-in seller about [listingId] (buyer choices for "Mark as sold"). */
    suspend fun getChatPartners(listingId: String): List<ChatPartner>

    // ----- Favorites (users/{uid}/favorites) -----

    /** Ids of the signed-in user's saved listings (at most [MAX_FAVORITES]). */
    suspend fun getFavoriteIds(): Set<String>

    suspend fun setFavorite(listingId: String, favorite: Boolean)

    /** Saved listings, most recently saved first. Listings deleted since are skipped. */
    suspend fun getFavoriteListings(cursor: Any? = null, pageSize: Int = Page.DEFAULT_SIZE): Page<Listing>

    // ----- Ratings (users/{sellerUid}/ratings) -----

    /** The signed-in buyer's rating for [listing], or null if they have not rated it. */
    suspend fun getMyRating(listing: Listing): Rating?

    /**
     * The buyer rates the seller once: writes the rating and adds it to the seller's
     * ratingSum/ratingCount in ONE transaction, then notifies the seller.
     */
    suspend fun rateSeller(listing: Listing, stars: Int, comment: String)

    companion object {
        const val MAX_FAVORITES = 500
    }
}

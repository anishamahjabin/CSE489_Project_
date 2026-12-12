package com.campusconnect.app.testutil

import com.campusconnect.app.data.model.ChatPartner
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.ListingDraft
import com.campusconnect.app.data.model.ListingFilter
import com.campusconnect.app.data.model.ListingSort
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.data.model.Rating
import com.campusconnect.app.data.repository.MarketplaceRepository
import com.campusconnect.app.data.repository.SaveResult
import com.campusconnect.app.util.image.PreparedImages

/** In-memory [MarketplaceRepository] for ViewModel tests. [currentUid] plays the signed-in user. */
class FakeMarketplaceRepository(var currentUid: String = "me") : MarketplaceRepository {

    val listings = linkedMapOf<String, Listing>()
    val photos = mutableMapOf<String, List<String>>()
    val favorites = linkedSetOf<String>()
    /** sellerUid -> ratingId -> rating */
    val ratings = mutableMapOf<String, MutableMap<String, Rating>>()
    val chatPartners = mutableMapOf<String, List<ChatPartner>>()

    /** Set to make the next calls fail. */
    var failWith: Exception? = null
    /** Set to make only getMyRating fail (offline, not cached). */
    var failRatingReadsWith: Exception? = null
    /** Set to make only setFavorite fail. */
    var failFavoritesWith: Exception? = null
    /** Called when a rating is stored (the test updates the seller's public profile). */
    var onRated: (sellerUid: String, stars: Int) -> Unit = { _, _ -> }

    val requestedFilters = mutableListOf<ListingFilter>()
    var created: Pair<ListingDraft, PreparedImages>? = null
    var updated: Triple<String, ListingDraft, PreparedImages?>? = null
    var soldTo: ChatPartner? = null
    var confirmSaves = true

    private fun maybeFail() {
        failWith?.let { throw it }
    }

    private fun <T> page(all: List<T>, cursor: Any?, pageSize: Int): Page<T> {
        val start = cursor as? Int ?: 0
        val items = all.drop(start).take(pageSize)
        val next = start + items.size
        return Page(items, if (next < all.size) next else null)
    }

    override suspend fun getListings(filter: ListingFilter, cursor: Any?, pageSize: Int): Page<Listing> {
        requestedFilters += filter
        maybeFail()
        val matching = listings.values
            .filter { it.status in filter.statuses }
            .filter { filter.category == null || it.category == filter.category }
            .filter { filter.condition == null || it.condition == filter.condition }
            .filter { filter.minPrice == null || it.priceBdt >= filter.minPrice }
            .filter { filter.maxPrice == null || it.priceBdt <= filter.maxPrice }
        val sorted = when (filter.sort) {
            ListingSort.NEWEST -> matching
            ListingSort.PRICE_LOW_HIGH -> matching.sortedBy { it.priceBdt }
            ListingSort.PRICE_HIGH_LOW -> matching.sortedByDescending { it.priceBdt }
        }
        return page(sorted, cursor, pageSize)
    }

    override suspend fun getLatestListings(limit: Int): List<Listing> =
        listings.values.filter { it.status == Listing.STATUS_AVAILABLE }.take(limit)

    override suspend fun getListingsBySeller(sellerUid: String, activeOnly: Boolean, cursor: Any?, pageSize: Int): Page<Listing> {
        maybeFail()
        val all = listings.values.filter { it.sellerUid == sellerUid && (!activeOnly || !it.isSold) }
        return page(all, cursor, pageSize)
    }

    override suspend fun getListing(id: String): Listing? {
        maybeFail()
        return listings[id]
    }

    override suspend fun getPhotos(listingId: String): List<String> = photos[listingId].orEmpty()

    override suspend fun createListing(draft: ListingDraft, images: PreparedImages): SaveResult {
        maybeFail()
        created = draft to images
        val id = "new-${listings.size + 1}"
        listings[id] = Listing(id = id, title = draft.title, priceBdt = draft.priceBdt, sellerUid = currentUid)
        return SaveResult(id, confirmSaves)
    }

    override suspend fun updateListing(id: String, draft: ListingDraft, images: PreparedImages?): SaveResult {
        maybeFail()
        updated = Triple(id, draft, images)
        return SaveResult(id, confirmSaves)
    }

    override suspend fun setReserved(listing: Listing, reserved: Boolean) {
        maybeFail()
        listings[listing.id] = listing.copy(status = if (reserved) Listing.STATUS_RESERVED else Listing.STATUS_AVAILABLE)
    }

    override suspend fun markSold(listing: Listing, buyer: ChatPartner?) {
        maybeFail()
        soldTo = buyer
        listings[listing.id] = listing.copy(status = Listing.STATUS_SOLD, soldToUid = buyer?.uid.orEmpty())
    }

    override suspend fun deleteListing(id: String) {
        maybeFail()
        listings.remove(id)
    }

    override suspend fun getChatPartners(listingId: String): List<ChatPartner> {
        maybeFail()
        return chatPartners[listingId].orEmpty()
    }

    override suspend fun getFavoriteIds(): Set<String> {
        maybeFail()
        return favorites.toSet()
    }

    override suspend fun setFavorite(listingId: String, favorite: Boolean) {
        maybeFail()
        failFavoritesWith?.let { throw it }
        if (favorite) favorites += listingId else favorites -= listingId
    }

    override suspend fun getFavoriteListings(cursor: Any?, pageSize: Int): Page<Listing> {
        maybeFail()
        return page(favorites.reversed().mapNotNull { listings[it] }, cursor, pageSize)
    }

    override suspend fun getMyRating(listing: Listing): Rating? {
        maybeFail()
        failRatingReadsWith?.let { throw it }
        return ratings[listing.sellerUid]?.get(Rating.idFor(currentUid, listing.id))
    }

    override suspend fun rateSeller(listing: Listing, stars: Int, comment: String) {
        maybeFail()
        val forSeller = ratings.getOrPut(listing.sellerUid) { mutableMapOf() }
        val id = Rating.idFor(currentUid, listing.id)
        if (id in forSeller) return
        forSeller[id] = Rating(stars = stars, comment = comment, listingId = listing.id, raterUid = currentUid)
        onRated(listing.sellerUid, stars)
    }
}

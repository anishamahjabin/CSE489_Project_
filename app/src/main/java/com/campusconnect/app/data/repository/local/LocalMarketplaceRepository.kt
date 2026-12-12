package com.campusconnect.app.data.repository.local

import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.model.ChatPartner
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.ListingDraft
import com.campusconnect.app.data.model.ListingFilter
import com.campusconnect.app.data.model.ListingSort
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.data.model.Rating
import com.campusconnect.app.data.model.Routes
import com.campusconnect.app.data.repository.MarketplaceRepository
import com.campusconnect.app.data.repository.NotificationTexts
import com.campusconnect.app.data.repository.SaveResult
import com.campusconnect.app.util.image.PreparedImages
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * Phone-only [MarketplaceRepository]. Each listing is one JSON object in [LocalStore] with its
 * photos inside; favorites are "favorites" → {uid: {listingId: savedAt}} and ratings are
 * "ratings" → {sellerUid: {ratingId: {...}}}. The rating and the seller's totals change in one
 * [LocalStore.update], like the Firestore transaction.
 */
class LocalMarketplaceRepository(
    private val store: LocalStore,
    private val texts: NotificationTexts
) : MarketplaceRepository {

    private fun requireUid(): String = store.sessionUid ?: throw IllegalStateException("Not signed in")

    private fun allListings(data: JSONObject): List<Listing> =
        data.entries(LocalStore.LISTINGS).map { (id, json) -> json.toListing(id) }

    override suspend fun getListings(filter: ListingFilter, cursor: Any?, pageSize: Int): Page<Listing> =
        store.read { data ->
            val matching = allListings(data)
                .filter { it.status in filter.statuses }
                .filter { filter.category == null || it.category == filter.category }
                .filter { filter.condition == null || it.condition == filter.condition }
                .filter { filter.minPrice == null || it.priceBdt >= filter.minPrice }
                .filter { filter.maxPrice == null || it.priceBdt <= filter.maxPrice }
            val sorted = when (filter.sort) {
                ListingSort.NEWEST -> matching.sortedByDescending { it.createdAt }
                ListingSort.PRICE_LOW_HIGH -> matching.sortedBy { it.priceBdt }
                ListingSort.PRICE_HIGH_LOW -> matching.sortedByDescending { it.priceBdt }
            }
            pageOf(sorted, cursor, pageSize)
        }

    override suspend fun getLatestListings(limit: Int): List<Listing> = store.read { data ->
        allListings(data).filter { it.status == Listing.STATUS_AVAILABLE }.sortedByDescending { it.createdAt }.take(limit)
    }

    override suspend fun getListingsBySeller(sellerUid: String, activeOnly: Boolean, cursor: Any?, pageSize: Int): Page<Listing> =
        store.read { data ->
            val list = allListings(data)
                .filter { it.sellerUid == sellerUid && (!activeOnly || !it.isSold) }
                .sortedByDescending { it.createdAt }
            pageOf(list, cursor, pageSize)
        }

    override suspend fun getListing(id: String): Listing? = store.read { data ->
        data.optJSONObject(LocalStore.LISTINGS)?.optJSONObject(id)?.toListing(id)
    }

    override suspend fun getPhotos(listingId: String): List<String> = store.read { data ->
        val photos = data.optJSONObject(LocalStore.LISTINGS)?.optJSONObject(listingId)?.optJSONArray(PHOTOS)
            ?: return@read emptyList()
        (0 until photos.length()).map { photos.getString(it) }
    }

    override suspend fun createListing(draft: ListingDraft, images: PreparedImages): SaveResult {
        val uid = requireUid()
        val id = UUID.randomUUID().toString()
        store.update { data ->
            val now = System.currentTimeMillis()
            val json = JSONObject()
                .put("sellerUid", uid)
                .put("sellerName", userName(data, uid))
                .put("status", Listing.STATUS_AVAILABLE)
                .put("soldToUid", "")
                .put("createdAt", now)
            applyDraft(json, draft, now)
            applyImages(json, images)
            data.section(LocalStore.LISTINGS).put(id, json)
        }
        return SaveResult(id, confirmed = true)
    }

    override suspend fun updateListing(id: String, draft: ListingDraft, images: PreparedImages?): SaveResult {
        store.update { data ->
            val json = ownListing(data, id)
            check(json.optString("status") != Listing.STATUS_SOLD) { "Sold listings cannot be edited" }
            applyDraft(json, draft, System.currentTimeMillis())
            if (images != null) applyImages(json, images)
        }
        return SaveResult(id, confirmed = true)
    }

    override suspend fun setReserved(listing: Listing, reserved: Boolean) {
        store.update { data ->
            val json = ownListing(data, listing.id)
            check(json.optString("status") != Listing.STATUS_SOLD) { "Already sold" }
            json.put("status", if (reserved) Listing.STATUS_RESERVED else Listing.STATUS_AVAILABLE)
                .put("updatedAt", System.currentTimeMillis())
        }
    }

    override suspend fun markSold(listing: Listing, buyer: ChatPartner?) {
        val uid = requireUid()
        store.update { data ->
            val json = ownListing(data, listing.id)
            check(json.optString("status") != Listing.STATUS_SOLD) { "Already sold" }
            json.put("status", Listing.STATUS_SOLD)
                .put("soldToUid", buyer?.uid.orEmpty())
                .put("updatedAt", System.currentTimeMillis())
            if (buyer != null) {
                val text = texts.listingSold(listing.title, listing.sellerName)
                LocalNotifications.add(data, uid, buyer.uid, AppNotification.Types.LISTING_SOLD,
                    text.title, text.body, Routes.LISTING, mapOf(Routes.ARG_ID to listing.id))
            }
        }
    }

    override suspend fun deleteListing(id: String) {
        store.update { data ->
            ownListing(data, id)
            data.section(LocalStore.LISTINGS).remove(id)
        }
    }

    override suspend fun getChatPartners(listingId: String): List<ChatPartner> {
        val uid = requireUid()
        return store.read { data ->
            data.entries(LocalStore.CHATS)
                .map { it.second }
                .filter { it.optString("contextType") == CONTEXT_LISTING && it.optString("contextId") == listingId }
                .mapNotNull { chat ->
                    val ids = chat.optJSONArray("participantIds") ?: return@mapNotNull null
                    val participants = (0 until ids.length()).map { ids.getString(it) }
                    if (uid !in participants) return@mapNotNull null
                    val other = participants.firstOrNull { it != uid } ?: return@mapNotNull null
                    ChatPartner(other, chat.optJSONObject("participantNames")?.optString(other).orEmpty())
                }
                .distinctBy { it.uid }
        }
    }

    override suspend fun getFavoriteIds(): Set<String> {
        val uid = requireUid()
        return store.read { data ->
            data.optJSONObject(FAVORITES)?.optJSONObject(uid)?.keys()?.asSequence()?.toSet().orEmpty()
        }
    }

    override suspend fun setFavorite(listingId: String, favorite: Boolean) {
        val uid = requireUid()
        store.update { data ->
            val mine = data.section(FAVORITES).section(uid)
            if (favorite) mine.put(listingId, System.currentTimeMillis()) else mine.remove(listingId)
        }
    }

    override suspend fun getFavoriteListings(cursor: Any?, pageSize: Int): Page<Listing> {
        val uid = requireUid()
        return store.read { data ->
            val mine = data.optJSONObject(FAVORITES)?.optJSONObject(uid) ?: JSONObject()
            val listings = data.optJSONObject(LocalStore.LISTINGS)
            // Saved listings that still exist, most recently saved first.
            val saved = mine.keys().asSequence().toList()
                .sortedByDescending { mine.optLong(it) }
                .mapNotNull { id -> listings?.optJSONObject(id)?.toListing(id) }
            pageOf(saved, cursor, pageSize)
        }
    }

    override suspend fun getMyRating(listing: Listing): Rating? {
        val uid = requireUid()
        return store.read { data ->
            data.optJSONObject(RATINGS)?.optJSONObject(listing.sellerUid)
                ?.optJSONObject(Rating.idFor(uid, listing.id))?.toRating()
        }
    }

    override suspend fun rateSeller(listing: Listing, stars: Int, comment: String) {
        val uid = requireUid()
        store.update { data ->
            val json = data.optJSONObject(LocalStore.LISTINGS)?.optJSONObject(listing.id)
                ?: throw NoSuchElementException("Listing not found")
            check(json.optString("status") == Listing.STATUS_SOLD && json.optString("soldToUid") == uid) {
                "Only the buyer can rate"
            }
            val ratingId = Rating.idFor(uid, listing.id)
            val sellerRatings = data.section(RATINGS).section(listing.sellerUid)
            if (sellerRatings.has(ratingId)) return@update // already rated
            sellerRatings.put(ratingId, JSONObject()
                .put("stars", stars)
                .put("comment", comment.trim())
                .put("listingId", listing.id)
                .put("raterUid", uid)
                .put("createdAt", System.currentTimeMillis()))
            val seller = data.section(LocalStore.USERS).optJSONObject(listing.sellerUid)
            seller?.put("ratingSum", seller.optLong("ratingSum") + stars)
                ?.put("ratingCount", seller.optLong("ratingCount") + 1)
            val text = texts.ratingReceived(listing.title, userName(data, uid), stars)
            LocalNotifications.add(data, uid, listing.sellerUid, AppNotification.Types.RATING_RECEIVED,
                text.title, text.body, Routes.PROFILE, mapOf(Routes.ARG_ID to listing.sellerUid))
        }
    }

    private fun userName(data: JSONObject, uid: String): String =
        data.optJSONObject(LocalStore.USERS)?.optJSONObject(uid)?.optString("name").orEmpty()

    /** The signed-in user's listing [id] (throws if it does not exist or belongs to someone else). */
    private fun ownListing(data: JSONObject, id: String): JSONObject {
        val json = data.section(LocalStore.LISTINGS).optJSONObject(id) ?: throw NoSuchElementException("Listing not found")
        check(json.optString("sellerUid") == requireUid()) { "Not your listing" }
        return json
    }

    private fun applyDraft(json: JSONObject, draft: ListingDraft, now: Long) {
        json.put("title", draft.title.trim())
            .put("description", draft.description.trim())
            .put("priceBdt", draft.priceBdt)
            .put("negotiable", draft.negotiable)
            .put("condition", draft.condition)
            .put("category", draft.category)
            .put("meetupSpots", JSONArray(draft.meetupSpots))
            .put("updatedAt", now)
    }

    private fun applyImages(json: JSONObject, images: PreparedImages) {
        json.put("thumbBase64", images.thumbBase64)
            .put("photoCount", images.photoCount)
            .put(PHOTOS, JSONArray(images.photosBase64))
    }

    private companion object {
        const val PHOTOS = "photos"
        const val FAVORITES = "favorites"
        const val RATINGS = "ratings"
        const val CONTEXT_LISTING = "listing"
    }
}

/** One page of an in-memory list; the cursor is the position of the next item. */
internal fun <T> pageOf(all: List<T>, cursor: Any?, pageSize: Int): Page<T> {
    val start = cursor as? Int ?: 0
    val items = all.drop(start).take(pageSize)
    val next = start + items.size
    return Page(items, if (next < all.size) next else null)
}

internal fun JSONObject.toListing(id: String): Listing {
    val spots = optJSONArray("meetupSpots")
    return Listing(
        id = id, title = optString("title"), description = optString("description"),
        priceBdt = optLong("priceBdt"), negotiable = optBoolean("negotiable"),
        condition = optString("condition", Listing.CONDITION_GOOD), category = optString("category"),
        meetupSpots = if (spots == null) emptyList() else (0 until spots.length()).map { spots.getString(it) },
        thumbBase64 = optString("thumbBase64"), photoCount = optInt("photoCount"),
        sellerUid = optString("sellerUid"), sellerName = optString("sellerName"),
        status = optString("status", Listing.STATUS_AVAILABLE), soldToUid = optString("soldToUid"),
        createdAt = time("createdAt"), updatedAt = time("updatedAt")
    )
}

internal fun JSONObject.toRating() = Rating(
    stars = optInt("stars"), comment = optString("comment"), listingId = optString("listingId"),
    raterUid = optString("raterUid"), createdAt = time("createdAt")
)

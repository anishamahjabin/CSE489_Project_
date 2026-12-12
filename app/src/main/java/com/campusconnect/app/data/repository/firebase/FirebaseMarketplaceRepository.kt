package com.campusconnect.app.data.repository.firebase

import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.model.ChatPartner
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.ListingDraft
import com.campusconnect.app.data.model.ListingFilter
import com.campusconnect.app.data.model.ListingSort
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.data.model.Rating
import com.campusconnect.app.data.model.Routes
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.MarketplaceRepository
import com.campusconnect.app.data.repository.NotificationTexts
import com.campusconnect.app.data.repository.SaveResult
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.data.repository.firebase.NotificationWrites.addNotification
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.image.ImageLimits
import com.campusconnect.app.util.image.PreparedImages
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

/**
 * [MarketplaceRepository] backed by Firestore: listings (+ photos), users/{uid}/favorites
 * and users/{sellerUid}/ratings. Writes use awaitOrQueuedOffline (see FirebaseLostFoundRepository);
 * the rating is a transaction, which needs a connection.
 */
class FirebaseMarketplaceRepository(
    private val firestore: FirebaseFirestore,
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val texts: NotificationTexts
) : MarketplaceRepository {

    private val listings get() = firestore.collection(Constants.COLLECTION_LISTINGS)
    private fun photos(id: String) = listings.document(id).collection(Constants.COLLECTION_PHOTOS)
    private fun favorites(uid: String) =
        firestore.collection(Constants.COLLECTION_USERS).document(uid).collection(Constants.COLLECTION_FAVORITES)
    private fun ratings(sellerUid: String) =
        firestore.collection(Constants.COLLECTION_USERS).document(sellerUid).collection(Constants.COLLECTION_RATINGS)

    private fun requireUid(): String = authRepository.currentUserId ?: throw IllegalStateException("Not signed in")

    /**
     * Every filter runs on the server: status (in), category and condition (==), the price
     * range, and the sort. The composite indexes are in firestore.indexes.json.
     */
    override suspend fun getListings(filter: ListingFilter, cursor: Any?, pageSize: Int): Page<Listing> {
        var query: Query = listings.whereIn(FIELD_STATUS, filter.statuses)
        filter.category?.let { query = query.whereEqualTo(FIELD_CATEGORY, it) }
        filter.condition?.let { query = query.whereEqualTo(FIELD_CONDITION, it) }
        filter.minPrice?.let { query = query.whereGreaterThanOrEqualTo(FIELD_PRICE, it) }
        filter.maxPrice?.let { query = query.whereLessThanOrEqualTo(FIELD_PRICE, it) }
        query = when (filter.sort) {
            ListingSort.NEWEST -> query.orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING)
            ListingSort.PRICE_LOW_HIGH -> query.orderBy(FIELD_PRICE, Query.Direction.ASCENDING)
            ListingSort.PRICE_HIGH_LOW -> query.orderBy(FIELD_PRICE, Query.Direction.DESCENDING)
        }
        return page(query, cursor, pageSize)
    }

    override suspend fun getLatestListings(limit: Int): List<Listing> =
        listings.whereIn(FIELD_STATUS, listOf(Listing.STATUS_AVAILABLE))
            .orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING)
            .limit(limit.toLong())
            .get().await()
            .documents.mapNotNull { it.toObject(Listing::class.java) }

    override suspend fun getListingsBySeller(sellerUid: String, activeOnly: Boolean, cursor: Any?, pageSize: Int): Page<Listing> {
        var query: Query = listings.whereEqualTo(FIELD_SELLER, sellerUid)
        if (activeOnly) query = query.whereIn(FIELD_STATUS, listOf(Listing.STATUS_AVAILABLE, Listing.STATUS_RESERVED))
        return page(query.orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING), cursor, pageSize)
    }

    private suspend fun page(query: Query, cursor: Any?, pageSize: Int): Page<Listing> {
        var q = query.limit(pageSize.toLong())
        if (cursor is DocumentSnapshot) q = q.startAfter(cursor)
        val snapshot = q.get().await()
        if (cursor == null) snapshot.requireServerOrCache()
        val items = snapshot.documents.mapNotNull { it.toObject(Listing::class.java) }
        return Page(items, if (snapshot.size() < pageSize) null else snapshot.documents.last())
    }

    override suspend fun getListing(id: String): Listing? =
        listings.document(id).get().await().toObject(Listing::class.java)

    override suspend fun getPhotos(listingId: String): List<String> =
        photos(listingId).orderBy(PhotoWrites.FIELD_INDEX).get().await()
            .documents.mapNotNull { it.getString(PhotoWrites.FIELD_DATA) }

    override suspend fun createListing(draft: ListingDraft, images: PreparedImages): SaveResult {
        val uid = requireUid()
        val sellerName = userRepository.getUser(uid)?.name.orEmpty()
        val ref = listings.document()
        val batch = firestore.batch()
        batch.set(ref, draftFields(draft) + mapOf(
            FIELD_SELLER to uid,
            "sellerName" to sellerName,
            FIELD_STATUS to Listing.STATUS_AVAILABLE,
            FIELD_SOLD_TO to "",
            "thumbBase64" to images.thumbBase64,
            "photoCount" to images.photoCount,
            Constants.FIELD_CREATED_AT to FieldValue.serverTimestamp(),
            FIELD_UPDATED_AT to FieldValue.serverTimestamp()
        ))
        PhotoWrites.write(batch, ref, images, previousCount = 0)
        return SaveResult(ref.id, batch.commit().awaitOrQueuedOffline())
    }

    override suspend fun updateListing(id: String, draft: ListingDraft, images: PreparedImages?): SaveResult {
        val ref = listings.document(id)
        val previousCount = if (images != null) getListing(id)?.photoCount ?: ImageLimits.MAX_PHOTOS else 0
        val fields = draftFields(draft).toMutableMap()
        fields[FIELD_UPDATED_AT] = FieldValue.serverTimestamp()
        val batch = firestore.batch()
        if (images != null) {
            fields["thumbBase64"] = images.thumbBase64
            fields["photoCount"] = images.photoCount
            PhotoWrites.write(batch, ref, images, previousCount)
        }
        batch.update(ref, fields)
        return SaveResult(id, batch.commit().awaitOrQueuedOffline())
    }

    override suspend fun setReserved(listing: Listing, reserved: Boolean) {
        listings.document(listing.id).update(
            FIELD_STATUS, if (reserved) Listing.STATUS_RESERVED else Listing.STATUS_AVAILABLE,
            FIELD_UPDATED_AT, FieldValue.serverTimestamp()
        ).awaitOrQueuedOffline()
    }

    override suspend fun markSold(listing: Listing, buyer: ChatPartner?) {
        val uid = requireUid()
        val batch = firestore.batch().update(listings.document(listing.id), mapOf(
            FIELD_STATUS to Listing.STATUS_SOLD,
            FIELD_SOLD_TO to buyer?.uid.orEmpty(),
            FIELD_UPDATED_AT to FieldValue.serverTimestamp()
        ))
        if (buyer != null) {
            val text = texts.listingSold(listing.title, listing.sellerName)
            batch.addNotification(firestore, uid, buyer.uid, AppNotification.Types.LISTING_SOLD,
                text.title, text.body, Routes.LISTING, mapOf(Routes.ARG_ID to listing.id))
        }
        batch.commit().awaitOrQueuedOffline()
    }

    override suspend fun deleteListing(id: String) {
        val photoDocs = photos(id).get().await().documents
        val batch = firestore.batch()
        photoDocs.forEach { batch.delete(it.reference) }
        batch.delete(listings.document(id))
        batch.commit().awaitOrQueuedOffline()
    }

    /**
     * The seller is a participant of every chat about their listing, so this query only
     * returns chats the rules let them read (participantIds array-contains the caller).
     */
    override suspend fun getChatPartners(listingId: String): List<ChatPartner> {
        val uid = requireUid()
        return firestore.collection(Constants.COLLECTION_CHATS)
            .whereArrayContains("participantIds", uid)
            .whereEqualTo("contextType", CONTEXT_LISTING)
            .whereEqualTo("contextId", listingId)
            .get().await()
            .documents.mapNotNull { doc ->
                @Suppress("UNCHECKED_CAST")
                val ids = doc.get("participantIds") as? List<String> ?: return@mapNotNull null
                @Suppress("UNCHECKED_CAST")
                val names = doc.get("participantNames") as? Map<String, String> ?: emptyMap()
                val other = ids.firstOrNull { it != uid } ?: return@mapNotNull null
                ChatPartner(other, names[other].orEmpty())
            }
            .distinctBy { it.uid }
    }

    override suspend fun getFavoriteIds(): Set<String> =
        favorites(requireUid()).limit(MarketplaceRepository.MAX_FAVORITES.toLong())
            .get().await().documents.map { it.id }.toSet()

    override suspend fun setFavorite(listingId: String, favorite: Boolean) {
        val ref = favorites(requireUid()).document(listingId)
        val task = if (favorite) {
            ref.set(mapOf("listingId" to listingId, Constants.FIELD_CREATED_AT to FieldValue.serverTimestamp()))
        } else {
            ref.delete()
        }
        task.awaitOrQueuedOffline()
    }

    override suspend fun getFavoriteListings(cursor: Any?, pageSize: Int): Page<Listing> {
        var query = favorites(requireUid())
            .orderBy(Constants.FIELD_CREATED_AT, Query.Direction.DESCENDING)
            .limit(pageSize.toLong())
        if (cursor is DocumentSnapshot) query = query.startAfter(cursor)
        val saved = query.get().await()
        val ids = saved.documents.map { it.id }
        val byId = if (ids.isEmpty()) emptyMap() else {
            // At most 20 ids per page; whereIn allows 30.
            listings.whereIn(FieldPath.documentId(), ids).get().await()
                .documents.mapNotNull { it.toObject(Listing::class.java) }.associateBy { it.id }
        }
        val next = if (saved.size() < pageSize) null else saved.documents.last()
        return Page(ids.mapNotNull { byId[it] }, next)
    }

    override suspend fun getMyRating(listing: Listing): Rating? =
        ratings(listing.sellerUid).document(Rating.idFor(requireUid(), listing.id))
            .get().await().toObject(Rating::class.java)

    override suspend fun rateSeller(listing: Listing, stars: Int, comment: String) {
        val uid = requireUid()
        check(listing.isSold && listing.soldToUid == uid) { "Only the buyer can rate" }
        val raterName = userRepository.getUser(uid)?.name.orEmpty()
        val ratingId = Rating.idFor(uid, listing.id)
        val ratingRef = ratings(listing.sellerUid).document(ratingId)
        val profileRef = firestore.collection(Constants.COLLECTION_PUBLIC_PROFILES).document(listing.sellerUid)
        val text = texts.ratingReceived(listing.title, raterName, stars)
        firestore.runTransaction { tx ->
            val profile = tx.get(profileRef)
            if (tx.get(ratingRef).exists()) return@runTransaction // already rated: nothing to do
            tx.set(ratingRef, mapOf(
                "stars" to stars,
                "comment" to comment.trim(),
                "listingId" to listing.id,
                "raterUid" to uid,
                Constants.FIELD_CREATED_AT to FieldValue.serverTimestamp()
            ))
            // The rules check that the sum grows by exactly these stars and the count by one.
            tx.update(profileRef, mapOf(
                "ratingSum" to (profile.getLong("ratingSum") ?: 0L) + stars,
                "ratingCount" to (profile.getLong("ratingCount") ?: 0L) + 1,
                "lastRatingId" to ratingId
            ))
            tx.set(NotificationWrites.newItem(firestore, listing.sellerUid), NotificationWrites.data(
                uid, AppNotification.Types.RATING_RECEIVED, text.title, text.body,
                Routes.PROFILE, mapOf(Routes.ARG_ID to listing.sellerUid)
            ))
        }.await()
    }

    /** The fields the seller can edit. */
    private fun draftFields(draft: ListingDraft): Map<String, Any> = mapOf(
        "title" to draft.title.trim(),
        "description" to draft.description.trim(),
        FIELD_PRICE to draft.priceBdt,
        "negotiable" to draft.negotiable,
        FIELD_CONDITION to draft.condition,
        FIELD_CATEGORY to draft.category,
        "meetupSpots" to draft.meetupSpots
    )

    private companion object {
        const val FIELD_STATUS = "status"
        const val FIELD_CATEGORY = "category"
        const val FIELD_CONDITION = "condition"
        const val FIELD_PRICE = "priceBdt"
        const val FIELD_SELLER = "sellerUid"
        const val FIELD_SOLD_TO = "soldToUid"
        const val FIELD_UPDATED_AT = "updatedAt"
        const val CONTEXT_LISTING = "listing"
    }
}

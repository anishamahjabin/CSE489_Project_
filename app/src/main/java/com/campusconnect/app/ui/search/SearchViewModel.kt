package com.campusconnect.app.ui.search

import androidx.annotation.StringRes
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.ListingFilter
import com.campusconnect.app.data.model.ListingSort
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.data.model.LostFoundSearchFilter
import com.campusconnect.app.data.model.SearchResult
import com.campusconnect.app.data.model.SearchScope
import com.campusconnect.app.data.repository.EventRepository
import com.campusconnect.app.data.repository.LostFoundRepository
import com.campusconnect.app.data.repository.MarketplaceRepository
import com.campusconnect.app.data.repository.NoticeRepository
import com.campusconnect.app.data.repository.RecentSearchRepository
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.market.MarketUi
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.SearchEngine
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Global search: the query, the scope chips (All | Notices | Events | Lost & Found | Market),
 * the shared Lost & Found and Market filters, and recent searches.
 *
 * Firestore cannot search text, so for each kind of content the ViewModel reads a window of at
 * most [WINDOW] recent documents, with the filters Firestore CAN apply (type, category, place,
 * condition, price, availability, sort), and [SearchEngine] ranks them on the phone. A window is
 * read once and kept while the screen lives, so typing only re-ranks what is already loaded.
 *
 * Everything the user chose is in [SavedStateHandle], so rotation and process death keep it.
 */
@OptIn(FlowPreview::class)
class SearchViewModel(
    private val notices: NoticeRepository,
    private val events: EventRepository,
    private val lostFound: LostFoundRepository,
    private val market: MarketplaceRepository,
    private val recentSearches: RecentSearchRepository,
    private val savedState: SavedStateHandle
) : ViewModel() {

    /** One line of the result list. */
    sealed class Row {
        /** A section title ("Events · 4") with "See all" when it shows only the top results. */
        data class Header(val scope: SearchScope, val count: Int, val showSeeAll: Boolean) : Row()
        data class Item(val result: SearchResult) : Row()
    }

    /** What the bar above the results shows: the scope, and the filter button for it. */
    data class Controls(
        val scope: SearchScope,
        /** Lost & Found and Market have a filter sheet. */
        val hasFilters: Boolean,
        val filterCount: Int,
        /** Market only: null = best match. */
        val sort: ListingSort?
    )

    /** The parts of a search that need new windows or a new ranking. */
    private data class Request(
        val scope: SearchScope,
        val lostFoundFilter: LostFoundSearchFilter,
        val listingFilter: ListingFilter,
        val sort: ListingSort?
    )

    private val typed = MutableStateFlow(savedState[KEY_QUERY] ?: "")
    private val request = MutableStateFlow(loadRequest())
    private val reload = MutableStateFlow(0)

    /** Loaded windows by kind and filters; cleared by Retry. */
    private val windows = mutableMapOf<Any, List<Any>>()
    /** The ranked results of the last search, and how many of them are shown (paging by 20). */
    private var lastResults: Map<SearchScope, List<SearchResult>> = emptyMap()
    private var visibleCount = PAGE_SIZE

    private val _state = MutableLiveData<UiState<List<Row>>?>(null)
    /** Null while the query is blank: the screen shows recent searches instead. */
    val state: LiveData<UiState<List<Row>>?> = _state

    private val _recent = MutableLiveData<List<String>>(emptyList())
    val recent: LiveData<List<String>> = _recent

    private val _controls = MutableLiveData(controlsFor(request.value))
    val controls: LiveData<Controls> = _controls

    val query: String get() = typed.value
    val scope: SearchScope get() = request.value.scope
    val lostFoundFilter: LostFoundSearchFilter get() = request.value.lostFoundFilter
    val listingFilter: ListingFilter get() = request.value.listingFilter

    init {
        viewModelScope.launch { _recent.value = runCatching { recentSearches.load() }.getOrDefault(emptyList()) }
        viewModelScope.launch {
            val query = typed
                .map { it.trim() }
                .debounce { if (it.isEmpty()) 0L else DEBOUNCE_MS }
                .distinctUntilChanged()
            combine(query, request, reload) { q, r, _ -> q to r }.collectLatest { (q, r) -> performSearch(q, r) }
        }
    }

    fun setQuery(value: String) {
        if (value == typed.value) return
        savedState[KEY_QUERY] = value
        typed.value = value
    }

    /** A recent search was tapped: search it again (it moves to the top of the list). */
    fun useRecent(value: String) {
        setQuery(value)
        remember()
    }

    /** The user pressed Search on the keyboard or opened a result: remember the query. */
    fun remember() {
        val value = typed.value
        if (value.isBlank()) return
        viewModelScope.launch {
            runCatching { recentSearches.add(value) }.onSuccess { _recent.value = it }
        }
    }

    fun clearRecent() {
        _recent.value = emptyList()
        viewModelScope.launch { runCatching { recentSearches.clear() } }
    }

    fun setScope(value: SearchScope) = update { it.copy(scope = value) }

    fun setLostFoundFilter(value: LostFoundSearchFilter) = update { it.copy(lostFoundFilter = value) }

    fun setListingFilter(value: ListingFilter) = update { it.copy(listingFilter = value) }

    fun setSort(value: ListingSort?) = update { it.copy(sort = value) }

    /** Clears the current scope's filters (empty state action). */
    fun clearFilters() = update {
        it.copy(lostFoundFilter = LostFoundSearchFilter(), listingFilter = it.listingFilter.cleared(), sort = null)
    }

    /** Shows the next [PAGE_SIZE] results of a one-scope search (the list reached its end). */
    fun loadMore() {
        val all = lastResults[scope] ?: return
        if (scope == SearchScope.ALL || visibleCount >= all.size) return
        visibleCount += PAGE_SIZE
        publish()
    }

    fun retry() {
        windows.clear()
        reload.value++
    }

    private fun update(change: (Request) -> Request) {
        val next = change(request.value)
        if (next == request.value) return
        saveRequest(next)
        _controls.value = controlsFor(next)
        request.value = next
    }

    private suspend fun performSearch(query: String, request: Request) {
        if (query.isEmpty()) {
            lastResults = emptyMap()
            _state.value = null
            return
        }
        visibleCount = PAGE_SIZE
        if (!hasWindows(request)) _state.value = UiState.Loading
        try {
            lastResults = search(query, request)
            publish()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            lastResults = emptyMap()
            _state.value = UiState.Error(ErrorMessages.forData(e))
        }
    }

    /** Ranks every kind of content the scope includes (windows are loaded in parallel). */
    private suspend fun search(query: String, request: Request): Map<SearchScope, List<SearchResult>> = coroutineScope {
        val all = request.scope == SearchScope.ALL
        val wanted = { kind: SearchScope -> all || request.scope == kind }
        val noticeHits = async { if (wanted(SearchScope.NOTICES)) searchNotices(query) else emptyList() }
        val eventHits = async { if (wanted(SearchScope.EVENTS)) searchEvents(query) else emptyList() }
        val postHits = async {
            if (wanted(SearchScope.LOST_FOUND)) {
                searchPosts(query, if (all) LostFoundSearchFilter() else request.lostFoundFilter)
            } else {
                emptyList()
            }
        }
        val listingHits = async {
            if (wanted(SearchScope.MARKET)) {
                if (all) searchListings(query, ListingFilter(), null) else searchListings(query, request.listingFilter, request.sort)
            } else {
                emptyList()
            }
        }
        mapOf(
            SearchScope.NOTICES to noticeHits.await(),
            SearchScope.EVENTS to eventHits.await(),
            SearchScope.LOST_FOUND to postHits.await(),
            SearchScope.MARKET to listingHits.await()
        )
    }

    private suspend fun searchNotices(query: String): List<SearchResult> =
        SearchEngine.search(
            window(KEY_NOTICES) { notices.getLatestNotices(WINDOW.toLong()) }, query,
            title = { it.title }, body = { listOf(it.body, it.category) }
        ).map { SearchResult.NoticeResult(it.item, it.titleMatches) }

    private suspend fun searchEvents(query: String): List<SearchResult> =
        SearchEngine.search(
            window(KEY_EVENTS) { events.getNextEvents(WINDOW.toLong()) }, query,
            title = { it.title }, body = { listOf(it.description, it.venue, it.category, it.organizer) }
        ).map { SearchResult.EventResult(it.item, it.titleMatches) }

    private suspend fun searchPosts(query: String, filter: LostFoundSearchFilter): List<SearchResult> =
        SearchEngine.search(
            window(filter) { postsWindow(filter) }, query,
            title = { it.title }, body = { listOf(it.description, it.category, it.locationName) }
        ).map { SearchResult.LostFoundResult(it.item, it.titleMatches) }

    private suspend fun searchListings(query: String, filter: ListingFilter, sort: ListingSort?): List<SearchResult> {
        val serverFilter = filter.copy(sort = sort ?: ListingSort.NEWEST)
        return SearchEngine.search(
            window(serverFilter) { market.getListings(serverFilter, pageSize = WINDOW).items }, query,
            title = { it.title }, body = { listOf(it.description, it.category) },
            // A chosen price order is kept; otherwise the best matches come first.
            byRelevance = sort == null
        ).map { SearchResult.ListingResult(it.item, it.titleMatches) }
    }

    /**
     * The newest Lost & Found posts for [filter]. With no type, both types are read with the same
     * filters (each with its own index) and merged, newest first.
     */
    private suspend fun postsWindow(filter: LostFoundSearchFilter): List<LostFoundPost> = when {
        filter.type != null -> lostFound.getPosts(filter.forType(filter.type), pageSize = WINDOW).items
        filter.category == null && filter.locationName == null -> lostFound.getRecentPosts(WINDOW)
        else -> (lostFound.getPosts(filter.forType(LostFoundPost.TYPE_LOST), pageSize = WINDOW).items +
            lostFound.getPosts(filter.forType(LostFoundPost.TYPE_FOUND), pageSize = WINDOW).items)
            .sortedByDescending { it.createdAt }
            .take(WINDOW)
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun <T : Any> window(key: Any, load: suspend () -> List<T>): List<T> =
        windows[key] as List<T>? ?: load().also { windows[key] = it }

    /** True if every window [request] needs is loaded (then no spinner is shown). */
    private fun hasWindows(request: Request): Boolean {
        val all = request.scope == SearchScope.ALL
        fun needs(kind: SearchScope) = all || request.scope == kind
        val postKey = if (all) LostFoundSearchFilter() else request.lostFoundFilter
        val listingKey = if (all) ListingFilter() else request.listingFilter.copy(sort = request.sort ?: ListingSort.NEWEST)
        return (!needs(SearchScope.NOTICES) || KEY_NOTICES in windows) &&
            (!needs(SearchScope.EVENTS) || KEY_EVENTS in windows) &&
            (!needs(SearchScope.LOST_FOUND) || postKey in windows) &&
            (!needs(SearchScope.MARKET) || listingKey in windows)
    }

    /** Turns [lastResults] into rows: top 3 per section for All, a paged list otherwise. */
    private fun publish() {
        val scope = request.value.scope
        val rows = mutableListOf<Row>()
        if (scope == SearchScope.ALL) {
            SECTION_ORDER.forEach { kind ->
                val hits = lastResults[kind].orEmpty()
                if (hits.isNotEmpty()) {
                    rows += Row.Header(kind, hits.size, showSeeAll = hits.size > SECTION_SIZE)
                    hits.take(SECTION_SIZE).mapTo(rows) { Row.Item(it) }
                }
            }
        } else {
            val hits = lastResults[scope].orEmpty()
            if (hits.isNotEmpty()) {
                rows += Row.Header(scope, hits.size, showSeeAll = false)
                hits.take(visibleCount).mapTo(rows) { Row.Item(it) }
            }
        }
        _state.value = if (rows.isEmpty()) {
            UiState.Empty(emptyMessage(scope), filtered = filterCountFor(request.value) > 0)
        } else {
            UiState.Success(rows)
        }
    }

    @StringRes
    private fun emptyMessage(scope: SearchScope): Int =
        if (scope == SearchScope.ALL) R.string.search_empty_message else R.string.search_empty_message_scope

    private fun controlsFor(request: Request) = Controls(
        scope = request.scope,
        hasFilters = request.scope == SearchScope.LOST_FOUND || request.scope == SearchScope.MARKET,
        filterCount = filterCountFor(request),
        sort = request.sort
    )

    private fun filterCountFor(request: Request): Int = when (request.scope) {
        SearchScope.LOST_FOUND -> request.lostFoundFilter.activeCount
        SearchScope.MARKET -> request.listingFilter.activeCount
        else -> 0
    }

    private fun loadRequest(): Request {
        val initialScope = savedState.get<String>(KEY_SCOPE) ?: savedState.get<String>(Router.ARG_SEARCH_SCOPE)
        return Request(
            scope = SearchScope.entries.firstOrNull { it.name == initialScope } ?: SearchScope.ALL,
            lostFoundFilter = LostFoundSearchFilter(
                type = savedState[KEY_LF_TYPE],
                category = savedState[KEY_LF_CATEGORY],
                locationName = savedState[KEY_LF_LOCATION]
            ),
            listingFilter = MarketUi.loadFilter(savedState),
            sort = savedState.get<String>(KEY_SORT)?.let { name -> ListingSort.entries.firstOrNull { it.name == name } }
        )
    }

    private fun saveRequest(request: Request) {
        savedState[KEY_SCOPE] = request.scope.name
        savedState[KEY_LF_TYPE] = request.lostFoundFilter.type
        savedState[KEY_LF_CATEGORY] = request.lostFoundFilter.category
        savedState[KEY_LF_LOCATION] = request.lostFoundFilter.locationName
        MarketUi.saveFilter(savedState, request.listingFilter)
        savedState[KEY_SORT] = request.sort?.name
    }

    companion object {
        /** At most this many recent documents per kind are searched. */
        const val WINDOW = 200
        /** Results per page in a one-scope search; top results per section in "All". */
        const val PAGE_SIZE = 20
        const val SECTION_SIZE = 3
        /** Wait for a pause in typing before searching. */
        const val DEBOUNCE_MS = 300L

        private val SECTION_ORDER = listOf(SearchScope.NOTICES, SearchScope.EVENTS, SearchScope.LOST_FOUND, SearchScope.MARKET)

        private const val KEY_QUERY = "query"
        private const val KEY_SCOPE = "searchScope"
        private const val KEY_LF_TYPE = "lfType"
        private const val KEY_LF_CATEGORY = "lfCategory"
        private const val KEY_LF_LOCATION = "lfLocation"
        private const val KEY_SORT = "marketSort"
        private const val KEY_NOTICES = "notices"
        private const val KEY_EVENTS = "events"

        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                SearchViewModel(
                    container.noticeRepository,
                    container.eventRepository,
                    container.lostFoundRepository,
                    container.marketplaceRepository,
                    container.recentSearchRepository,
                    createSavedStateHandle()
                )
            }
        }
    }
}

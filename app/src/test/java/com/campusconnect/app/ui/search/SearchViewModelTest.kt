package com.campusconnect.app.ui.search

import androidx.lifecycle.SavedStateHandle
import com.campusconnect.app.R
import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.ListingFilter
import com.campusconnect.app.data.model.ListingSort
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.data.model.LostFoundSearchFilter
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.data.model.SearchResult
import com.campusconnect.app.data.model.SearchScope
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.repository.EventRepository
import com.campusconnect.app.data.repository.NoticeRepository
import com.campusconnect.app.data.repository.RecentSearchRepository
import com.campusconnect.app.data.repository.RegistrationResult
import com.campusconnect.app.testutil.FakeLostFoundRepository
import com.campusconnect.app.testutil.FakeMarketplaceRepository
import com.campusconnect.app.testutil.MainDispatcherRule
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.search.SearchViewModel.Row
import com.campusconnect.app.util.RecentSearches
import com.campusconnect.app.util.UiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SearchViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val notices = FakeNotices()
    private val events = FakeEvents()
    private val lostFound = FakeLostFoundRepository()
    private val market = FakeMarketplaceRepository()
    private val recent = FakeRecent()

    private fun viewModel(state: SavedStateHandle = SavedStateHandle()) =
        SearchViewModel(notices, events, lostFound, market, recent, state)

    /** Types [query] and lets the debounce pass. */
    private fun SearchViewModel.search(query: String) {
        setQuery(query)
        main.dispatcher.scheduler.advanceUntilIdle()
    }

    private fun rows(vm: SearchViewModel) = (vm.state.value as UiState.Success).data

    private fun titles(vm: SearchViewModel) = rows(vm).filterIsInstance<Row.Item>().map {
        when (val result = it.result) {
            is SearchResult.NoticeResult -> result.notice.title
            is SearchResult.EventResult -> result.event.title
            is SearchResult.LostFoundResult -> result.post.title
            is SearchResult.ListingResult -> result.listing.title
        }
    }

    @Test fun blankQuery_showsRecentSearches() {
        recent.queries = mutableListOf("lamp", "keys")
        val vm = viewModel()
        main.dispatcher.scheduler.advanceUntilIdle()
        assertNull(vm.state.value)
        assertEquals(listOf("lamp", "keys"), vm.recent.value)
    }

    @Test fun typingWaitsForAPauseBeforeSearching() {
        notices.items += Notice(id = "n1", title = "Exam schedule")
        val vm = viewModel()
        vm.setQuery("exam")
        main.dispatcher.scheduler.advanceTimeBy(SearchViewModel.DEBOUNCE_MS / 2)
        assertNull(vm.state.value)
        main.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf("Exam schedule"), titles(vm))
    }

    @Test fun allScope_showsTopThreePerSection_withSeeAll() {
        (1..4).forEach { notices.items += Notice(id = "n$it", title = "Exam notice $it") }
        events.items += CampusEvent(id = "e1", title = "Exam prep workshop")
        lostFound.posts["p1"] = LostFoundPost(id = "p1", title = "Calculator lost at the exam hall")
        val vm = viewModel()
        vm.search("exam")

        val headers = rows(vm).filterIsInstance<Row.Header>()
        assertEquals(
            listOf(Row.Header(SearchScope.NOTICES, 4, true), Row.Header(SearchScope.EVENTS, 1, false),
                Row.Header(SearchScope.LOST_FOUND, 1, false)),
            headers
        )
        assertEquals(3 + 1 + 1, rows(vm).count { it is Row.Item })
    }

    @Test fun seeAll_switchesToOneScope() {
        (1..4).forEach { notices.items += Notice(id = "n$it", title = "Exam notice $it") }
        events.items += CampusEvent(id = "e1", title = "Exam prep workshop")
        val vm = viewModel()
        vm.search("exam")
        vm.setScope(SearchScope.NOTICES)
        main.dispatcher.scheduler.advanceUntilIdle()
        assertEquals((1..4).map { "Exam notice $it" }, titles(vm))
        assertEquals(SearchScope.NOTICES, vm.controls.value!!.scope)
    }

    @Test fun windowsAreReadOnce_typingOnlyReRanks() {
        notices.items += Notice(id = "n1", title = "Library hours")
        val vm = viewModel()
        vm.search("library")
        vm.search("hours")
        vm.search("library hours")
        assertEquals(1, notices.calls)
        assertEquals(listOf(SearchViewModel.WINDOW.toLong()), notices.limits.distinct())
    }

    @Test fun oneScope_showsTwentyAtATime() {
        (1..45).forEach { notices.items += Notice(id = "n$it", title = "Club notice $it") }
        val vm = viewModel()
        vm.setScope(SearchScope.NOTICES)
        vm.search("club")
        assertEquals(20, titles(vm).size)
        assertEquals(Row.Header(SearchScope.NOTICES, 45, false), rows(vm).first())
        vm.loadMore()
        assertEquals(40, titles(vm).size)
        vm.loadMore()
        vm.loadMore()
        assertEquals(45, titles(vm).size)
    }

    @Test fun marketScope_sendsFiltersToTheServer_andKeepsAChosenPriceOrder() {
        market.listings["a"] = Listing(id = "a", title = "Chemistry book", category = "Books", priceBdt = 900)
        market.listings["b"] = Listing(id = "b", title = "Physics book", category = "Books", priceBdt = 300)
        market.listings["c"] = Listing(id = "c", title = "Book lamp", category = "Electronics", priceBdt = 500)
        val vm = viewModel()
        vm.setScope(SearchScope.MARKET)
        vm.setListingFilter(ListingFilter(category = "Books"))
        vm.setSort(ListingSort.PRICE_LOW_HIGH)
        vm.search("book")

        assertEquals(ListingFilter(category = "Books", sort = ListingSort.PRICE_LOW_HIGH), market.requestedFilters.last())
        assertEquals(listOf("Physics book", "Chemistry book"), titles(vm))
        assertEquals(1, vm.controls.value!!.filterCount)
    }

    @Test fun lostFoundScope_anyTypeWithFilters_readsBothTypes() {
        lostFound.posts["l"] = LostFoundPost(id = "l", type = LostFoundPost.TYPE_LOST, title = "Black wallet", category = "Wallet")
        lostFound.posts["f"] = LostFoundPost(id = "f", type = LostFoundPost.TYPE_FOUND, title = "Brown wallet", category = "Wallet")
        lostFound.posts["k"] = LostFoundPost(id = "k", type = LostFoundPost.TYPE_FOUND, title = "Wallet keys", category = "Keys")
        val vm = viewModel()
        vm.setScope(SearchScope.LOST_FOUND)
        vm.setLostFoundFilter(LostFoundSearchFilter(category = "Wallet"))
        vm.search("wallet")

        assertEquals(
            setOf(LostFoundPost.TYPE_LOST, LostFoundPost.TYPE_FOUND),
            lostFound.requestedFilters.filter { it.category == "Wallet" }.map { it.type }.toSet()
        )
        assertEquals(setOf("Black wallet", "Brown wallet"), titles(vm).toSet())
    }

    @Test fun noResultsWithFilters_offersClearFilters() {
        market.listings["a"] = Listing(id = "a", title = "Desk lamp", category = "Electronics")
        val vm = viewModel()
        vm.setScope(SearchScope.MARKET)
        vm.setListingFilter(ListingFilter(category = "Books"))
        vm.search("lamp")
        assertEquals(UiState.Empty(R.string.search_empty_message_scope, filtered = true), vm.state.value)

        vm.clearFilters()
        main.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf("Desk lamp"), titles(vm))
    }

    @Test fun failure_showsError_andRetryReadsAgain() {
        notices.failWith = IllegalStateException("server down")
        notices.items += Notice(id = "n1", title = "Exam schedule")
        val vm = viewModel()
        vm.setScope(SearchScope.NOTICES)
        vm.search("exam")
        assertEquals(UiState.Error(R.string.error_generic), vm.state.value)

        notices.failWith = null
        vm.retry()
        main.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf("Exam schedule"), titles(vm))
    }

    @Test fun remember_addsTheQuery_andClearEmptiesTheList() {
        val vm = viewModel()
        vm.search("  desk lamp ")
        vm.remember()
        main.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf("desk lamp"), vm.recent.value)
        vm.clearRecent()
        main.dispatcher.scheduler.advanceUntilIdle()
        assertEquals(emptyList<String>(), vm.recent.value)
        assertTrue(recent.queries.isEmpty())
    }

    @Test fun queryScopeAndFiltersSurviveRecreation() {
        lostFound.posts["f"] = LostFoundPost(id = "f", type = LostFoundPost.TYPE_FOUND, title = "Found umbrella", category = "Other")
        val state = SavedStateHandle(mapOf(Router.ARG_SEARCH_SCOPE to SearchScope.MARKET.name))
        val first = viewModel(state)
        assertEquals(SearchScope.MARKET, first.scope)
        first.setScope(SearchScope.LOST_FOUND)
        first.setLostFoundFilter(LostFoundSearchFilter(type = LostFoundPost.TYPE_FOUND))
        first.search("umbrella")

        val second = viewModel(state)
        main.dispatcher.scheduler.advanceUntilIdle()
        assertEquals("umbrella", second.query)
        assertEquals(SearchScope.LOST_FOUND, second.scope)
        assertEquals(LostFoundPost.TYPE_FOUND, second.lostFoundFilter.type)
        assertEquals(listOf("Found umbrella"), titles(second))
    }

    private class FakeNotices : NoticeRepository {
        val items = mutableListOf<Notice>()
        var failWith: Exception? = null
        var calls = 0
        val limits = mutableListOf<Long>()

        override suspend fun getLatestNotices(limit: Long): List<Notice> {
            calls++
            limits += limit
            failWith?.let { throw it }
            return items.take(limit.toInt())
        }

        override suspend fun getNotices(): List<Notice> = items
        override suspend fun getPinnedNotices(limit: Long): List<Notice> = emptyList()
        override suspend fun getNotice(id: String): Notice? = items.firstOrNull { it.id == id }
    }

    private class FakeEvents : EventRepository {
        val items = mutableListOf<CampusEvent>()

        override suspend fun getNextEvents(limit: Long): List<CampusEvent> = items.take(limit.toInt())
        override suspend fun getUpcomingEvents(): List<CampusEvent> = items
        override suspend fun getEvent(eventId: String): CampusEvent? = null
        override suspend fun isRegistered(eventId: String, uid: String) = false
        override suspend fun register(eventId: String, user: User) = RegistrationResult.REGISTERED
        override suspend fun unregister(eventId: String, uid: String) = RegistrationResult.CANCELLED
    }

    private class FakeRecent : RecentSearchRepository {
        var queries = mutableListOf<String>()

        override suspend fun load(): List<String> = queries.toList()

        override suspend fun add(query: String): List<String> {
            queries = RecentSearches.add(queries, query).toMutableList()
            return queries.toList()
        }

        override suspend fun clear() {
            queries.clear()
        }
    }
}

package com.campusconnect.app.ui.common

import app.cash.turbine.test
import androidx.lifecycle.asFlow
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.testutil.MainDispatcherRule
import com.campusconnect.app.util.UiState
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PagedListLoaderTest {

    @get:Rule val main = MainDispatcherRule()

    private val all = (1..45).map { "item $it" }
    private var failNext: Exception? = null
    private val cursors = mutableListOf<Any?>()

    /** Pages of 20 from [all]; the cursor is the next offset. */
    private suspend fun fetch(cursor: Any?): Page<String> {
        cursors += cursor
        failNext?.let { failNext = null; throw it }
        val start = cursor as? Int ?: 0
        val items = all.drop(start).take(20)
        val next = start + items.size
        return Page(items, if (next < all.size) next else null)
    }

    private fun TestScope.loader(fetcher: suspend (Any?) -> Page<String> = ::fetch) =
        PagedListLoader(backgroundScope, fetcher, emptyState = { UiState.Empty(R.string.empty_lost) })

    @Test fun firstPage_thenMore_untilTheEnd() = runTest(main.dispatcher) {
        val loader = loader()
        loader.reload()
        assertEquals(20, (loader.state.value as UiState.Success).data.size)

        loader.loadMore()
        loader.loadMore()
        val items = (loader.state.value as UiState.Success).data
        assertEquals(all, items)
        assertEquals(listOf(null, 20, 40), cursors)

        loader.loadMore() // no more pages: nothing is fetched
        assertEquals(3, cursors.size)
        assertEquals(FooterState.HIDDEN, loader.footer.value)
    }

    @Test fun showsLoadingThenSuccess() = runTest(main.dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val loader = loader { gate.await(); fetch(it) }
        loader.state.asFlow().test {
            loader.reload()
            assertEquals(UiState.Loading, awaitItem())
            gate.complete(Unit)
            assertTrue(awaitItem() is UiState.Success)
        }
    }

    @Test fun emptyResult_usesEmptyState() = runTest(main.dispatcher) {
        val loader = loader { Page(emptyList(), null) }
        loader.reload()
        assertEquals(UiState.Empty(R.string.empty_lost), loader.state.value)
    }

    @Test fun firstPageFailure_showsError() = runTest(main.dispatcher) {
        failNext = IOException("offline")
        val loader = loader()
        loader.reload()
        assertTrue(loader.state.value is UiState.Error)
    }

    @Test fun nextPageFailure_keepsListAndShowsRetryFooter() = runTest(main.dispatcher) {
        val loader = loader()
        loader.reload()
        failNext = IOException("offline")
        loader.loadMore()
        assertEquals(FooterState.ERROR, loader.footer.value)
        assertEquals(20, (loader.state.value as UiState.Success).data.size)

        loader.loadMore() // retry
        assertEquals(FooterState.HIDDEN, loader.footer.value)
        assertEquals(40, (loader.state.value as UiState.Success).data.size)
    }

    @Test fun pullToRefreshFailure_keepsListAndShowsMessage() = runTest(main.dispatcher) {
        val loader = loader()
        loader.reload()
        failNext = IOException("offline")
        loader.reload(userInitiated = true)
        assertTrue(loader.state.value is UiState.Success)
        assertTrue(loader.message.value != null)
        assertEquals(false, loader.refreshing.value)
    }

    @Test fun reset_cancelsTheRunningLoad() = runTest(main.dispatcher) {
        val slow = CompletableDeferred<Unit>()
        var calls = 0
        val loader = loader { cursor ->
            calls++
            if (calls == 1) {
                slow.await()
                Page(listOf("stale"), null)
            } else {
                fetch(cursor)
            }
        }
        loader.reload()
        loader.reload(reset = true)
        slow.complete(Unit)
        val items = (loader.state.value as UiState.Success).data
        assertEquals("item 1", items.first())
    }
}

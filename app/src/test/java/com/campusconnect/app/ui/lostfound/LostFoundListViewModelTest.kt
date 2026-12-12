package com.campusconnect.app.ui.lostfound

import androidx.lifecycle.SavedStateHandle
import com.campusconnect.app.R
import com.campusconnect.app.data.model.LostFoundFilter
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.testutil.FakeLostFoundRepository
import com.campusconnect.app.testutil.MainDispatcherRule
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.UiState
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class LostFoundListViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val repository = FakeLostFoundRepository()

    @Before fun setUp() {
        listOf(
            LostFoundPost(id = "l1", type = LostFoundPost.TYPE_LOST, category = "Wallet", locationName = "Library"),
            LostFoundPost(id = "l2", type = LostFoundPost.TYPE_LOST, category = "Keys", locationName = "Cafeteria"),
            LostFoundPost(id = "f1", type = LostFoundPost.TYPE_FOUND, category = "Wallet", locationName = "Library")
        ).forEach { repository.posts[it.id] = it }
    }

    private fun items(vm: LostFoundListViewModel) = (vm.state.value as UiState.Success).data.map { it.id }

    @Test fun startsWithLostPosts() {
        val vm = LostFoundListViewModel(repository, SavedStateHandle())
        assertEquals(listOf("l1", "l2"), items(vm))
    }

    @Test fun switchingTypeAndFilters_reloads() {
        val vm = LostFoundListViewModel(repository, SavedStateHandle())
        vm.setType(LostFoundPost.TYPE_FOUND)
        assertEquals(listOf("f1"), items(vm))

        vm.setType(LostFoundPost.TYPE_LOST)
        vm.setCategory("Keys")
        assertEquals(listOf("l2"), items(vm))
        assertEquals(LostFoundFilter(LostFoundPost.TYPE_LOST, "Keys", null), repository.requestedFilters.last())
    }

    @Test fun noMatchesWithFilters_offersClearFilters() {
        val vm = LostFoundListViewModel(repository, SavedStateHandle())
        vm.setLocation("Main Gate")
        assertEquals(UiState.Empty(R.string.empty_lost_found_filtered, filtered = true), vm.state.value)

        vm.clearFilters()
        assertEquals(listOf("l1", "l2"), items(vm))
    }

    @Test fun emptyFoundList_hasItsOwnMessage() {
        repository.posts.remove("f1")
        val vm = LostFoundListViewModel(repository, SavedStateHandle())
        vm.setType(LostFoundPost.TYPE_FOUND)
        assertEquals(UiState.Empty(R.string.empty_found), vm.state.value)
    }

    @Test fun filtersSurviveProcessDeath() {
        val saved = SavedStateHandle()
        LostFoundListViewModel(repository, saved).apply {
            setType(LostFoundPost.TYPE_FOUND)
            setCategory("Wallet")
        }
        val restored = LostFoundListViewModel(repository, SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) }))
        assertEquals(LostFoundPost.TYPE_FOUND, restored.type)
        assertEquals("Wallet", restored.category)
        assertEquals(listOf("f1"), items(restored))
    }

    @Test fun resume_reloadsOnlyAfterAChange() {
        val vm = LostFoundListViewModel(repository, SavedStateHandle())
        val loads = repository.requestedFilters.size
        vm.onScreenResumed()
        assertEquals(loads, repository.requestedFilters.size)

        ContentChanges.bump(ContentChanges.Topic.LOST_FOUND)
        vm.onScreenResumed()
        assertEquals(loads + 1, repository.requestedFilters.size)
    }
}

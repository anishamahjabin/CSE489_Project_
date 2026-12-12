package com.campusconnect.app.ui.lostfound

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import com.campusconnect.app.R
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.testutil.FakeAuthRepository
import com.campusconnect.app.testutil.FakeLostFoundRepository
import com.campusconnect.app.testutil.FakeUserRepository
import com.campusconnect.app.testutil.MainDispatcherRule
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.EmailVerification
import com.campusconnect.app.ui.lostfound.LostFoundEditViewModel.Field
import com.campusconnect.app.ui.lostfound.LostFoundEditViewModel.PhotoItem
import com.campusconnect.app.util.DateFormats
import com.campusconnect.app.util.FieldError
import com.campusconnect.app.util.PostingPolicy
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.image.ImagePreparer
import com.campusconnect.app.util.image.ImageTooLargeException
import com.campusconnect.app.util.image.PreparedImages
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LostFoundEditViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 12)
    private val repository = FakeLostFoundRepository()
    private val prepared = PreparedImages("thumb", listOf("photo"))
    private val imagePreparer = mockk<ImagePreparer> {
        coEvery { prepare(any(), any()) } returns prepared
    }

    private fun viewModel(
        args: Map<String, Any?> = emptyMap(),
        requireVerifiedEmail: Boolean = false
    ): LostFoundEditViewModel {
        val auth = FakeAuthRepository(isEmailVerified = false)
        return LostFoundEditViewModel(
            SavedStateHandle(args), repository, imagePreparer,
            EmailVerification(PostingPolicy(auth, requireVerifiedEmail), auth, FakeUserRepository()),
            today = { today }
        )
    }

    private fun LostFoundEditViewModel.fillChoices() {
        setCategory("Wallet")
        setLocation("Library")
        setDate(today.minusDays(1))
    }

    @Test fun emptyForm_showsAllErrors() {
        val vm = viewModel(mapOf(Router.ARG_LOST_FOUND_TYPE to LostFoundPost.TYPE_FOUND))
        vm.save(title = "", description = "short", proofQuestion = "")
        val errors = vm.errors.value.orEmpty()
        assertEquals(FieldError.Required, errors[Field.TITLE])
        assertEquals(FieldError.TooShort(10), errors[Field.DESCRIPTION])
        assertEquals(FieldError.Required, errors[Field.CATEGORY])
        assertEquals(FieldError.Required, errors[Field.LOCATION])
        assertEquals(FieldError.Required, errors[Field.PROOF])
        assertNull(repository.created)
    }

    @Test fun lostPosts_needNoProofQuestion() {
        val vm = viewModel()
        vm.fillChoices()
        vm.save("Blue bag", "Left it near the main gate.", proofQuestion = "")
        assertTrue(vm.errors.value.orEmpty().isEmpty())
        assertEquals("", repository.created?.first?.proofQuestion)
    }

    @Test fun futureDate_isRejected() {
        val vm = viewModel()
        vm.fillChoices()
        vm.setDate(today.plusDays(1))
        vm.save("Blue bag", "Left it near the main gate.", "")
        assertEquals(FieldError.DateInFuture, vm.errors.value?.get(Field.DATE))
    }

    @Test fun validFoundPost_isCreatedWithPreparedPhotos() {
        val vm = viewModel(mapOf(Router.ARG_LOST_FOUND_TYPE to LostFoundPost.TYPE_FOUND))
        vm.fillChoices()
        vm.save("Black wallet", "Found on a library table.", "Name on the ID card?")

        val (draft, images) = repository.created!!
        assertEquals(LostFoundPost.TYPE_FOUND, draft.type)
        assertEquals("Wallet", draft.category)
        assertEquals(DateFormats.startOfDay(today.minusDays(1)), draft.eventDate)
        assertEquals(prepared, images)
        val saved = vm.saved.value?.getContentIfNotHandled()
        assertEquals("new-1", saved?.postId)
        assertEquals(false, saved?.offline)
        assertEquals(false, vm.saving.value)
    }

    @Test fun offlineSave_isReported() {
        repository.confirmSaves = false
        val vm = viewModel()
        vm.fillChoices()
        vm.save("Blue bag", "Left it near the main gate.", "")
        assertEquals(true, vm.saved.value?.getContentIfNotHandled()?.offline)
    }

    @Test fun tooLargePhoto_showsMessage() {
        coEvery { imagePreparer.prepare(any(), any()) } throws ImageTooLargeException()
        val vm = viewModel()
        vm.fillChoices()
        vm.save("Blue bag", "Left it near the main gate.", "")
        assertEquals(R.string.error_image_too_large, vm.message.value?.getContentIfNotHandled())
        assertNull(repository.created)
    }

    @Test fun unverifiedEmail_blocksPostingWhenRequired() {
        val vm = viewModel(requireVerifiedEmail = true)
        vm.fillChoices()
        vm.save("Blue bag", "Left it near the main gate.", "")
        assertEquals(R.string.verify_email_needed, vm.message.value?.getContentIfNotHandled())
        assertNull(repository.created)
    }

    @Test fun editing_prefillsOnceAndKeepsPhotosWhenUnchanged() {
        repository.posts["p1"] = LostFoundPost(
            id = "p1", type = LostFoundPost.TYPE_FOUND, title = "Phone", category = "Phone",
            locationName = "Cafeteria", eventDate = DateFormats.startOfDay(today.minusDays(2)),
            proofQuestion = "Lock screen picture?", photoCount = 2
        )
        repository.photos["p1"] = listOf("a", "b")
        val vm = viewModel(mapOf(Router.ARG_POST_ID to "p1"))

        assertEquals(UiState.Success(Unit), vm.loadState.value)
        assertEquals("Phone", vm.prefill.value?.getContentIfNotHandled()?.title)
        assertEquals(LostFoundPost.TYPE_FOUND, vm.type)
        assertEquals(today.minusDays(2), vm.date)
        assertEquals(2, vm.photos.value?.size)

        vm.setType(LostFoundPost.TYPE_LOST) // the type of an existing post never changes
        assertEquals(LostFoundPost.TYPE_FOUND, vm.type)

        vm.save("Phone in a blue case", "Found under a cafeteria table.", "Lock screen picture?")
        assertEquals(null, repository.updated?.third)
        coVerify(exactly = 0) { imagePreparer.prepare(any(), any()) }
    }

    @Test fun editing_removingAPhotoReencodesTheRest() {
        repository.posts["p1"] = LostFoundPost(
            id = "p1", type = LostFoundPost.TYPE_LOST, title = "Bag", category = "Bag",
            locationName = "Library", eventDate = DateFormats.startOfDay(today), photoCount = 2
        )
        repository.photos["p1"] = listOf("a", "b")
        val vm = viewModel(mapOf(Router.ARG_POST_ID to "p1"))

        vm.removePhoto(vm.photos.value!!.first())
        assertEquals(listOf(PhotoItem.Saved(1, "b")), vm.photos.value)

        vm.save("Blue bag", "Left it near the main gate.", "")
        coVerify { imagePreparer.prepare(listOf("b"), emptyList()) }
        assertEquals(prepared, repository.updated?.third)
    }

    @Test fun atMostThreePhotos() {
        val vm = viewModel()
        val uris = List(4) { mockk<Uri>() }
        vm.addPhotos(uris)
        assertEquals(3, vm.photos.value?.size)
        assertEquals(0, vm.photoSlotsLeft)
        assertEquals(R.string.photos_limit, vm.message.value?.getContentIfNotHandled())

        vm.removePhoto(vm.photos.value!!.last())
        assertEquals(1, vm.photoSlotsLeft)
        assertFalse(vm.photos.value!!.contains(PhotoItem.Picked(uris[2])))
    }
}

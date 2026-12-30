package com.ozkancakir.plandeck.ui.create

import androidx.lifecycle.SavedStateHandle
import com.ozkancakir.plandeck.domain.RoomFailure
import com.ozkancakir.plandeck.domain.RoomLimits
import com.ozkancakir.plandeck.domain.Settings
import com.ozkancakir.plandeck.testing.FakeRoomRepository
import com.ozkancakir.plandeck.testing.FakeSettingsStore
import com.ozkancakir.plandeck.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Needs Android because the form is stored in a Bundle. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CreateRoomViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val rooms = FakeRoomRepository()
    private val settings = FakeSettingsStore(Settings(displayName = "Ada"))

    private fun viewModel() = CreateRoomViewModel(rooms, settings, SavedStateHandle())

    @Test
    fun `last used name is filled in`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals("Ada", viewModel.form.name)
    }

    @Test
    fun `incomplete form is not sent and shows what is missing`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()
        assertFalse(viewModel.form.isTitleMissing)

        viewModel.submit()
        advanceUntilIdle()

        assertTrue(viewModel.form.isTitleMissing)
        assertTrue(viewModel.form.areStoriesMissing)
        assertFalse(viewModel.form.isNameMissing)
        assertTrue(rooms.commands.isEmpty())
    }

    @Test
    fun `text that was not added yet is included`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.edit { copy(title = " Release 1.2 ", storyInput = "Login\nLogout") }
        viewModel.addStories()
        viewModel.edit { copy(storyInput = "Reset") }
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(listOf("create Release 1.2 [Login, Logout, Reset]"), rooms.commands)
        assertEquals("ABC234", viewModel.createdCode)
    }

    @Test
    fun `double tap creates one room`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.edit { copy(title = "Checkout", storyInput = "Login") }
        rooms.gate = CompletableDeferred()
        viewModel.submit()
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(1, rooms.commands.size)
        assertTrue(viewModel.isBusy)
    }

    @Test
    fun `failure keeps the form`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.edit { copy(title = "Checkout", storyInput = "Login") }
        rooms.failure = RoomFailure.Offline
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(RoomFailure.Offline, viewModel.failure)
        assertEquals("Checkout", viewModel.form.title)
        assertNull(viewModel.createdCode)
        assertFalse(viewModel.isBusy)
    }

    @Test
    fun `stories beyond the limit are never dropped silently`() = runTest(main.dispatcher) {
        fun lines(count: Int) = (1..count).joinToString("\n") { "Story $it" }
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.edit { copy(title = "Checkout", storyInput = lines(RoomLimits.STORY_COUNT + 1)) }
        viewModel.addStories()
        viewModel.submit()
        advanceUntilIdle()
        assertTrue(viewModel.form.stories.isEmpty())
        assertTrue(rooms.commands.isEmpty())

        viewModel.edit { copy(storyInput = lines(RoomLimits.STORY_COUNT)) }
        viewModel.addStories()
        assertEquals(RoomLimits.STORY_COUNT, viewModel.form.stories.size)
        assertTrue(viewModel.form.isComplete)
    }

    @Test
    fun `form survives process death`() = runTest(main.dispatcher) {
        val savedState = SavedStateHandle()
        CreateRoomViewModel(rooms, settings, savedState).edit { copy(title = "Checkout", stories = listOf("Login")) }
        val restored =
            CreateRoomViewModel(
                rooms,
                settings,
                SavedStateHandle.createHandle(savedState.savedStateProvider().saveState(), null)
            )

        assertEquals("Checkout", restored.form.title)
        assertEquals(listOf("Login"), restored.form.stories)
    }
}

package com.ozkancakir.plandeck.ui.join

import androidx.lifecycle.SavedStateHandle
import com.ozkancakir.plandeck.domain.RoomFailure
import com.ozkancakir.plandeck.testing.FakeRoomRepository
import com.ozkancakir.plandeck.testing.FakeSettingsStore
import com.ozkancakir.plandeck.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class JoinRoomViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val rooms = FakeRoomRepository()
    private val settings = FakeSettingsStore()
    private val viewModel by lazy { JoinRoomViewModel(rooms, settings, SavedStateHandle()) }

    @Test
    fun `code is cleaned up and the name is remembered`() = runTest(main.dispatcher) {
        viewModel.edit { copy(name = " Maya ", code = "abc 234") }
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(listOf("join ABC234 as Maya"), rooms.commands)
        assertEquals("ABC234", viewModel.joinedCode)
        assertEquals("Maya", settings.settings.value.displayName)
    }

    @Test
    fun `incomplete code is not sent`() = runTest(main.dispatcher) {
        viewModel.edit { copy(name = "Maya", code = "abc") }
        viewModel.submit()
        advanceUntilIdle()

        assertTrue(viewModel.form.isCodeInvalid)
        assertTrue(rooms.commands.isEmpty())
    }

    @Test
    fun `rejected join is reported`() = runTest(main.dispatcher) {
        rooms.failure = RoomFailure.JoinRejected
        viewModel.edit { copy(name = "Maya", code = "ABC234", passcode = "wrong") }
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(RoomFailure.JoinRejected, viewModel.failure)
        assertNull(viewModel.joinedCode)
    }
}

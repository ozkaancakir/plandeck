package com.ozkancakir.plandeck.ui.room

import androidx.lifecycle.SavedStateHandle
import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.domain.Room
import com.ozkancakir.plandeck.domain.RoomException
import com.ozkancakir.plandeck.domain.RoomFailure
import com.ozkancakir.plandeck.domain.RoomLimits
import com.ozkancakir.plandeck.domain.RoomRepository
import com.ozkancakir.plandeck.testing.FakeRoomRepository
import com.ozkancakir.plandeck.testing.FakeSessionHistory
import com.ozkancakir.plandeck.testing.MainDispatcherRule
import com.ozkancakir.plandeck.testing.SampleRooms
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RoomViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val rooms = FakeRoomRepository()
    private val history = FakeSessionHistory()
    private val everyone = setOf("ada", "maya", "deniz", "kerem", "lena")

    private fun TestScope.viewModel(savedState: SavedStateHandle = SavedStateHandle()) =
        RoomViewModel("K7M4QX", rooms, history, savedState, now = { currentTime })

    private fun TestScope.show(room: Room?) {
        rooms.rooms.trySend(room)
        runCurrent()
    }

    private val RoomViewModel.active get() = state.value as RoomUiState.Active

    @Test
    fun `host reveals automatically when everyone has voted`() = runTest(main.dispatcher) {
        viewModel()
        show(SampleRooms.voting(voted = everyone - "lena"))
        assertTrue(rooms.commands.isEmpty())

        show(SampleRooms.voting(voted = everyone))
        assertEquals(listOf("reveal"), rooms.commands)
    }

    @Test
    fun `host reveals when the time is up`() = runTest(main.dispatcher) {
        viewModel()
        show(SampleRooms.voting(deadline = 30_000))

        advanceTimeBy(29_999)
        assertTrue(rooms.commands.isEmpty())

        advanceTimeBy(2)
        assertEquals(listOf("reveal"), rooms.commands)
    }

    @Test
    fun `a new vote does not restart the countdown`() = runTest(main.dispatcher) {
        viewModel()
        show(SampleRooms.voting(voted = emptySet(), deadline = 30_000))
        advanceTimeBy(20_000)
        show(SampleRooms.voting(voted = setOf("maya"), deadline = 30_000))

        advanceTimeBy(10_001)
        assertEquals(listOf("reveal"), rooms.commands)
    }

    @Test
    fun `reveal waits for a running action`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        show(SampleRooms.voting())
        rooms.gate = CompletableDeferred()
        viewModel.startTimer()
        show(SampleRooms.voting(voted = everyone))
        assertEquals(listOf("startTimer"), rooms.commands)

        rooms.gate?.complete(Unit)
        runCurrent()
        assertEquals(listOf("startTimer", "reveal"), rooms.commands)
    }

    @Test
    fun `participants never reveal`() = runTest(main.dispatcher) {
        viewModel()
        show(SampleRooms.voting(selfId = "maya", voted = everyone, deadline = 1_000))

        advanceTimeBy(5_000)
        assertTrue(rooms.commands.isEmpty())
    }

    @Test
    fun `suggestion is preselected after the reveal`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        show(SampleRooms.revealed())

        assertEquals(EstimateCard.Five, viewModel.active.choice)
    }

    @Test
    fun `nothing is preselected if someone cannot estimate`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        show(SampleRooms.disputed())

        assertEquals(EstimateCard.Three, viewModel.active.result?.suggestion)
        assertNull(viewModel.active.choice)

        viewModel.saveEstimate()
        runCurrent()
        assertTrue(rooms.commands.isEmpty())
    }

    @Test
    fun `the choice of the host survives unrelated updates`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        show(SampleRooms.revealed())
        viewModel.choose(EstimateCard.Eight)
        show(SampleRooms.revealed().copy(isConnected = false))

        assertEquals(EstimateCard.Eight, viewModel.active.choice)
    }

    @Test
    fun `saving moves to the next open story`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        show(SampleRooms.revealed())
        viewModel.choose(EstimateCard.Eight)
        viewModel.saveEstimate()
        runCurrent()

        assertEquals(listOf("save s2 8 next=s3"), rooms.commands)
    }

    @Test
    fun `saving the last open story ends the session`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        val room = SampleRooms.revealed()
        show(room.copy(stories = room.stories.map { if (it.id == "s2") it else it.copy(estimate = EstimateCard.One) }))
        viewModel.saveEstimate()
        runCurrent()

        assertEquals(listOf("save s2 5 next=null", "close"), rooms.commands)
    }

    @Test
    fun `double tap runs an action once`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        show(SampleRooms.revealed())
        rooms.gate = CompletableDeferred()
        viewModel.saveEstimate()
        viewModel.saveEstimate()
        runCurrent()
        assertTrue(viewModel.active.isBusy)
        assertEquals(1, rooms.commands.size)

        rooms.gate?.complete(Unit)
        runCurrent()
        assertFalse(viewModel.active.isBusy)
    }

    @Test
    fun `vote goes to the story on screen`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        show(SampleRooms.voting(selfId = "maya"))
        viewModel.vote(EstimateCard.Coffee)
        runCurrent()

        assertEquals(listOf("vote s2 coffee"), rooms.commands)
    }

    @Test
    fun `failed action is reported once and can be repeated`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        show(SampleRooms.voting())
        rooms.failure = RoomFailure.Offline
        viewModel.startTimer()
        runCurrent()
        assertEquals(RoomFailure.Offline, viewModel.active.message)
        assertFalse(viewModel.active.isBusy)

        viewModel.onMessageShown()
        assertNull(viewModel.active.message)

        rooms.failure = null
        viewModel.startTimer()
        runCurrent()
        assertEquals(listOf("startTimer", "startTimer"), rooms.commands)
        assertNull(viewModel.active.message)
    }

    @Test
    fun `reveal is repeated once the host is connected again`() = runTest(main.dispatcher) {
        viewModel()
        rooms.failure = RoomFailure.Offline
        show(SampleRooms.voting(voted = everyone))
        assertEquals(listOf("reveal"), rooms.commands)

        rooms.failure = null
        show(SampleRooms.voting(voted = everyone).copy(isConnected = false))
        assertEquals(1, rooms.commands.size)
        show(SampleRooms.voting(voted = everyone))
        assertEquals(listOf("reveal", "reveal"), rooms.commands)
    }

    @Test
    fun `ending the session waits for a running action`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        show(SampleRooms.voting())
        rooms.gate = CompletableDeferred()
        viewModel.reveal()
        viewModel.endSession()
        runCurrent()
        assertEquals(listOf("reveal"), rooms.commands)

        rooms.gate?.complete(Unit)
        runCurrent()
        assertEquals(listOf("reveal", "close"), rooms.commands)
    }

    @Test
    fun `a session that could not be closed stays open`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        show(SampleRooms.voting())
        rooms.failure = RoomFailure.Offline
        viewModel.endSession()
        runCurrent()

        assertEquals(RoomFailure.Offline, viewModel.active.message)
        assertFalse(viewModel.active.isBusy)
    }

    @Test
    fun `new stories are confirmed only after they were added`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        var confirmations = 0
        show(SampleRooms.voting())
        rooms.failure = RoomFailure.Offline
        viewModel.addStories("Audit log") { confirmations++ }
        runCurrent()
        assertEquals(0, confirmations)

        rooms.failure = null
        viewModel.addStories("Audit log") { confirmations++ }
        runCurrent()
        assertEquals(1, confirmations)
    }

    @Test
    fun `stories beyond the limit are not sent`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        show(SampleRooms.voting())
        viewModel.addStories((1..RoomLimits.STORY_COUNT).joinToString("\n") { "Story $it" }) { fail("Not added") }
        runCurrent()

        assertTrue(rooms.commands.isEmpty())
    }

    @Test
    fun `estimates are kept if the app is stopped and the room is gone`() = runTest(main.dispatcher) {
        val savedState = SavedStateHandle()
        viewModel(savedState)
        show(SampleRooms.voting())
        assertEquals(1, history.sessions.value.size)

        val restored = SavedStateHandle(savedState.keys().associateWith { savedState[it] })
        val gone = object : RoomRepository by rooms {
            override fun observe(code: String) = flow<Room?> { throw RoomException(RoomFailure.JoinRejected) }
        }
        val viewModel = RoomViewModel("K7M4QX", gone, history, restored, now = { currentTime })
        runCurrent()

        assertEquals(RoomUiState.Finished(sessionId = 1), viewModel.state.value)
    }

    @Test
    fun `every new estimate updates the same session`() = runTest(main.dispatcher) {
        viewModel()
        val room = SampleRooms.voting()
        show(room)
        show(room.copy(stories = room.stories.map { it.copy(estimate = EstimateCard.Two) }))
        show(null)

        assertEquals(listOf(EstimateCard.Two), history.sessions.value.single().stories.map { it.estimate }.distinct())
    }

    @Test
    fun `a room that cannot be opened is reported`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        rooms.rooms.close(RoomException(RoomFailure.JoinRejected))
        runCurrent()

        assertEquals(RoomUiState.Failed(RoomFailure.JoinRejected), viewModel.state.value)
    }

    @Test
    fun `closed room is saved with its last known state`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        show(SampleRooms.voting(selfId = "maya"))
        show(null)

        assertEquals(RoomUiState.Finished(sessionId = 1), viewModel.state.value)
        assertEquals(EstimateCard.Five, history.sessions.value.single().stories.first().estimate)
    }

    @Test
    fun `session without estimates is not saved`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        val room = SampleRooms.voting()
        show(room.copy(stories = room.stories.map { it.copy(estimate = null) }))
        show(null)

        assertEquals(RoomUiState.Finished(sessionId = null), viewModel.state.value)
        assertTrue(history.sessions.value.isEmpty())
    }

    @Test
    fun `leaving works without a connection and saves once`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        show(SampleRooms.voting(selfId = "maya"))
        rooms.failure = RoomFailure.Offline
        viewModel.leave()
        runCurrent()
        show(null)

        assertEquals(RoomUiState.Finished(sessionId = 1), viewModel.state.value)
        assertEquals(1, history.sessions.value.size)
    }

    @Test
    fun `slow connection is reported while loading`() = runTest(main.dispatcher) {
        val viewModel = viewModel()
        runCurrent()
        assertEquals(RoomUiState.Loading(isSlow = false), viewModel.state.value)

        advanceTimeBy(8_001)
        assertEquals(RoomUiState.Loading(isSlow = true), viewModel.state.value)
    }
}

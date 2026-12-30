package com.ozkancakir.plandeck.data.firebase

import android.os.Looper
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.domain.JoinRequest
import com.ozkancakir.plandeck.domain.NewRoom
import com.ozkancakir.plandeck.domain.Room
import com.ozkancakir.plandeck.domain.RoomException
import com.ozkancakir.plandeck.domain.RoomFailure
import com.ozkancakir.plandeck.domain.RoundPhase
import com.ozkancakir.plandeck.testing.InMemoryOwnRooms
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/**
 * Connects two users to each other through the real Firebase SDK and the real security rules.
 *
 * Runs only inside the local emulators, never against a real project: `cd firebase && npm run test:app`.
 */
@RunWith(RobolectricTestRunner::class)
class FirebaseRoomRepositoryTest {
    private val scope = CoroutineScope(Dispatchers.Default)
    private val users = mutableListOf<User>()

    /** One device: its own sign-in, its own connection. */
    private inner class User(val name: String) {
        private val app = FirebaseApp.initializeApp(
            RuntimeEnvironment.getApplication(),
            FirebaseOptions.Builder()
                .setProjectId(PROJECT)
                .setApplicationId("1:1:android:1")
                .setApiKey("not-a-real-key")
                .setDatabaseUrl("https://$PROJECT-default-rtdb.firebaseio.com")
                .build(),
            "$name-${System.nanoTime()}"
        )
        val database: FirebaseDatabase = FirebaseDatabase.getInstance(app).apply { useEmulator(HOST, databasePort) }
        val ownRooms = InMemoryOwnRooms()
        var now: () -> Long = System::currentTimeMillis
        val rooms = FirebaseRoomRepository(
            FirebaseAuth.getInstance(app).apply { useEmulator(HOST, AUTH_PORT) },
            database,
            ownRooms,
            now = { now() }
        )

        /** Everything this user has seen. Null means that the room was closed. */
        val seen = CopyOnWriteArrayList<Room?>()

        init {
            users += this
        }

        var watching: Job? = null

        fun watch(code: String) {
            watching = scope.launch { rooms.observe(code).collect { seen += it } }
        }

        suspend fun awaitRoom(description: String, condition: (Room) -> Boolean): Room {
            withTimeoutOrNull(TIMEOUT_MILLIS) { while (seen.lastOrNull()?.let(condition) != true) delay(20) }
            return seen.lastOrNull()?.takeIf(condition)
                ?: throw AssertionError("$name: $description. ${seen.lastOrNull()}")
        }

        suspend fun awaitClosed() {
            withTimeoutOrNull(TIMEOUT_MILLIS) { while (seen.isEmpty() || seen.last() != null) delay(20) }
            assertTrue("$name still sees the room", seen.isNotEmpty() && seen.last() == null)
        }

        suspend fun create(vararg stories: String): String =
            rooms.create(NewRoom(name, "Release 1.2", PASSCODE, stories.toList())).also(::watch)

        suspend fun join(code: String) {
            rooms.join(JoinRequest(name, code, PASSCODE))
            watch(code)
        }
    }

    @Before
    fun requireEmulators() = assumeTrue("Firebase emulators are not running", databasePort != 0)

    @After
    fun disconnect() {
        scope.cancel()
        users.forEach { it.database.goOffline() }
    }

    /** The SDK delivers its events on the main thread, so that one has to keep running during the test. */
    private fun onDevices(block: suspend () -> Unit) {
        val test = scope.async { runCatching { block() } }
        while (!test.isCompleted) {
            // The clock of Robolectric stands still, so delays would never end without moving it along.
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(5))
            Thread.sleep(5)
        }
        runBlocking { test.await() }.getOrThrow()
    }

    private suspend fun assertFailsWith(expected: RoomFailure, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: RoomException) {
            assertEquals(expected, e.failure)
            return
        }
        fail("Expected $expected")
    }

    @Test
    fun `two people estimate a session together`() = onDevices {
        val ada = User("Ada")
        val maya = User("Maya")
        val code = ada.create("Login", "Logout")
        assertFailsWith(RoomFailure.JoinRejected) { maya.rooms.join(JoinRequest("Maya", code, "wrong")) }
        maya.join(code)

        val open = ada.awaitRoom("sees both people") {
            it.participants.count { p -> p.isOnline } == 2 && it.isConnected
        }
        assertEquals(listOf("Ada", "Maya"), open.participants.map { it.name })
        assertEquals(listOf("Login", "Logout"), open.stories.map { it.title })
        assertEquals("Login", open.currentStory?.title)
        assertTrue(open.isHost)

        maya.rooms.vote(code, open.round.storyId, EstimateCard.Thirteen)
        val voted = ada.awaitRoom("sees that Maya voted") { it.voteCount == 1 }
        assertTrue("The card must stay hidden", voted.round.votes.isEmpty())
        assertEquals(
            EstimateCard.Thirteen,
            maya.awaitRoom("sees the own card") {
                it.round.ownVote != null
            }.round.ownVote
        )
        ada.rooms.vote(code, open.round.storyId, EstimateCard.Five)

        assertFailsWith(RoomFailure.NotAllowed) { maya.rooms.reveal(code) }
        ada.rooms.startTimer(code)
        val deadline = maya.awaitRoom("sees the timer") { it.round.deadline != null }.round.deadline ?: 0
        assertTrue(deadline - System.currentTimeMillis() in 20_000..31_000)
        ada.rooms.reveal(code)
        for (user in listOf(ada, maya)) {
            val votes = user.awaitRoom("sees the result") { it.round.phase == RoundPhase.Revealed }.round.votes
            assertEquals(setOf(EstimateCard.Five, EstimateCard.Thirteen), votes.values.toSet())
        }
        assertFailsWith(RoomFailure.NotAllowed) { maya.rooms.vote(code, open.round.storyId, EstimateCard.One) }

        ada.rooms.saveEstimate(code, open.round.storyId, EstimateCard.Eight, open.nextStory?.id)
        val next = maya.awaitRoom("moves to the next story") { it.currentStory?.title == "Logout" }
        assertEquals(EstimateCard.Eight, next.stories.first().estimate)
        assertEquals(0, next.voteCount)
        ada.rooms.addStories(code, listOf("Audit log"))
        maya.awaitRoom("sees the added story last") { it.stories.last().title == "Audit log" }

        ada.rooms.saveEstimate(code, next.round.storyId, EstimateCard.Three, nextStoryId = null)
        ada.rooms.close(code)
        maya.awaitClosed()
        ada.awaitClosed()
        // The last estimate reaches everyone before the room disappears, and no result is ever shown without its votes.
        assertEquals(EstimateCard.Three, maya.seen.filterNotNull().last().stories[1].estimate)
        assertTrue(maya.seen.filterNotNull().none { it.round.phase == RoundPhase.Revealed && it.round.votes.isEmpty() })
        assertFailsWith(RoomFailure.JoinRejected) { maya.rooms.join(JoinRequest("Maya", code, PASSCODE)) }
    }

    @Test
    fun `leaving removes the participant and ends the access`() = onDevices {
        val ada = User("Ada")
        val maya = User("Maya")
        val code = ada.create("Login")
        maya.join(code)
        ada.awaitRoom("sees both people") { it.participants.size == 2 }

        maya.rooms.leave(code)
        maya.awaitClosed()
        ada.awaitRoom("sees that Maya left") { it.participants.size == 1 }
        assertFailsWith(RoomFailure.NotAllowed) { maya.rooms.takeOver(code) }
    }

    @Test
    fun `a participant takes over after the host lost the connection`() = onDevices {
        val ada = User("Ada")
        val maya = User("Maya")
        val code = ada.create("Login")
        maya.join(code)
        maya.awaitRoom("sees the host") { it.host?.isOnline == true }
        assertFailsWith(RoomFailure.NotAllowed) { maya.rooms.takeOver(code) }

        ada.database.goOffline()
        maya.awaitRoom("notices that the host is gone") { it.needsNewHost }
        ada.awaitRoom("shows the last known state") { !it.isConnected }
        maya.rooms.takeOver(code)
        maya.awaitRoom("is the host") { it.isHost }

        ada.database.goOnline()
        ada.awaitRoom("is back as a participant") { it.isConnected && !it.isHost && it.host?.isOnline == true }
    }

    @Test
    fun `a change without a connection fails and is not sent later`() = onDevices {
        val ada = User("Ada")
        val maya = User("Maya")
        val code = ada.create("Login")
        maya.join(code)
        val storyId = maya.awaitRoom("sees the room") { it.isConnected }.round.storyId

        maya.database.goOffline()
        assertFailsWith(RoomFailure.Offline) { maya.rooms.vote(code, storyId, EstimateCard.One) }
        maya.database.goOnline()
        ada.awaitRoom("sees Maya again") { it.participants.all { p -> p.isOnline } }
        delay(500)
        assertEquals(0, ada.seen.last()?.voteCount)
    }

    @Test
    fun `cards appear even if the reveal overlaps with a reconnect`() = onDevices {
        val ada = User("Ada")
        val code = ada.create("Login")
        val storyId = ada.awaitRoom("sees the room") { it.isConnected }.round.storyId
        ada.rooms.vote(code, storyId, EstimateCard.Five)

        ada.database.goOffline()
        ada.awaitRoom("is offline") { !it.isConnected }
        val reveal = scope.async { ada.rooms.reveal(code) }
        delay(500)
        ada.database.goOnline()
        reveal.await()
        val room = ada.awaitRoom("sees the result") { it.round.phase == RoundPhase.Revealed }
        assertEquals(listOf(EstimateCard.Five), room.round.votes.values.toList())
    }

    @Test
    fun `someone who gives up while joining does not hold up the round`() = onDevices {
        val ada = User("Ada")
        val maya = User("Maya")
        val code = ada.create("Login")
        maya.rooms.join(JoinRequest("Maya", code, PASSCODE))
        val room = ada.awaitRoom("sees Maya") { it.participants.size == 2 }
        assertFalse(room.participants.single { it.name == "Maya" }.isOnline)

        maya.watch(code)
        ada.awaitRoom("sees Maya online") { it.participants.all { p -> p.isOnline } }
        maya.watching?.cancel()
        ada.awaitRoom("sees that Maya is gone") { it.participants.any { p -> !p.isOnline } }
    }

    @Test
    fun `closing is reported only after the server has confirmed it`() = onDevices {
        val ada = User("Ada")
        val maya = User("Maya")
        val code = ada.create("Login")
        maya.join(code)
        ada.awaitRoom("sees both people") { it.participants.size == 2 && it.isConnected }

        ada.database.goOffline()
        assertFailsWith(RoomFailure.Offline) { ada.rooms.close(code) }
        assertTrue("Closed without the server", ada.seen.none { it == null })
        ada.database.goOnline()
        ada.awaitRoom("is back in the room") { it.isConnected && it.isHost }

        ada.rooms.close(code)
        ada.awaitClosed()
        maya.awaitClosed()
    }

    @Test
    fun `votes of people who left do not count`() = onDevices {
        val ada = User("Ada")
        val maya = User("Maya")
        val code = ada.create("Login")
        maya.join(code)
        val storyId = maya.awaitRoom("sees the room") { it.isConnected }.round.storyId
        maya.rooms.vote(code, storyId, EstimateCard.TwentyOne)
        ada.rooms.vote(code, storyId, EstimateCard.Three)
        maya.rooms.leave(code)
        ada.awaitRoom("sees that Maya left") { it.participants.size == 1 }

        ada.rooms.reveal(code)
        val room = ada.awaitRoom("sees the result") { it.round.phase == RoundPhase.Revealed }
        assertEquals(listOf(EstimateCard.Three), room.round.votes.values.toList())
        assertEquals(1, room.voteCount)
    }

    @Test
    fun `a room that was never closed is deleted by its host a day later`() = onDevices {
        val ada = User("Ada")
        val maya = User("Maya")
        val code = ada.create("Login")
        maya.join(code)
        maya.awaitRoom("sees the room") { it.isConnected }

        ada.rooms.deleteAbandonedRooms()
        assertEquals("A room in use must stay", setOf(code), ada.ownRooms.all().keys)

        ada.now = { System.currentTimeMillis() + Duration.ofHours(25).toMillis() }
        ada.rooms.deleteAbandonedRooms()
        maya.awaitClosed()
        assertTrue(ada.ownRooms.all().isEmpty())
        assertFailsWith(RoomFailure.JoinRejected) { maya.rooms.join(JoinRequest("Maya", code, PASSCODE)) }
    }

    @Test
    fun `a former host leaves the room to the new one`() = onDevices {
        val ada = User("Ada")
        val maya = User("Maya")
        val code = ada.create("Login")
        maya.join(code)
        ada.awaitRoom("sees both people") { it.participants.size == 2 && it.isConnected }
        ada.rooms.leave(code)
        maya.awaitRoom("notices that the host is gone") { it.needsNewHost }
        maya.rooms.takeOver(code)

        ada.now = { System.currentTimeMillis() + Duration.ofHours(25).toMillis() }
        ada.rooms.deleteAbandonedRooms()
        maya.awaitRoom("still has the room") { it.isHost && it.isConnected }
        assertTrue(ada.ownRooms.all().isEmpty())
        assertEquals(setOf(code), maya.ownRooms.all().keys)
    }

    private companion object {
        const val HOST = "127.0.0.1"
        const val AUTH_PORT = 9099
        const val PROJECT = "demo-plandeck"
        const val PASSCODE = "falcon"
        const val TIMEOUT_MILLIS = 10_000L

        /** Set by `firebase emulators:exec`. */
        val databasePort: Int = System.getenv("FIREBASE_DATABASE_EMULATOR_HOST")?.substringAfterLast(':')?.toInt() ?: 0
    }
}

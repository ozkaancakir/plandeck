package com.ozkancakir.plandeck.data.local

import androidx.room.Room
import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.domain.Settings
import com.ozkancakir.plandeck.domain.ThemeMode
import com.ozkancakir.plandeck.testing.SampleRooms
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class LocalStorageTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val database =
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), SessionDatabase::class.java).build()
    private var time = 1_000L
    private val history = LocalSessionHistory(database.sessionDao(), now = { time++ })

    @After
    fun close() = database.close()

    @Test
    fun `session keeps the order and estimates of its stories`() = runTest {
        val room = SampleRooms.voting()
        val id = history.save(room)

        val session = checkNotNull(history.session(id).first())
        assertEquals("Checkout", session.title)
        assertEquals(room.stories.map { it.title }, session.stories.map { it.title })
        assertEquals(EstimateCard.Five, session.stories.first().estimate)
        assertNull(session.stories.last().estimate)
        assertEquals(5, session.totalPoints)
        assertEquals(1, session.estimatedCount)
    }

    @Test
    fun `newest session comes first and deleting removes its stories`() = runTest {
        val old = history.save(SampleRooms.voting())
        val new = history.save(SampleRooms.voting().copy(title = "Search"))
        assertEquals(listOf(new, old), history.sessions.first().map { it.id })

        history.delete(new)
        assertEquals(listOf(old), history.sessions.first().map { it.id })
        assertEquals(5, storyRows())
    }

    @Test
    fun `saving a session again replaces its stories`() = runTest {
        val room = SampleRooms.voting()
        val id = history.save(room)
        assertEquals(
            id,
            history.save(
                room.copy(
                    stories = room.stories.map {
                        it.copy(estimate = EstimateCard.One)
                    }
                ),
                id
            )
        )

        assertEquals(5, history.sessions.first().single().totalPoints)
        assertEquals(5, history.sessions.first().single().estimatedCount)
        assertEquals(5, storyRows())
    }

    private suspend fun storyRows(): Int = withContext(Dispatchers.IO) {
        database.query("SELECT COUNT(*) FROM story", null).use {
            it.moveToFirst()
            it.getInt(0)
        }
    }

    @Test
    fun `settings are stored`() = runTest {
        val file = File(folder.root, "settings.preferences_pb")
        val settings = DataStoreSettings(settingsDataStore(backgroundScope) { file })
        assertEquals(Settings(), settings.settings.first())

        settings.setThemeMode(ThemeMode.Dark)
        settings.setDisplayName("Ada")
        assertEquals(Settings(ThemeMode.Dark, "Ada"), settings.settings.first())
    }

    @Test
    fun `own rooms are remembered until they are closed`() = runTest {
        val file = File(folder.root, "rooms.preferences_pb")
        val settings = DataStoreSettings(settingsDataStore(backgroundScope) { file })
        settings.add("ABC234", openedAt = 5)
        settings.add("K7M4QX", openedAt = 7)
        settings.remove("ABC234")
        settings.remove("ZZZZZZ")
        assertEquals(mapOf("K7M4QX" to 7L), settings.all())
    }

    @Test
    fun `a damaged settings file is replaced`() = runTest {
        val file = File(folder.root, "damaged.preferences_pb").apply { writeText("not a settings file") }
        val settings = DataStoreSettings(settingsDataStore(backgroundScope) { file })

        settings.setDisplayName("Ada")
        assertEquals(Settings(displayName = "Ada"), settings.settings.first())
    }

    @Test
    fun `settings that cannot be written do not stop the app`() = runTest {
        val blocked = File(folder.newFile("not-a-folder"), "settings.preferences_pb")
        val settings = DataStoreSettings(settingsDataStore(backgroundScope) { blocked })

        settings.setDisplayName("Ada")
        assertEquals("", settings.settings.first().displayName)
    }
}

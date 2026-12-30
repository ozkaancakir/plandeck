package com.ozkancakir.plandeck.ui

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import com.ozkancakir.plandeck.AppContainer
import com.ozkancakir.plandeck.R
import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.domain.Settings
import com.ozkancakir.plandeck.testing.FakeSessionHistory
import com.ozkancakir.plandeck.testing.FakeSettingsStore
import com.ozkancakir.plandeck.testing.InMemoryRooms
import com.ozkancakir.plandeck.testing.MainDispatcherRule
import com.ozkancakir.plandeck.ui.theme.PlanDeckTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Runs whole sessions through the real navigation and view models, on a virtual clock. The test plays the teammates. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class AppFlowTest {
    private val dispatcher = StandardTestDispatcher()

    @get:Rule(order = 0)
    val main = MainDispatcherRule(dispatcher)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>(ComposeUiTestConfig(effectContext = dispatcher))

    private val history = FakeSessionHistory()
    private val rooms = InMemoryRooms(now = { dispatcher.scheduler.currentTime })
    private val container = object : AppContainer {
        override val settings = FakeSettingsStore(Settings(displayName = "Ada"))
        override val history = this@AppFlowTest.history
        override val rooms = this@AppFlowTest.rooms
    }

    @Before
    fun startApp() = compose.setContent {
        PlanDeckTheme { AppNavHost(container, Settings()) }
    }

    private fun text(@StringRes id: Int, vararg args: Any) = compose.activity.getString(id, *args)

    private fun click(@StringRes id: Int) = compose.onNodeWithText(text(id)).performClick()

    private fun chooseCard(points: Int) {
        val label = compose.activity.resources.getQuantityString(R.plurals.points, points, points)
        compose.onNodeWithContentDescription(label).performScrollTo().performClick()
    }

    private fun pass(millis: Long) {
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }

    private fun pressBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun type(@StringRes field: Int, value: String) =
        compose.onNode(hasSetTextAction() and hasText(text(field))).performScrollTo().performTextInput(value)

    private fun createRoom(vararg stories: String = arrayOf("Login", "Logout")) {
        click(R.string.create_title)
        type(R.string.field_title, "Checkout")
        type(R.string.field_stories, stories.joinToString("\n"))
        click(R.string.create_submit)
        compose.onNodeWithText(text(R.string.deck_prompt)).assertExists()
    }

    @Test
    fun `host estimates every story and finds the session in the history`() {
        createRoom("Login", "Logout")
        rooms.arrive("Maya")
        listOf("Login", "Logout").forEach { title ->
            compose.onNodeWithText(title).assertExists()
            chooseCard(5)
            rooms.voteAs("Maya", EstimateCard.Eight)
            pass(1_000)
            // Everyone has voted, so the cards are open now.
            compose.onNodeWithText(text(R.string.result_choose)).assertExists()
            chooseCard(8)
            click(if (title == "Logout") R.string.action_save_and_finish else R.string.action_save_and_next)
            pass(1_000)
        }

        compose.onNodeWithText(text(R.string.summary_title)).assertIsDisplayed()
        val session = history.sessions.value.single()
        assertEquals("Checkout", session.title)
        assertTrue(session.stories.all { it.estimate == EstimateCard.Eight })

        click(R.string.action_done)
        compose.onNodeWithText(text(R.string.create_title)).assertExists()
        compose.onNodeWithText(session.title).performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.summary_title)).assertIsDisplayed()
    }

    @Test
    fun `participant joins with a code and follows without host controls`() {
        rooms.openAs("Maya", "Login")
        click(R.string.join_title)
        type(R.string.field_code, "k7m 4qx")
        click(R.string.join_submit)
        compose.onNodeWithText(text(R.string.waiting_for_own_vote)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.action_reveal)).assertDoesNotExist()
        chooseCard(3)
        compose.onNodeWithText(text(R.string.waiting_for_reveal, "Maya")).assertIsDisplayed()

        runBlocking {
            rooms.reveal(InMemoryRooms.CODE)
            pass(1_000)
            compose.onNodeWithText(text(R.string.waiting_for_estimate, "Maya")).assertIsDisplayed()
            rooms.saveEstimate(InMemoryRooms.CODE, "s0", EstimateCard.Three, nextStoryId = null)
            pass(1_000)
            rooms.close(InMemoryRooms.CODE)
        }
        pass(1_000)
        compose.onNodeWithText(text(R.string.summary_title)).assertIsDisplayed()
        assertEquals(EstimateCard.Three, history.sessions.value.single().stories.single().estimate)
    }

    @Test
    fun `a host who is alone sees the code until someone arrives`() {
        createRoom()
        compose.onNodeWithText(text(R.string.room_alone)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.action_invite)).assertIsDisplayed()

        rooms.arrive("Maya")
        pass(1_000)
        compose.onNodeWithText(text(R.string.room_alone)).assertDoesNotExist()
        val votes = compose.activity.resources.getQuantityString(R.plurals.room_vote_count, 0, 0, 2)
        compose.onNodeWithText(votes).assertIsDisplayed()
    }

    @Test
    fun `lowest and highest voters are named if the votes are far apart`() {
        createRoom()
        rooms.arrive("Maya")
        rooms.arrive("Deniz")
        chooseCard(3)
        rooms.voteAs("Deniz", EstimateCard.Five)
        rooms.voteAs("Maya", EstimateCard.TwentyOne)
        pass(1_000)
        compose.onNodeWithText(text(R.string.signal_wide_spread, "Ada (3), Maya (21)")).assertExists()
    }

    @Test
    fun `reveal needs at least one vote`() {
        createRoom()
        compose.onNodeWithText(text(R.string.action_reveal)).assertIsNotEnabled()
        chooseCard(5)
        compose.onNodeWithText(text(R.string.action_reveal)).assertIsEnabled()
    }

    @Test
    fun `back asks before leaving and a session without estimates is not kept`() {
        createRoom()
        pressBack()
        compose.onNodeWithText(text(R.string.leave_title_host)).assertIsDisplayed()
        click(R.string.action_cancel)
        compose.onNodeWithText(text(R.string.leave_title_host)).assertDoesNotExist()

        pressBack()
        click(R.string.action_end_session)
        pass(1_000)
        compose.onNodeWithText(text(R.string.create_title)).assertExists()
        assertEquals(0, history.sessions.value.size)
        assertNull(rooms.room)
    }

    @Test
    fun `host can jump to a story and add new ones`() {
        createRoom()
        compose.onNodeWithContentDescription(text(R.string.action_show_stories)).performClick()
        compose.onNode(hasSetTextAction() and hasText(text(R.string.field_stories))).performTextInput("Audit log")
        compose.onNodeWithContentDescription(text(R.string.action_add_stories)).performClick()
        // The field is empty again, so the text now belongs to the list.
        compose.onNode(hasSetTextAction() and hasText("Audit log")).assertDoesNotExist()
        compose.onNodeWithText("Audit log").performScrollTo().performClick()
        pass(1_000)

        compose.onNodeWithText(text(R.string.stories_title)).assertDoesNotExist()
        compose.onNodeWithText("Audit log").assertIsDisplayed()
    }

    @Test
    fun `back leaves the form without joining`() {
        rooms.openAs("Maya", "Login")
        click(R.string.join_title)
        type(R.string.field_code, InMemoryRooms.CODE)
        compose.onNodeWithContentDescription(text(R.string.action_back)).performClick()
        compose.onNodeWithText(text(R.string.create_title)).assertExists()
        assertEquals(listOf("Maya"), rooms.room?.participants?.map { it.name })
    }

    @Test
    fun `an incomplete form shows what is missing even after scrolling`() {
        click(R.string.create_title)
        val stories = (1..20).joinToString("\n") { "Story $it" }
        type(R.string.field_stories, stories)
        compose.onNodeWithContentDescription(text(R.string.action_add_stories)).performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(20)
        compose.onNodeWithText(text(R.string.field_title)).assertDoesNotExist()

        compose.onNodeWithText(text(R.string.create_submit)).performClick()
        pass(1_000)
        compose.onNodeWithText(text(R.string.error_title), useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `a double tap opens a screen once`() {
        val button = compose.onNodeWithText(text(R.string.create_title)).performScrollTo()
        compose.mainClock.autoAdvance = false
        button.performClick()
        button.performClick()
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText(text(R.string.create_submit)).assertExists()

        pressBack()
        compose.onNodeWithText(text(R.string.join_title)).assertExists()
    }
}

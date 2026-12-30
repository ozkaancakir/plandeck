package com.ozkancakir.plandeck.ui

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.ozkancakir.plandeck.R
import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.domain.Room
import com.ozkancakir.plandeck.domain.RoomFailure
import com.ozkancakir.plandeck.domain.RoundPhase
import com.ozkancakir.plandeck.domain.RoundResult
import com.ozkancakir.plandeck.domain.ThemeMode
import com.ozkancakir.plandeck.testing.NoRoomActions
import com.ozkancakir.plandeck.testing.SampleRooms
import com.ozkancakir.plandeck.ui.create.CreateRoomForm
import com.ozkancakir.plandeck.ui.create.CreateRoomScreen
import com.ozkancakir.plandeck.ui.home.HomeScreen
import com.ozkancakir.plandeck.ui.home.HomeState
import com.ozkancakir.plandeck.ui.join.JoinRoomForm
import com.ozkancakir.plandeck.ui.join.JoinRoomScreen
import com.ozkancakir.plandeck.ui.room.RoomScreen
import com.ozkancakir.plandeck.ui.room.RoomUiState
import com.ozkancakir.plandeck.ui.room.StoriesSheetContent
import com.ozkancakir.plandeck.ui.settings.AppLanguage
import com.ozkancakir.plandeck.ui.settings.SettingsScreen
import com.ozkancakir.plandeck.ui.summary.SummaryScreen
import com.ozkancakir.plandeck.ui.theme.PlanDeckTheme
import com.ozkancakir.plandeck.ui.theme.TableColors
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Renders every screen with the real Android graphics stack and saves it to app/build/screenshots.
 *
 * The test fails if a screen cannot be drawn. The images are for people: they are used in the README and to review
 * design changes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class ScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private fun capture(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        rule.setContent { PlanDeckTheme(dark) { Surface { content() } } }
        rule.waitForIdle()
        val file = File("build/screenshots/$name.png")
        file.parentFile?.mkdirs()
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Composable
    private fun Home(server: Boolean, sessions: Int = 1) = HomeScreen(
        HomeState(server, List(sessions) { SampleRooms.session.copy(id = it.toLong()) }),
        {},
        {},
        {},
        {}
    )

    @Composable
    private fun RoomOf(room: Room, message: RoomFailure? = null) {
        val result = if (room.round.phase == RoundPhase.Revealed) RoundResult.of(room.round.votes.values) else null
        val choice = result?.suggestion.takeIf { result?.needsDiscussion == false }
        RoomScreen(RoomUiState.Active(room, result, choice, message = message), NoRoomActions) {}
    }

    @Composable
    private fun Create(form: CreateRoomForm, failure: RoomFailure? = null) =
        CreateRoomScreen(form, isBusy = false, failure, {}, {}, {}, {}, {})

    private val filledForm = CreateRoomForm(
        name = "Ada",
        title = "Checkout",
        stories = SampleRooms.voting().stories.map { it.title }
    )

    /** The visible part of the adaptive icon, and its one-colour version for themed icons. */
    @Test fun icon() = capture("icon") {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LauncherIcon(TableColors.felt, R.drawable.ic_launcher_foreground, tint = null)
            LauncherIcon(Color(0xFFDFE3FF), R.drawable.ic_launcher_monochrome, tint = Color(0xFF101A5C))
        }
    }

    @Composable
    private fun LauncherIcon(background: Color, @DrawableRes foreground: Int, tint: Color?) = Box(
        Modifier.size(144.dp).clip(RoundedCornerShape(36.dp)).background(background),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painterResource(foreground),
            contentDescription = null,
            Modifier.requiredSize(216.dp),
            colorFilter = tint?.let { ColorFilter.tint(it) }
        )
    }

    @Test fun home() = capture("home") { Home(server = true) }

    @Test fun homeDark() = capture("home-dark", dark = true) { Home(server = true) }

    @Test fun homeNoServer() = capture("home-no-server") { Home(server = false, sessions = 0) }

    @Test fun create() = capture("create") { Create(filledForm) }

    @Test fun createErrors() = capture("create-errors") {
        Create(CreateRoomForm(showErrors = true), failure = RoomFailure.Offline)
    }

    @Test fun join() = capture("join") {
        JoinRoomScreen(JoinRoomForm(name = "Maya", code = "K7M4QX"), isBusy = false, null, {}, {}, {})
    }

    @Test fun joinFailedDark() = capture("join-failed-dark", dark = true) {
        val form = JoinRoomForm(name = "Maya", code = "K7M4QX", passcode = "falcon")
        JoinRoomScreen(form, isBusy = false, RoomFailure.JoinRejected, {}, {}, {})
    }

    @Test fun roomVoting() = capture("room-voting") {
        RoomOf(SampleRooms.voting(deadline = System.currentTimeMillis() + 18_500))
    }

    @Test fun roomVotingDark() = capture("room-voting-dark", dark = true) {
        RoomOf(SampleRooms.voting(deadline = System.currentTimeMillis() + 18_500))
    }

    @Test fun roomVotingParticipant() = capture("room-voting-participant") {
        RoomOf(SampleRooms.voting(selfId = "lena"))
    }

    @Test fun roomInvitation() = capture("room-invitation") { RoomOf(SampleRooms.alone) }

    @Test fun roomLargeTeam() = capture("room-voting-large-team", dark = true) { RoomOf(SampleRooms.largeTeam) }

    @Test fun roomResult() = capture("room-result") { RoomOf(SampleRooms.revealed()) }

    @Test fun roomResultDark() = capture("room-result-dark", dark = true) { RoomOf(SampleRooms.revealed()) }

    @Test fun roomDisputed() = capture("room-disputed") { RoomOf(SampleRooms.disputed()) }

    @Test fun roomNoVotes() = capture("room-no-votes") { RoomOf(SampleRooms.revealed(votes = emptyMap())) }

    @Test fun roomHostMissing() = capture("room-host-missing") {
        val room = SampleRooms.voting(selfId = "maya")
        RoomOf(room.copy(participants = room.participants.map { it.copy(isOnline = it.id != room.hostId) }))
    }

    @Test fun roomReconnecting() = capture("room-reconnecting-dark", dark = true) {
        RoomOf(SampleRooms.voting().copy(isConnected = false))
    }

    @Test fun roomLoading() = capture("room-loading") {
        RoomScreen(RoomUiState.Loading(isSlow = true), NoRoomActions) {}
    }

    @Test fun roomFailed() = capture("room-failed") {
        RoomScreen(RoomUiState.Failed(RoomFailure.JoinRejected), NoRoomActions) {}
    }

    @Test fun stories() = capture("stories") {
        StoriesSheetContent(SampleRooms.voting(), isBusy = false, error = null, {}, { _, _ -> })
    }

    @Test fun summary() = capture("summary") { SummaryScreen(SampleRooms.session, {}, {}) }

    @Test fun summaryDark() = capture("summary-dark", dark = true) { SummaryScreen(SampleRooms.session, {}, {}) }

    @Test fun settings() = capture("settings") {
        SettingsScreen(ThemeMode.System, AppLanguage.System, "1.0.0", {}, {}, {})
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-420dpi")
    fun roomLandscape() = capture("room-voting-landscape") { RoomOf(SampleRooms.voting()) }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-420dpi")
    fun homeLandscape() = capture("home-landscape") { Home(server = true, sessions = 2) }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun roomTablet() = capture("room-result-tablet") { RoomOf(SampleRooms.revealed()) }

    @Test
    @Config(qualifiers = "tr-w411dp-h891dp-420dpi")
    fun homeTurkish() = capture("home-tr") { Home(server = true) }

    @Test
    @Config(qualifiers = "tr-w411dp-h891dp-420dpi")
    fun roomTurkish() = capture("room-result-tr") { RoomOf(SampleRooms.disputed()) }

    @Test
    @Config(qualifiers = "w320dp-h568dp-xhdpi")
    fun roomSmallPhone() = capture("room-voting-small") { RoomOf(SampleRooms.voting()) }

    @Test
    fun roomLargeFont() {
        RuntimeEnvironment.setFontScale(2f)
        capture("room-voting-font-200") { RoomOf(SampleRooms.voting(deadline = System.currentTimeMillis() + 18_500)) }
    }

    @Test
    fun resultLargeFont() {
        RuntimeEnvironment.setFontScale(2f)
        capture("room-result-font-200") { RoomOf(SampleRooms.revealed()) }
    }
}

package com.ozkancakir.plandeck.ui.room

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.ozkancakir.plandeck.R
import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.domain.Room
import com.ozkancakir.plandeck.domain.RoomCode
import com.ozkancakir.plandeck.ui.components.ActionIcon
import com.ozkancakir.plandeck.ui.components.FullScreenMessage
import com.ozkancakir.plandeck.ui.components.Notice
import com.ozkancakir.plandeck.ui.components.ScreenTopBar
import com.ozkancakir.plandeck.ui.components.message
import com.ozkancakir.plandeck.ui.components.shareText
import com.ozkancakir.plandeck.ui.theme.Spacing

/** Everything the user can do in a room. */
interface RoomActions {
    fun vote(card: EstimateCard)
    fun startTimer()
    fun reveal()
    fun voteAgain()
    fun choose(card: EstimateCard)
    fun saveEstimate()
    fun selectStory(storyId: String)

    /** Calls [onAdded] once the stories are in the list, so the text is not lost if that fails. */
    fun addStories(text: String, onAdded: () -> Unit)
    fun takeOver()
    fun endSession()
    fun leave()
    fun onMessageShown()
}

@Composable
fun RoomScreen(state: RoomUiState, actions: RoomActions, onBackToStart: () -> Unit) {
    when (state) {
        is RoomUiState.Loading -> StatusScreen(
            title = stringResource(R.string.room_connecting),
            text = stringResource(if (state.isSlow) R.string.room_connecting_slow else R.string.room_connecting_text),
            isLoading = true,
            onBackToStart = onBackToStart
        )

        is RoomUiState.Failed -> StatusScreen(
            title = stringResource(R.string.room_unavailable),
            text = stringResource(state.failure.message),
            isLoading = false,
            onBackToStart = onBackToStart
        )

        is RoomUiState.Active -> ActiveRoom(state, actions)

        is RoomUiState.Finished -> Unit
    }
}

@Composable
private fun StatusScreen(title: String, text: String, isLoading: Boolean, onBackToStart: () -> Unit) {
    Scaffold(topBar = { ScreenTopBar(title = "", onBack = onBackToStart) }) { padding ->
        FullScreenMessage(title, text, Modifier.padding(padding), isLoading) {
            TextButton(onBackToStart) { Text(stringResource(R.string.action_back_to_start)) }
        }
    }
}

@Composable
private fun ActiveRoom(state: RoomUiState.Active, actions: RoomActions) {
    val room = state.room
    val context = LocalContext.current
    val invitation = stringResource(R.string.room_invitation, room.title, RoomCode.format(room.code))
    val invite = { context.shareText(invitation) }
    var showStories by rememberSaveable { mutableStateOf(false) }
    var showLeaveDialog by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }

    BackHandler { showLeaveDialog = true }
    KeepScreenOn()

    val message = state.message?.let { stringResource(it.message) }
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            actions.onMessageShown()
        }
    }

    Scaffold(
        topBar = {
            RoomTopBar(
                room = room,
                onLeave = { showLeaveDialog = true },
                onInvite = invite,
                onShowStories = { showStories = true }
            )
        },
        bottomBar = { RoomBottomBar(state, actions) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding -> RoomBody(state, actions, invite, padding) }

    if (showStories) {
        StoriesSheet(
            room = room,
            isBusy = state.isBusy,
            error = message,
            onSelect = {
                showStories = false
                actions.selectStory(it)
            },
            onAdd = actions::addStories,
            onDismiss = { showStories = false }
        )
    }
    if (showLeaveDialog) {
        LeaveDialog(
            isHost = room.isHost,
            onLeave = {
                showLeaveDialog = false
                actions.leave()
            },
            onEndSession = {
                showLeaveDialog = false
                actions.endSession()
            },
            onDismiss = { showLeaveDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoomTopBar(room: Room, onLeave: () -> Unit, onInvite: () -> Unit, onShowStories: () -> Unit) {
    TopAppBar(
        title = {
            Column {
                Text(
                    room.title,
                    Modifier.semantics { heading() },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val spokenCode = stringResource(R.string.room_code, room.code.toList().joinToString(" "))
                Text(
                    stringResource(R.string.room_code, RoomCode.format(room.code)),
                    Modifier.semantics { contentDescription = spokenCode },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        navigationIcon = { ActionIcon(R.drawable.ic_close, R.string.action_leave, onLeave) },
        actions = {
            ActionIcon(R.drawable.ic_group_add, R.string.action_invite, onInvite)
            ActionIcon(R.drawable.ic_format_list_bulleted, R.string.action_show_stories, onShowStories)
        }
    )
}

/** One column on phones. On wide screens the story and the table stay visible next to the cards. */
@Composable
private fun RoomBody(state: RoomUiState.Active, actions: RoomActions, onInvite: () -> Unit, padding: PaddingValues) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
        val viewportHeight = maxHeight
        if (maxWidth >= Spacing.twoPaneWidth) {
            TwoPanes(first = { StoryAndTable(state, actions, onInvite) }, second = { CardsOrResult(state, actions) })
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    // Keeps the deck close to the thumb when there is room to spare.
                    .heightIn(min = viewportHeight).padding(Spacing.m),
                verticalArrangement = if (state.result == null) Arrangement.SpaceBetween else Arrangement.Top
            ) {
                Column { StoryAndTable(state, actions, onInvite) }
                Column(Modifier.padding(top = Spacing.l)) { CardsOrResult(state, actions) }
            }
        }
    }
}

/** Two columns that scroll independently, for wide screens. */
@Composable
private fun TwoPanes(first: @Composable () -> Unit, second: @Composable () -> Unit) {
    Row(
        Modifier.widthIn(max = Spacing.maxTwoPaneWidth).fillMaxSize().padding(horizontal = Spacing.m),
        horizontalArrangement = Arrangement.spacedBy(Spacing.l)
    ) {
        listOf(first, second).forEach { pane ->
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = Spacing.m)
            ) {
                pane()
            }
        }
    }
}

@Composable
private fun StoryAndTable(state: RoomUiState.Active, actions: RoomActions, onInvite: () -> Unit) {
    val room = state.room
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        if (!room.isConnected) Notice(stringResource(R.string.room_reconnecting), R.drawable.ic_wifi_off)
        if (room.needsNewHost && room.isConnected) {
            Notice(stringResource(R.string.room_host_missing), R.drawable.ic_star) {
                Button(actions::takeOver, enabled = !state.isBusy) { Text(stringResource(R.string.action_take_over)) }
            }
        }
        StoryHeader(room)
        Table(room, state.result, onInvite)
    }
}

@Composable
private fun CardsOrResult(state: RoomUiState.Active, actions: RoomActions) {
    val result = state.result
    if (result == null) {
        Deck(selected = state.room.round.ownVote, onSelect = actions::vote)
    } else {
        ResultPane(result, state.room, choice = state.choice, onChoose = actions::choose)
    }
}

/** Phones must not lock while the team is talking about a story. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

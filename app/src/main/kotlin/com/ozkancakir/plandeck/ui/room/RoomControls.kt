package com.ozkancakir.plandeck.ui.room

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ozkancakir.plandeck.R
import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.domain.Room
import com.ozkancakir.plandeck.domain.RoundPhase
import com.ozkancakir.plandeck.domain.Story
import com.ozkancakir.plandeck.ui.components.BottomActions
import com.ozkancakir.plandeck.ui.components.CardFace
import com.ozkancakir.plandeck.ui.components.SubmitButton
import com.ozkancakir.plandeck.ui.components.description
import com.ozkancakir.plandeck.ui.create.StoryTextField
import com.ozkancakir.plandeck.ui.theme.Spacing

@Composable
internal fun RoomBottomBar(state: RoomUiState.Active, actions: RoomActions) {
    val room = state.room
    BottomActions {
        when {
            !room.isHost -> Text(
                room.waitingText(),
                Modifier.fillMaxWidth().padding(vertical = 12.dp),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )

            room.round.phase == RoundPhase.Voting -> {
                if (room.round.deadline == null) {
                    SecondaryButton(R.string.action_start_timer, actions::startTimer, enabled = !state.isBusy)
                }
                SubmitButton(
                    stringResource(R.string.action_reveal),
                    isBusy = state.isBusy,
                    onClick = actions::reveal,
                    modifier = Modifier.weight(1f).heightIn(min = Spacing.actionHeight),
                    // A running timer can always be cut short, even if nobody votes.
                    enabled = room.voteCount > 0 || room.round.deadline != null
                )
            }

            else -> {
                SecondaryButton(R.string.action_vote_again, actions::voteAgain, enabled = !state.isBusy)
                val isLast = room.nextStory == null
                SubmitButton(
                    stringResource(if (isLast) R.string.action_save_and_finish else R.string.action_save_and_next),
                    isBusy = state.isBusy,
                    onClick = actions::saveEstimate,
                    modifier = Modifier.weight(1f).heightIn(min = Spacing.actionHeight),
                    enabled = state.choice != null
                )
            }
        }
    }
}

@Composable
private fun RowScope.SecondaryButton(@StringRes text: Int, onClick: () -> Unit, enabled: Boolean) =
    OutlinedButton(onClick, Modifier.weight(1f).heightIn(min = Spacing.actionHeight), enabled) {
        Text(stringResource(text), textAlign = TextAlign.Center)
    }

@Composable
private fun Room.waitingText(): String {
    val hostName = host?.name ?: stringResource(R.string.room_host_fallback)
    return when {
        needsNewHost -> stringResource(R.string.waiting_for_host)
        round.phase == RoundPhase.Revealed -> stringResource(R.string.waiting_for_estimate, hostName)
        round.ownVote == null -> stringResource(R.string.waiting_for_own_vote)
        else -> stringResource(R.string.waiting_for_reveal, hostName)
    }
}

/** All stories of the session. The host can jump to any story and add new ones. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StoriesSheet(
    room: Room,
    isBusy: Boolean,
    error: String?,
    onSelect: (String) -> Unit,
    onAdd: (String, onAdded: () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    ModalBottomSheet(onDismiss, sheetState = sheetState) {
        StoriesSheetContent(room, isBusy, error, onSelect, onAdd)
    }
}

@Composable
internal fun StoriesSheetContent(
    room: Room,
    isBusy: Boolean,
    error: String?,
    onSelect: (String) -> Unit,
    onAdd: (String, onAdded: () -> Unit) -> Unit
) {
    var input by rememberSaveable { mutableStateOf("") }
    Column(Modifier.padding(horizontal = Spacing.m)) {
        Text(
            stringResource(R.string.stories_title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge
        )
        if (room.isHost) {
            Text(
                stringResource(R.string.stories_host_hint),
                Modifier.padding(top = Spacing.xs),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LazyColumn(Modifier.weight(1f, fill = false).padding(top = Spacing.s)) {
            items(room.stories, key = { it.id }) { story ->
                val isCurrent = story.id == room.round.storyId
                val canSelect = room.isHost && !isCurrent && !isBusy
                StoryRow(story, isCurrent, onClick = { onSelect(story.id) }.takeIf { canSelect })
                HorizontalDivider()
            }
        }
        if (room.isHost) {
            StoryTextField(
                value = input,
                onValueChange = { input = it },
                onAdd = { onAdd(input) { input = "" } },
                storyCount = room.stories.size,
                modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.m),
                error = error,
                isBusy = isBusy
            )
        }
    }
}

@Composable
private fun StoryRow(story: Story, isCurrent: Boolean, onClick: (() -> Unit)?) {
    val label = stringResource(R.string.action_estimate_story)
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClickLabel = label, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(story.title, style = MaterialTheme.typography.bodyLarge)
            if (isCurrent) {
                Text(
                    stringResource(R.string.stories_current),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        EstimateBadge(story.estimate)
    }
}

/** The agreed estimate of a story, or a dash if there is none yet. */
@Composable
fun EstimateBadge(estimate: EstimateCard?, modifier: Modifier = Modifier) {
    if (estimate == null) {
        val description = stringResource(R.string.not_estimated)
        Text(
            "–",
            modifier.semantics { contentDescription = description },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        val description = estimate.description()
        CardFace(
            estimate,
            modifier.size(width = 44.dp, height = 36.dp).clearAndSetSemantics { contentDescription = description },
            shape = MaterialTheme.shapes.small,
            style = MaterialTheme.typography.titleMedium
        )
    }
}

@Composable
internal fun LeaveDialog(isHost: Boolean, onLeave: () -> Unit, onEndSession: () -> Unit, onDismiss: () -> Unit) {
    val title = if (isHost) R.string.leave_title_host else R.string.leave_title
    val text = if (isHost) R.string.leave_text_host else R.string.leave_text
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(text)) },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                TextButton(onLeave) { Text(stringResource(R.string.action_leave)) }
                if (isHost) TextButton(onEndSession) { Text(stringResource(R.string.action_end_session)) }
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

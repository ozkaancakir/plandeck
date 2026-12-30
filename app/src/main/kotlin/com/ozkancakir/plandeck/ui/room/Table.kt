package com.ozkancakir.plandeck.ui.room

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ozkancakir.plandeck.R
import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.domain.Participant
import com.ozkancakir.plandeck.domain.Room
import com.ozkancakir.plandeck.domain.RoomCode
import com.ozkancakir.plandeck.domain.RoundPhase
import com.ozkancakir.plandeck.domain.RoundResult
import com.ozkancakir.plandeck.ui.components.CardBack
import com.ozkancakir.plandeck.ui.components.CardFace
import com.ozkancakir.plandeck.ui.components.description
import com.ozkancakir.plandeck.ui.components.initials
import com.ozkancakir.plandeck.ui.theme.Spacing
import com.ozkancakir.plandeck.ui.theme.TableColors
import kotlinx.coroutines.delay

/**
 * The team around a table. Everyone has a card in front of them, and the middle says what is going on: the code while
 * the host is still alone, then the votes and the countdown, and finally the result.
 */
@Composable
internal fun Table(room: Room, result: RoundResult?, onInvite: () -> Unit) {
    val people = room.participants.withIndex().toList()
    // A small team fits into one row, which leaves more space for the deck.
    val firstRow = if (people.size <= SEATS_PER_ROW) people else people.take((people.size + 1) / 2)
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = TableColors.top,
        contentColor = TableColors.content,
        border = BorderStroke(3.dp, TableColors.rim)
    ) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = Spacing.m),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Seats(room, firstRow)
            Box(Modifier.heightIn(min = 56.dp), contentAlignment = Alignment.Center) {
                when {
                    result != null -> ResultOnTable(result, room)
                    room.participants.size == 1 -> Invitation(room.code, onInvite)
                    else -> VotesOnTable(room)
                }
            }
            if (firstRow.size < people.size) Seats(room, people.drop(firstRow.size))
        }
    }
}

/** Nobody else is here yet, so the most important thing is how the others get in. */
@Composable
private fun Invitation(code: String, onInvite: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.s)
    ) {
        Text(
            stringResource(R.string.room_alone),
            style = MaterialTheme.typography.bodyMedium,
            color = TableColors.muted,
            textAlign = TextAlign.Center
        )
        val spokenCode = stringResource(R.string.room_code, code.toList().joinToString(" "))
        Text(
            RoomCode.format(code),
            Modifier.semantics { contentDescription = spokenCode },
            style = MaterialTheme.typography.displayMedium
        )
        Button(
            onInvite,
            colors = ButtonDefaults.buttonColors(
                containerColor = TableColors.accent,
                contentColor = TableColors.onAccent
            )
        ) {
            Icon(painterResource(R.drawable.ic_group_add), contentDescription = null, Modifier.size(20.dp))
            Text(stringResource(R.string.action_invite), Modifier.padding(start = Spacing.s))
        }
    }
}

@Composable
private fun VotesOnTable(room: Room) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            pluralStringResource(R.plurals.room_vote_count, room.voteCount, room.voteCount, room.participants.size),
            Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        room.round.deadline?.let { Countdown(it) }
    }
}

@Composable
private fun Countdown(deadline: Long) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(deadline) {
        while (now < deadline) {
            now = System.currentTimeMillis()
            // Wake up when the displayed second changes.
            delay(((deadline - now) % MILLIS_PER_SECOND).coerceAtLeast(MIN_TICK_MILLIS))
        }
    }
    val seconds = ((deadline - now).coerceAtLeast(0) / MILLIS_PER_SECOND).toInt()
    val description = pluralStringResource(R.plurals.seconds_left, seconds, seconds)
    Surface(
        Modifier.clearAndSetSemantics { contentDescription = description },
        shape = MaterialTheme.shapes.medium,
        color = TableColors.accent,
        contentColor = TableColors.onAccent
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(R.drawable.ic_timer), contentDescription = null, Modifier.size(20.dp))
            Text(seconds.toString(), style = MaterialTheme.typography.titleLarge)
        }
    }
}

/** Appears after the last card has turned, so it does not give the result away. */
@Composable
private fun ResultOnTable(result: RoundResult, room: Room) {
    val appearance = remember(room.round.storyId) { Animatable(0f) }
    LaunchedEffect(room.round.storyId) {
        appearance.animateTo(1f, tween(FLIP_MILLIS, delayMillis = flipDelay(room.participants.size)))
    }
    Row(
        Modifier.graphicsLayer {
            alpha = appearance.value
            scaleX = 0.9f + 0.1f * appearance.value
            scaleY = scaleX
        },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        result.leaders.take(MAX_LEADERS).forEach { card ->
            CardFace(
                card,
                Modifier.size(width = 50.dp, height = 68.dp).clearAndSetSemantics {},
                shape = MaterialTheme.shapes.small,
                border = null,
                elevation = 6.dp
            )
        }
        Text(
            result.headline(),
            Modifier.weight(1f, fill = false).semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
            style = MaterialTheme.typography.titleLarge
        )
    }
}

@Composable
private fun RoundResult.headline(): String {
    val suggestion = suggestion
    return when {
        totalVotes == 0 -> stringResource(R.string.result_no_votes)
        suggestion == null -> stringResource(R.string.result_no_number)
        leaders.size > 1 -> stringResource(R.string.result_tie, leaders.joinToString { it.points.toString() })
        isConsensus -> stringResource(R.string.result_consensus, suggestion.points ?: 0)
        else -> stringResource(R.string.result_most_voted, suggestion.points ?: 0)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Seats(room: Room, people: List<IndexedValue<Participant>>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        people.forEach { (index, participant) ->
            Seat(
                participant = participant,
                isSelf = participant.id == room.selfId,
                isHost = participant.id == room.hostId,
                isRevealed = room.round.phase == RoundPhase.Revealed,
                vote = room.round.votes[participant.id],
                flipDelayMillis = flipDelay(index)
            )
        }
    }
}

/** A teammate and the card in front of them: none yet, face down, or face up after the reveal. */
@Composable
private fun Seat(
    participant: Participant,
    isSelf: Boolean,
    isHost: Boolean,
    isRevealed: Boolean,
    vote: EstimateCard?,
    flipDelayMillis: Int
) {
    val status = when {
        vote != null -> vote.description()
        isRevealed -> stringResource(R.string.seat_no_vote)
        participant.hasVoted -> stringResource(R.string.seat_voted)
        !participant.isOnline -> stringResource(R.string.seat_offline)
        else -> stringResource(R.string.seat_thinking)
    }
    val offline = stringResource(R.string.seat_offline).takeIf { !participant.isOnline && it != status }
    val fullStatus = listOfNotNull(status, offline).joinToString()
    val name = if (isSelf) stringResource(R.string.seat_self, participant.name) else participant.name
    val description = if (isHost) {
        stringResource(R.string.seat_description_host, name, fullStatus)
    } else {
        stringResource(R.string.seat_description, name, fullStatus)
    }
    Column(
        Modifier.width(seatWidth()).clearAndSetSemantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.alpha(if (participant.isOnline) 1f else OFFLINE_ALPHA)) {
            if (participant.hasVoted || vote != null) {
                SeatCard(vote, flipDelayMillis)
            } else {
                EmptyPlace(participant.name)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            if (isHost) SeatIcon(R.drawable.ic_star, TableColors.accent)
            if (!participant.isOnline) SeatIcon(R.drawable.ic_wifi_off, TableColors.muted)
            Text(
                participant.name,
                style = MaterialTheme.typography.labelMedium,
                color = if (isSelf) TableColors.accent else TableColors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** The seat describes itself in words, so its icons need no description. */
@Composable
private fun SeatIcon(@DrawableRes icon: Int, tint: Color) =
    Icon(painterResource(icon), contentDescription = null, Modifier.size(14.dp), tint = tint)

/** Grows with the font size, so names stay readable. */
@Composable
private fun seatWidth(): Dp = (68.dp * LocalDensity.current.fontScale).coerceIn(68.dp, 120.dp)

private val seatCardSize = Modifier.size(width = 46.dp, height = 62.dp)

/** Where the card will lie. The initials show who the table is waiting for. */
@Composable
private fun EmptyPlace(name: String) {
    val locale = LocalConfiguration.current.locales[0]
    Box(
        seatCardSize.drawBehind {
            val stroke = 1.5.dp.toPx()
            drawRoundRect(
                TableColors.muted.copy(alpha = 0.7f),
                cornerRadius = CornerRadius(8.dp.toPx()),
                style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
            )
        },
        contentAlignment = Alignment.Center
    ) {
        Text(
            initials(name, locale),
            style = MaterialTheme.typography.titleMedium,
            color = TableColors.muted,
            maxLines = 1
        )
    }
}

@Composable
private fun SeatCard(vote: EstimateCard?, flipDelayMillis: Int) {
    // The system setting "remove animations" makes this jump to the end.
    val rotation by animateFloatAsState(
        targetValue = if (vote != null) 180f else 0f,
        animationSpec = tween(FLIP_MILLIS, delayMillis = if (vote != null) flipDelayMillis else 0),
        label = "flip"
    )
    Box(
        seatCardSize.graphicsLayer {
            rotationY = rotation
            cameraDistance = 12f * density
        }
    ) {
        if (vote != null && rotation > 90f) {
            CardFace(
                vote,
                Modifier.fillMaxSize().graphicsLayer { rotationY = 180f },
                shape = MaterialTheme.shapes.small,
                style = MaterialTheme.typography.headlineSmall,
                border = null
            )
        } else {
            CardBack(Modifier.fillMaxSize())
        }
    }
}

/** The cards turn one after the other, but a large team does not have to wait longer than a small one. */
private fun flipDelay(index: Int): Int = index.coerceAtMost(MAX_STAGGERED_FLIPS) * FLIP_STAGGER_MILLIS

private const val SEATS_PER_ROW = 4
private const val MAX_LEADERS = 2
private const val MILLIS_PER_SECOND = 1_000L
private const val MIN_TICK_MILLIS = 50L
private const val FLIP_MILLIS = 350
private const val FLIP_STAGGER_MILLIS = 60
private const val MAX_STAGGERED_FLIPS = 10
private const val OFFLINE_ALPHA = 0.5f

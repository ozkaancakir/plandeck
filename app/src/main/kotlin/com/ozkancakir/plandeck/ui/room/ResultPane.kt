package com.ozkancakir.plandeck.ui.room

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ozkancakir.plandeck.R
import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.domain.Room
import com.ozkancakir.plandeck.domain.RoundResult
import com.ozkancakir.plandeck.domain.Signal
import com.ozkancakir.plandeck.domain.VoteCount
import com.ozkancakir.plandeck.ui.components.CardFace
import com.ozkancakir.plandeck.ui.components.Notice
import com.ozkancakir.plandeck.ui.components.cardBorder
import com.ozkancakir.plandeck.ui.components.description
import com.ozkancakir.plandeck.ui.theme.Spacing
import com.ozkancakir.plandeck.ui.theme.colors

@Composable
internal fun ResultPane(result: RoundResult, room: Room, choice: EstimateCard?, onChoose: (EstimateCard) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        if (result.totalVotes > 0) VoteDistribution(result.distribution)
        result.signals.forEach { signal ->
            val text = if (signal == Signal.WideSpread) {
                stringResource(signal.message, room.outermostVoters())
            } else {
                stringResource(signal.message)
            }
            Notice(text, signal.icon)
        }
        if (room.isHost) {
            Text(
                stringResource(R.string.result_choose),
                Modifier.padding(top = Spacing.s).semantics { heading() },
                style = MaterialTheme.typography.titleMedium
            )
            CardGrid(
                cards = EstimateCard.numeric,
                selected = choice,
                onSelect = onChoose,
                columns = 6,
                aspectRatio = 1f,
                style = MaterialTheme.typography.titleLarge
            )
        }
    }
}

/** Who voted lowest and highest, for example "Deniz (3), Ada (13)". They have the most to explain. */
private fun Room.outermostVoters(): String {
    val numbers = round.votes.filterValues { it.isNumeric }
    val outermost = setOf(numbers.values.min(), numbers.values.max())
    return participants
        .mapNotNull { person -> numbers[person.id]?.takeIf { it in outermost }?.let { person.name to it } }
        .sortedBy { (_, card) -> card }
        .joinToString { (name, card) -> "$name (${card.points})" }
}

/** One bar per card that was played. Colour repeats the size, the label and the count carry the information. */
@Composable
private fun VoteDistribution(distribution: List<VoteCount>) {
    val highest = distribution.maxOf { it.count }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        distribution.forEach { (card, count) ->
            val votes = pluralStringResource(R.plurals.votes, count, count)
            val description = stringResource(R.string.result_row_description, card.description(), votes)
            Row(
                Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CardFace(
                    card,
                    Modifier.size(width = 44.dp, height = 36.dp),
                    shape = MaterialTheme.shapes.small,
                    style = MaterialTheme.typography.titleMedium
                )
                Box(Modifier.weight(1f)) {
                    Surface(
                        Modifier.fillMaxWidth(count / highest.toFloat()).height(20.dp),
                        shape = MaterialTheme.shapes.extraSmall,
                        color = card.colors.container,
                        border = cardBorder(),
                        content = {}
                    )
                }
                Text(votes, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@get:StringRes
private val Signal.message: Int
    get() = when (this) {
        Signal.TooBig -> R.string.signal_too_big
        Signal.Unclear -> R.string.signal_unclear
        Signal.WideSpread -> R.string.signal_wide_spread
        Signal.BreakRequested -> R.string.signal_break
    }

private val Signal.icon: Int
    get() = when (this) {
        Signal.TooBig -> R.drawable.ic_all_inclusive
        Signal.Unclear -> R.drawable.ic_help
        Signal.WideSpread -> R.drawable.ic_forum
        Signal.BreakRequested -> R.drawable.ic_local_cafe
    }

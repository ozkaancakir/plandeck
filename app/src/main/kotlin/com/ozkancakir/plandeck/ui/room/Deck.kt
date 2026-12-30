package com.ozkancakir.plandeck.ui.room

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.ozkancakir.plandeck.R
import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.ui.components.CardFace
import com.ozkancakir.plandeck.ui.components.cardBorder
import com.ozkancakir.plandeck.ui.components.description
import com.ozkancakir.plandeck.ui.theme.Spacing

/** The full deck. The vote can be changed until the reveal. */
@Composable
internal fun Deck(selected: EstimateCard?, onSelect: (EstimateCard) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(if (selected == null) R.string.deck_prompt else R.string.deck_prompt_voted),
            style = MaterialTheme.typography.titleMedium
        )
        CardGrid(EstimateCard.entries, selected, onSelect, columns = 5, aspectRatio = 5f / 6.6f, showCorners = true)
    }
}

/** A single-choice group of cards. */
@Composable
internal fun CardGrid(
    cards: List<EstimateCard>,
    selected: EstimateCard?,
    onSelect: (EstimateCard) -> Unit,
    columns: Int,
    aspectRatio: Float,
    style: TextStyle = MaterialTheme.typography.displaySmall,
    showCorners: Boolean = false
) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        cards.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                row.forEach { card ->
                    SelectableCard(
                        card = card,
                        style = style,
                        showCorners = showCorners,
                        isSelected = card == selected,
                        onClick = { onSelect(card) },
                        modifier = Modifier.weight(1f).aspectRatio(aspectRatio)
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectableCard(
    card: EstimateCard,
    style: TextStyle,
    showCorners: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val haptics = LocalHapticFeedback.current
    val description = card.description()
    val lift by animateDpAsState(if (isSelected) (-8).dp else 0.dp, label = "lift")
    CardFace(
        card,
        modifier
            .offset { IntOffset(0, lift.roundToPx()) }
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected = isSelected, role = Role.RadioButton) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .semantics { contentDescription = description },
        style = style,
        border = if (isSelected) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else cardBorder(),
        showCorners = showCorners
    )
}

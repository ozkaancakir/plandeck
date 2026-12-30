package com.ozkancakir.plandeck.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozkancakir.plandeck.R
import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.ui.theme.TableColors
import com.ozkancakir.plandeck.ui.theme.colors

/**
 * The front of a card. The caller sets the size, and the number shrinks if it would not fit.
 *
 * @param showCorners repeats the value in two corners, as on a printed card. Only for cards that are large enough.
 */
@Composable
fun CardFace(
    card: EstimateCard,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
    style: TextStyle = MaterialTheme.typography.displaySmall,
    border: BorderStroke? = cardBorder(),
    elevation: Dp = 0.dp,
    showCorners: Boolean = false
) {
    val colors = card.colors
    Surface(
        modifier,
        shape = shape,
        color = colors.container,
        contentColor = colors.content,
        shadowElevation = elevation,
        border = border
    ) {
        Box(Modifier.fillMaxSize()) {
            if (showCorners) {
                CornerIndex(card, Modifier.align(Alignment.TopStart).padding(start = 7.dp, top = 5.dp))
                CornerIndex(card, Modifier.align(Alignment.BottomEnd).padding(end = 7.dp, bottom = 5.dp).rotate(180f))
            }
            Box(Modifier.fillMaxSize().padding(4.dp), contentAlignment = Alignment.Center) {
                val icon = card.icon
                if (icon != null) {
                    Icon(painterResource(icon), contentDescription = null)
                } else {
                    Text(
                        text = card.points.toString(),
                        // A fixed line height would push large text out of a small card.
                        style = style.copy(lineHeight = TextUnit.Unspecified),
                        maxLines = 1,
                        softWrap = false,
                        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize)
                    )
                }
            }
        }
    }
}

@Composable
private fun CornerIndex(card: EstimateCard, modifier: Modifier) {
    val icon = card.icon
    if (icon != null) {
        Icon(painterResource(icon), contentDescription = null, modifier.padding(top = 2.dp).size(12.dp))
    } else {
        Text(
            card.points.toString(),
            modifier,
            // The corners are decoration that repeats the number, so they do not grow with the font size.
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = with(LocalDensity.current) { 12.dp.toSp() },
                lineHeight = TextUnit.Unspecified
            )
        )
    }
}

/** Keeps the darkest cards visible on a dark background and the lightest ones on a light background. */
@Composable
fun cardBorder(): BorderStroke = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f))

/** The back of every card: the same for everyone, so it gives nothing away. The check mark says "has voted". */
@Composable
fun CardBack(modifier: Modifier = Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.small, color = TableColors.accent) {
        Box(
            Modifier.fillMaxSize().padding(4.dp)
                .border(1.5.dp, TableColors.onAccent.copy(alpha = 0.55f), RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(R.drawable.ic_check),
                contentDescription = null,
                Modifier.size(26.dp),
                tint = TableColors.onAccent
            )
        }
    }
}

@get:DrawableRes
private val EstimateCard.icon: Int?
    get() = when (this) {
        EstimateCard.Question -> R.drawable.ic_help
        EstimateCard.Infinity -> R.drawable.ic_all_inclusive
        EstimateCard.Coffee -> R.drawable.ic_local_cafe
        else -> null
    }

/** What a screen reader says for the card. */
@Composable
fun EstimateCard.description(): String = when (this) {
    EstimateCard.Question -> stringResource(R.string.card_question)
    EstimateCard.Infinity -> stringResource(R.string.card_infinity)
    EstimateCard.Coffee -> stringResource(R.string.card_coffee)
    else -> pluralStringResource(R.plurals.points, points ?: 0, points ?: 0)
}

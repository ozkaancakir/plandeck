package com.ozkancakir.plandeck.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.ui.theme.SizeRamp
import com.ozkancakir.plandeck.ui.theme.TableColors
import kotlin.math.abs

/** Someone at the table, seen from above. Positions are in units of a 360 x 210 drawing. */
private class Person(
    val position: Offset,
    /** Direction of the shoulders in degrees: 0 for people above and below the table, 90 for those at its ends. */
    val angle: Float,
    val clothes: Color,
    val hair: Color,
    val card: Offset,
    val vote: EstimateCard
)

private val team = listOf(
    Person(Offset(124f, 27f), 0f, Color(0xFF62C382), Color(0xFF3B2A22), Offset(124f, 74f), EstimateCard.Five),
    Person(Offset(236f, 27f), 0f, Color(0xFFFF8A65), Color(0xFFE2B878), Offset(236f, 74f), EstimateCard.Five),
    Person(Offset(330f, 105f), 90f, Color(0xFFE8EAFB), Color(0xFF7A4A2B), Offset(276f, 105f), EstimateCard.Eight),
    Person(Offset(236f, 183f), 0f, Color(0xFF4FA3E0), Color(0xFF241C1C), Offset(236f, 136f), EstimateCard.Five),
    Person(Offset(124f, 183f), 0f, Color(0xFFD5DF5C), Color(0xFF8C5A3C), Offset(124f, 136f), EstimateCard.Three),
    Person(Offset(30f, 105f), 90f, Color(0xFF2FB09B), Color(0xFF54342A), Offset(84f, 105f), EstimateCard.Five)
)

private val agreed = EstimateCard.Five

/**
 * What the app does, in one picture: a team at a table turns its cards over at the same time and agrees on a number.
 * The cards turn once when the start screen opens for the first time. Decorative, so hidden from screen readers.
 */
@Composable
internal fun TeamIllustration(modifier: Modifier = Modifier) {
    var hasPlayed by rememberSaveable { mutableStateOf(false) }
    val time = remember { Animatable(if (hasPlayed) 1f else 0f) }
    LaunchedEffect(Unit) {
        time.animateTo(1f, tween(durationMillis = 1_900, delayMillis = 350, easing = LinearEasing))
        hasPlayed = true
    }
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.displaySmall
    Canvas(modifier.aspectRatio(360f / 210f).clearAndSetSemantics {}) {
        scale(size.width / 360f, pivot = Offset.Zero) {
            drawTable()
            team.forEach { drawPerson(it) }
            team.forEachIndexed { index, person ->
                val turn = progress(time.value, start = index * 0.07f, duration = 0.28f)
                drawTurningCard(person, turn, measurer, style)
            }
            val result = progress(time.value, start = 0.72f, duration = 0.28f)
            if (result > 0f) {
                scale(0.6f + 0.4f * result, pivot = Offset(180f, 105f)) {
                    drawFace(agreed, Offset(180f, 105f), Size(50f, 68f), alpha = result, measurer, style)
                }
            }
        }
    }
}

private fun progress(time: Float, start: Float, duration: Float): Float =
    FastOutSlowInEasing.transform(((time - start) / duration).coerceIn(0f, 1f))

private fun DrawScope.drawTable() {
    val topLeft = Offset(56f, 46f)
    val area = Size(248f, 118f)
    drawRoundRect(Color.Black.copy(alpha = 0.22f), topLeft + Offset(0f, 6f), area, CornerRadius(56f))
    drawRoundRect(TableColors.top, topLeft, area, CornerRadius(56f))
    drawRoundRect(TableColors.rim, topLeft, area, CornerRadius(56f), Stroke(width = 3f))
}

private fun DrawScope.drawPerson(person: Person) = rotate(person.angle, person.position) {
    val shoulders = Size(56f, 25f)
    drawRoundRect(
        person.clothes,
        person.position - Offset(shoulders.width / 2, shoulders.height / 2),
        shoulders,
        CornerRadius(12.5f)
    )
    drawCircle(person.hair, radius = 12f, center = person.position)
}

/** Narrows to an edge and widens again, which reads as a turn around the vertical axis. */
private fun DrawScope.drawTurningCard(person: Person, turn: Float, measurer: TextMeasurer, style: TextStyle) {
    val width = abs(1f - 2f * turn).coerceAtLeast(0.04f)
    val area = Size(25f, 34f)
    scale(width, 1f, pivot = person.card) {
        if (turn < 0.5f) {
            drawRoundRect(
                TableColors.accent,
                person.card - Offset(area.width / 2, area.height / 2),
                area,
                CornerRadius(5f)
            )
            drawRoundRect(
                TableColors.onAccent.copy(alpha = 0.45f),
                person.card - Offset(area.width / 2 - 3.5f, area.height / 2 - 3.5f),
                Size(area.width - 7f, area.height - 7f),
                CornerRadius(2.5f),
                Stroke(width = 1.4f)
            )
        } else {
            drawFace(person.vote, person.card, area, alpha = 1f, measurer, style)
        }
    }
}

private fun DrawScope.drawFace(
    card: EstimateCard,
    center: Offset,
    area: Size,
    alpha: Float,
    measurer: TextMeasurer,
    style: TextStyle
) {
    val colors = SizeRamp.getValue(card)
    drawRoundRect(
        colors.container,
        center - Offset(area.width / 2, area.height / 2),
        area,
        CornerRadius(area.width / 5),
        alpha = alpha
    )
    val fontSize = (area.width * 0.66f).toSp()
    val text = measurer.measure(card.points.toString(), style.copy(fontSize = fontSize, lineHeight = fontSize))
    drawText(text, colors.content, center - Offset(text.size.width / 2f, text.size.height / 2f), alpha)
}

package com.ozkancakir.plandeck.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.ozkancakir.plandeck.domain.EstimateCard

@Immutable
data class CardColors(val container: Color, val content: Color)

private val Ink = Color(0xFF14172B)

/**
 * The size ramp: small estimates are light and yellow, large ones dark and blue. It is the same in both themes, so "8"
 * is recognisable everywhere. Lightness falls with every step, which keeps the order visible without colour vision.
 */
internal val SizeRamp: Map<EstimateCard, CardColors> = mapOf(
    EstimateCard.Zero to CardColors(Color(0xFFFFF3B0), Ink),
    EstimateCard.One to CardColors(Color(0xFFFBE36A), Ink),
    EstimateCard.Two to CardColors(Color(0xFFD5DF5C), Ink),
    EstimateCard.Three to CardColors(Color(0xFFA2D568), Ink),
    EstimateCard.Five to CardColors(Color(0xFF62C382), Ink),
    EstimateCard.Eight to CardColors(Color(0xFF2FB09B), Ink),
    EstimateCard.Thirteen to CardColors(Color(0xFF2499B4), Ink),
    EstimateCard.TwentyOne to CardColors(Color(0xFF2476B2), Color.White),
    EstimateCard.ThirtyFour to CardColors(Color(0xFF305DB6), Color.White),
    EstimateCard.FiftyFive to CardColors(Color(0xFF3B48AC), Color.White),
    EstimateCard.EightyNine to CardColors(Color(0xFF3A3493), Color.White),
    EstimateCard.OneHundredFortyFour to CardColors(Color(0xFF2E2270), Color.White)
)

/** Cards without a number use the attention colour, because they ask for a conversation. */
val EstimateCard.colors: CardColors
    @Composable
    @ReadOnlyComposable
    get() = SizeRamp[this]
        ?: CardColors(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)

package com.ozkancakir.plandeck.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozkancakir.plandeck.R
import com.ozkancakir.plandeck.domain.ThemeMode

/** Used for numbers, headings and buttons. Longer text uses the system font. */
private val Archivo = FontFamily(
    Font(R.font.archivo_semibold, FontWeight.SemiBold),
    Font(R.font.archivo_bold, FontWeight.Bold)
)

private const val TABULAR_FIGURES = "tnum"

/** The Material default tracks body text widely, which looks loose next to Archivo. */
private fun TextStyle.untracked() = copy(letterSpacing = 0.sp)

private fun TextStyle.heading() = copy(fontFamily = Archivo, fontWeight = FontWeight.SemiBold)

private val AppTypography = Typography().run {
    copy(
        displayMedium = displayMedium.copy(
            fontFamily = Archivo,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = TABULAR_FIGURES
        ),
        displaySmall = displaySmall.copy(
            fontFamily = Archivo,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = TABULAR_FIGURES
        ),
        headlineMedium = headlineMedium.heading(),
        headlineSmall = headlineSmall.heading(),
        titleLarge = titleLarge.heading(),
        titleMedium = titleMedium.copy(
            fontFamily = Archivo,
            fontWeight = FontWeight.SemiBold,
            fontFeatureSettings = TABULAR_FIGURES
        ),
        bodyLarge = bodyLarge.untracked(),
        bodyMedium = bodyMedium.untracked(),
        bodySmall = bodySmall.untracked(),
        labelLarge = labelLarge.heading().copy(fontSize = 15.sp).untracked()
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object Spacing {
    val xs = 4.dp
    val s = 8.dp
    val m = 16.dp
    val l = 24.dp
    val xl = 32.dp

    /** Height of the buttons that move a session forward. */
    val actionHeight = 52.dp

    /** Forms and lists stay readable on tablets. */
    val maxContentWidth = 600.dp

    /** From this width on, two columns are shown next to each other. This includes phones in landscape. */
    val twoPaneWidth = 600.dp
    val maxTwoPaneWidth = 1100.dp
}

@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.System -> isSystemInDarkTheme()
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
}

@Composable
fun PlanDeckTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}

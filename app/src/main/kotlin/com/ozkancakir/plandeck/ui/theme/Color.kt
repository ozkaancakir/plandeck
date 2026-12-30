package com.ozkancakir.plandeck.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

internal val LightColors = lightColorScheme(
    primary = Color(0xFF2F3FB0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDFE3FF),
    onPrimaryContainer = Color(0xFF101A5C),
    secondary = Color(0xFF4C5378),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDDE1F6),
    onSecondaryContainer = Color(0xFF161B3D),
    tertiary = Color(0xFF795300),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE5A3),
    onTertiaryContainer = Color(0xFF2B1D00),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFBDDD9),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFF7F8FD),
    onBackground = Color(0xFF14172B),
    surface = Color(0xFFF7F8FD),
    onSurface = Color(0xFF14172B),
    surfaceVariant = Color(0xFFDFE2F0),
    onSurfaceVariant = Color(0xFF4A4F6B),
    surfaceDim = Color(0xFFD6D9E8),
    surfaceBright = Color(0xFFF7F8FD),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F2FA),
    surfaceContainer = Color(0xFFEAEDF7),
    surfaceContainerHigh = Color(0xFFE4E7F3),
    surfaceContainerHighest = Color(0xFFDDE1EF),
    outline = Color(0xFF747A98),
    outlineVariant = Color(0xFFC9CDE0),
    inverseSurface = Color(0xFF282C45),
    inverseOnSurface = Color(0xFFEFF0FA),
    inversePrimary = Color(0xFFB8C1FF),
    surfaceTint = Color(0xFF2F3FB0)
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFB8C1FF),
    onPrimary = Color(0xFF17206B),
    primaryContainer = Color(0xFF323D9A),
    onPrimaryContainer = Color(0xFFDFE3FF),
    secondary = Color(0xFFC0C6E6),
    onSecondary = Color(0xFF292F50),
    secondaryContainer = Color(0xFF353C66),
    onSecondaryContainer = Color(0xFFDDE1F6),
    tertiary = Color(0xFFFFC83D),
    onTertiary = Color(0xFF3F2C00),
    tertiaryContainer = Color(0xFF523B00),
    onTertiaryContainer = Color(0xFFFFE5A3),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF7A211C),
    onErrorContainer = Color(0xFFFBDDD9),
    background = Color(0xFF0F1122),
    onBackground = Color(0xFFE4E6F4),
    surface = Color(0xFF0F1122),
    onSurface = Color(0xFFE4E6F4),
    surfaceVariant = Color(0xFF3C415C),
    onSurfaceVariant = Color(0xFFB9BDD5),
    surfaceDim = Color(0xFF0F1122),
    surfaceBright = Color(0xFF363A53),
    surfaceContainerLowest = Color(0xFF0A0C1A),
    surfaceContainerLow = Color(0xFF15182C),
    surfaceContainer = Color(0xFF1A1D34),
    surfaceContainerHigh = Color(0xFF23273F),
    surfaceContainerHighest = Color(0xFF2E324B),
    outline = Color(0xFF8A8FAC),
    outlineVariant = Color(0xFF3C415C),
    inverseSurface = Color(0xFFE4E6F4),
    inverseOnSurface = Color(0xFF282C45),
    inversePrimary = Color(0xFF2F3FB0),
    surfaceTint = Color(0xFFB8C1FF)
)

/** The table is where the team meets. It looks the same in both themes, like the cards that lie on it. */
object TableColors {
    val felt = Color(0xFF1D2257)
    val top = Color(0xFF2B3279)
    val rim = Color(0xFF454DA0)
    val content = Color(0xFFFFFFFF)
    val muted = Color(0xFFC6CBEE)

    /** The colour of the card backs, and of the one thing to do next on the table. */
    val accent = Color(0xFFFFC83D)
    val onAccent = Color(0xFF2B1D00)
}

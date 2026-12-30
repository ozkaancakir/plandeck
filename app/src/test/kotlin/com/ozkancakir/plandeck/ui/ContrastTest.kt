package com.ozkancakir.plandeck.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.ui.theme.DarkColors
import com.ozkancakir.plandeck.ui.theme.LightColors
import com.ozkancakir.plandeck.ui.theme.SizeRamp
import com.ozkancakir.plandeck.ui.theme.TableColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG 2.2 AA: 4.5:1 for text, 3:1 for the outline of controls. */
class ContrastTest {
    private fun contrast(a: Color, b: Color): Float {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05f) / (dark + 0.05f)
    }

    private fun assertContrast(name: String, a: Color, b: Color, minimum: Float = 4.5f) {
        val value = contrast(a, b)
        assertTrue("$name has a contrast of $value", value >= minimum)
    }

    private fun check(name: String, scheme: ColorScheme) = with(scheme) {
        for (background in listOf(surface, surfaceContainerLow, surfaceContainer)) {
            assertContrast("$name onSurface", onSurface, background)
            assertContrast("$name onSurfaceVariant", onSurfaceVariant, background)
            assertContrast("$name primary text", primary, background)
            assertContrast("$name error text", error, background)
            assertContrast("$name outline", outline, background, minimum = 3f)
        }
        assertContrast("$name onPrimary", onPrimary, primary)
        assertContrast("$name onSecondaryContainer", onSecondaryContainer, secondaryContainer)
        assertContrast("$name onTertiaryContainer", onTertiaryContainer, tertiaryContainer)
        assertContrast("$name onErrorContainer", onErrorContainer, errorContainer)
    }

    @Test
    fun `light theme is readable`() = check("light", LightColors)

    @Test
    fun `dark theme is readable`() = check("dark", DarkColors)

    @Test
    fun `the table is readable`() = with(TableColors) {
        for (background in listOf(felt, top)) {
            assertContrast("content", content, background)
            assertContrast("muted", muted, background)
            assertContrast("accent text", accent, background)
        }
        assertContrast("onAccent", onAccent, accent)
    }

    @Test
    fun `every card is readable and larger cards are darker`() {
        assertEquals(EstimateCard.numeric, SizeRamp.keys.toList())
        SizeRamp.forEach { (card, colors) -> assertContrast(card.name, colors.content, colors.container) }
        val luminance = SizeRamp.values.map { it.container.luminance() }
        assertEquals(luminance.sortedDescending(), luminance)
    }
}

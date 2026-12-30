package com.ozkancakir.plandeck.ui.components

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class InitialsTest {
    @Test
    fun `first and last word count`() {
        assertEquals("A", initials("ada", Locale.ENGLISH))
        assertEquals("AL", initials(" Ada King  Lovelace ", Locale.ENGLISH))
    }

    @Test
    fun `turkish letters and emoji stay intact`() {
        assertEquals("İÇ", initials("ilker çelik", Locale.forLanguageTag("tr")))
        assertEquals("🦊", initials("🦊", Locale.ENGLISH))
    }
}

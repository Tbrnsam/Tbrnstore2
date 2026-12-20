package com.example

import com.example.data.model.ColorMode
import com.example.data.model.LightingStyle
import com.example.data.model.resolveLightingStyle
import com.example.service.NotificationDeduplicator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeConfigUnitTest {

    @Test
    fun `all 20 lighting styles exist with unique names and descriptions`() {
        val styles = LightingStyle.entries
        assertEquals(20, styles.size)
        assertEquals(20, styles.map { it.displayName }.toSet().size)
        assertTrue(styles.all { it.description.isNotBlank() })
    }

    @Test
    fun `legacy v1 style names migrate cleanly to v2 styles`() {
        assertEquals(LightingStyle.SAMSUNG_BASIC, resolveLightingStyle("GLOW"))
        assertEquals(LightingStyle.DUAL_COLOR_WAVE, resolveLightingStyle("WAVE"))
        assertEquals(LightingStyle.LIQUID_FLOW, resolveLightingStyle("BUBBLE"))
        assertEquals(LightingStyle.COMET_TRAIL, resolveLightingStyle("MULTICOLOR"))
        assertEquals(LightingStyle.GALAXY, resolveLightingStyle("ECLIPSE"))
        assertEquals(LightingStyle.NEON_PULSE, resolveLightingStyle("PULSE"))
        assertEquals(LightingStyle.AURORA, resolveLightingStyle("SPOTLIGHT"))
        assertEquals(LightingStyle.SPARKLE, resolveLightingStyle("GLITTER"))
        assertEquals(LightingStyle.BREATHING_LIGHT, resolveLightingStyle("HEART"))
        assertEquals(LightingStyle.ROTATING_GRADIENT, resolveLightingStyle("RIBBON"))
        assertEquals(LightingStyle.SAMSUNG_BASIC, resolveLightingStyle("UNKNOWN_STYLE"))
    }

    @Test
    fun `notification deduplicator suppresses duplicates within window and expires old entries`() {
        val dedup = NotificationDeduplicator(windowMs = 2_000L, maxEntries = 4)

        assertTrue(dedup.shouldProcess("k1", "com.chat", "Alice", "Hello", nowMs = 1_000L))
        assertFalse(dedup.shouldProcess("k1", "com.chat", "Alice", "Hello", nowMs = 1_500L))
        assertTrue(dedup.shouldProcess("k1", "com.chat", "Alice", "Second message", nowMs = 1_600L))
        assertTrue(dedup.shouldProcess("k1", "com.chat", "Alice", "Hello", nowMs = 3_500L))
    }

    @Test
    fun `notification deduplicator bounds memory size`() {
        val dedup = NotificationDeduplicator(windowMs = 10_000L, maxEntries = 3)
        repeat(10) { idx ->
            assertTrue(dedup.shouldProcess("key_$idx", "com.pkg", "T", "M$idx", nowMs = 1_000L + idx))
        }
        assertEquals(3, dedup.size())
    }

    @Test
    fun `color mode enum contains solid gradient and rainbow`() {
        assertEquals(
            listOf(ColorMode.SOLID, ColorMode.GRADIENT, ColorMode.RAINBOW),
            ColorMode.entries.toList(),
        )
    }
}

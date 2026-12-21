package com.osudroid

import org.junit.Assert.assertEquals
import org.junit.Test

class FrameLimiterModeTest {
    @Test
    fun `Stored values stay stable`() {
        assertEquals(-10, FrameLimiterMode.MatchRefreshRate.value)
        assertEquals(60, FrameLimiterMode.Fps60.value)
        assertEquals(90, FrameLimiterMode.Fps90.value)
        assertEquals(120, FrameLimiterMode.Fps120.value)
        assertEquals(144, FrameLimiterMode.Fps144.value)
        assertEquals(185, FrameLimiterMode.Fps185.value)
        assertEquals(240, FrameLimiterMode.Fps240.value)
        assertEquals(360, FrameLimiterMode.Fps360.value)
        assertEquals(500, FrameLimiterMode.Fps500.value)
        assertEquals(1000, FrameLimiterMode.Fps1000.value)
    }

    @Test
    fun `Every mode parses back from its stored value`() {
        FrameLimiterMode.entries.forEach {
            assertEquals(it, FrameLimiterMode.parse(it.value.toString()))
        }
    }

    @Test
    fun `Unknown values fall back to match refresh rate`() {
        listOf(null, "", "abc", "-2", "999").forEach {
            assertEquals(FrameLimiterMode.MatchRefreshRate, FrameLimiterMode.parse(it))
        }
    }

    @Test
    fun `Legacy values map conservatively`() {
        // Old VSync and refresh-multiple modes.
        listOf("1", "-1", "2", "4", "8").forEach {
            assertEquals(FrameLimiterMode.MatchRefreshRate, FrameLimiterMode.parse(it))
        }

        // Old "basically unlimited" mode.
        assertEquals(FrameLimiterMode.Fps1000, FrameLimiterMode.parse("0"))
    }

    @Test
    fun `Target fps matches stored value`() {
        assertEquals(0, FrameLimiterMode.MatchRefreshRate.targetFps)
        FrameLimiterMode.entries.filter { it != FrameLimiterMode.MatchRefreshRate }.forEach {
            assertEquals(it.value, it.targetFps)
        }
    }
}

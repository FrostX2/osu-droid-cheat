package com.osudroid.cheats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArcCheatsTest {

    @Test
    fun `Aim assist modes are disabled or get progressively stronger`() {
        assertEquals(0f, ArcCheats.aimAssistStrength("off"), 0f)
        assertEquals(0f, ArcCheats.aimAssistStrength(null), 0f)

        val v1 = ArcCheats.aimAssistStrength("v1")
        val v2 = ArcCheats.aimAssistStrength("v2")
        val v3 = ArcCheats.aimAssistStrength("v3")

        assertTrue(v1 > 0f)
        assertTrue(v2 > v1)
        assertTrue(v3 > v2)
        assertTrue(v3 < 1f)
    }
}

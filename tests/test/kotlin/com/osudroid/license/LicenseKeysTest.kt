package com.osudroid.license

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LicenseKeysTest {

    @Test
    fun `generated device id and key use the requested formats`() {
        val device = LicenseKeys.generateDeviceCode()
        val key = LicenseKeys.generateKey()

        assertTrue(Regex("^ARC-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$").matches(device))
        assertTrue(
            Regex("^ARC-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$")
                .matches(key)
        )
        assertTrue(LicenseKeys.isValidKeyFormat(key))
        assertTrue(LicenseKeys.isValidKeyFormat(key.lowercase()))
    }

    @Test
    fun `device id normalizes and legacy device IDs migrate deterministically`() {
        assertEquals("ARC-ABCD-EFGH-2345-6789", LicenseKeys.formatDeviceCode("abcdefgh23456789"))
        assertEquals("ABCDEFGH23456789", LicenseKeys.normalizeDeviceCode("arc-abcd-efgh-2345-6789"))
        assertEquals("ABCDEFGH23456789", LicenseKeys.normalizeDeviceCode("ABCDEFGH23456789"))

        val migratedFirst = LicenseKeys.formatDeviceCode("ARC-0011-2233-4455")
        val migratedSecond = LicenseKeys.formatDeviceCode("001122334455")
        assertEquals(migratedFirst, migratedSecond)
        assertTrue(Regex("^ARC-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$").matches(migratedFirst))
        assertEquals(null, LicenseKeys.normalizeDeviceCode("ARC-1234-5678-9012-345"))
    }

    @Test
    fun `key remains valid for 30 days and expires afterwards`() {
        val now = 1_800_000_000_000L
        val expiresAt = now + LicenseKeys.LICENSE_DURATION_MILLIS
        val key = LicenseKeys.generateKey()

        assertTrue(LicenseKeys.verify(key, expiresAt, now).valid)
        assertFalse(LicenseKeys.verify(key, expiresAt, expiresAt).valid)
        assertEquals("This license key has expired.", LicenseKeys.verify(key, expiresAt, expiresAt).reason)
    }

    @Test
    fun `malformed and legacy HMAC keys are rejected`() {
        assertFalse(LicenseKeys.isValidKeyFormat(""))
        assertFalse(LicenseKeys.isValidKeyFormat("ARCD2-ABCDEFGH23456789-00000000-00112233-6BFCB46EA1848B6BF0C5"))
        assertFalse(LicenseKeys.verify("not-a-key", System.currentTimeMillis() + 1000).valid)
    }
}

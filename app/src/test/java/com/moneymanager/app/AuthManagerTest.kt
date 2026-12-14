package com.moneymanager.app

import com.moneymanager.app.core.security.AuthManager
import com.moneymanager.app.core.security.PinVerifyResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthManagerTest {

    private val auth = AuthManager()

    @Test
    fun `PIN verifier never stores plaintext and validates accurately`() {
        val config = auth.createPinConfig("4829".toCharArray(), iterations = 10_000)
        assertTrue(config.isPinEnabled)
        assertNotEquals("4829", config.verifierBase64)
        assertFalse(config.verifierBase64!!.contains("4829"))

        val (ok, _) = auth.verifyPin("4829".toCharArray(), config, nowEpochMs = 1_000L)
        assertTrue(ok is PinVerifyResult.Success)

        val (bad, updated) = auth.verifyPin("1111".toCharArray(), config, nowEpochMs = 1_000L)
        assertTrue(bad is PinVerifyResult.InvalidPin)
        assertEquals(1, updated.failedAttempts)
    }

    @Test
    fun `repeated wrong attempts trigger persistent escalating lockout`() {
        var config = auth.createPinConfig("1234".toCharArray(), iterations = 10_000)
        val t0 = 1_000_000L

        repeat(4) {
            val (res, upd) = auth.verifyPin("0000".toCharArray(), config, nowEpochMs = t0)
            assertTrue(res is PinVerifyResult.InvalidPin)
            assertEquals(0L, (res as PinVerifyResult.InvalidPin).lockoutSeconds)
            config = upd
        }

        // 5th failure triggers 30s lockout
        val (res5, upd5) = auth.verifyPin("0000".toCharArray(), config, nowEpochMs = t0)
        assertTrue(res5 is PinVerifyResult.InvalidPin)
        assertEquals(30L, (res5 as PinVerifyResult.InvalidPin).lockoutSeconds)
        config = upd5

        // Even the correct PIN is blocked during cooldown
        val (blocked, _) = auth.verifyPin("1234".toCharArray(), config, nowEpochMs = t0 + 10_000L)
        assertTrue(blocked is PinVerifyResult.LockedOut)

        // After cooldown passes, correct PIN unlocks and resets failure count
        val (unlocked, reset) = auth.verifyPin("1234".toCharArray(), config, nowEpochMs = t0 + 31_000L)
        assertTrue(unlocked is PinVerifyResult.Success)
        assertEquals(0, reset.failedAttempts)
        assertEquals(0L, reset.lockoutUntilEpochMs)
    }
}

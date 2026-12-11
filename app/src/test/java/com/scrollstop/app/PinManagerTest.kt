package com.scrollstop.app

import com.scrollstop.app.security.PinHasher
import com.scrollstop.app.security.PinLockout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinManagerTest {

    @Test
    fun hash_isDeterministicForSameSalt() {
        val salt = PinHasher.newSalt()
        assertEquals(PinHasher.hash("1234", salt), PinHasher.hash("1234", salt))
    }

    @Test
    fun hash_differsWithSalt() {
        assertNotEquals(PinHasher.hash("1234", PinHasher.newSalt()), PinHasher.hash("1234", PinHasher.newSalt()))
    }

    @Test
    fun hash_isSha256Hex() {
        val h = PinHasher.hash("1234", "salt")
        assertEquals(64, h.length)
        assertTrue(h.all { it in '0'..'9' || it in 'a'..'f' })
        assertFalse(h.contains("1234"))
    }

    @Test
    fun verify_acceptsRightPin_rejectsWrong() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("4821", salt)
        assertTrue(PinHasher.verify("4821", salt, hash))
        assertFalse(PinHasher.verify("4822", salt, hash))
        assertFalse(PinHasher.verify("", salt, hash))
    }

    @Test
    fun pinValidation() {
        assertTrue(PinHasher.isValidPin("000000"))
        assertTrue(PinHasher.isValidPin("987654"))
        assertFalse(PinHasher.isValidPin("1234"))   // old 4-digit length is no longer accepted for new PINs
        assertFalse(PinHasher.isValidPin("12345"))
        assertFalse(PinHasher.isValidPin("1234567"))
        assertFalse(PinHasher.isValidPin("12a456"))
        assertFalse(PinHasher.isValidPin("١٢٣٤٥٦")) // Arabic-Indic digits are not accepted
    }

    @Test
    fun answers_areNormalized() {
        assertEquals("lahore", PinHasher.normalizeAnswer("  Lahore "))
        assertEquals("new york", PinHasher.normalizeAnswer("New   York"))
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash(PinHasher.normalizeAnswer("Biryani"), salt)
        assertTrue(PinHasher.verify(PinHasher.normalizeAnswer(" biryani  "), salt, hash))
    }

    @Test
    fun lockout_everyFifthFailure() {
        val now = 1_000_000L
        assertEquals(0L, PinLockout.lockedUntilAfterFailure(1, now))
        assertEquals(0L, PinLockout.lockedUntilAfterFailure(4, now))
        assertEquals(now + PinLockout.LOCK_MS, PinLockout.lockedUntilAfterFailure(5, now))
        assertEquals(0L, PinLockout.lockedUntilAfterFailure(6, now))
        assertEquals(now + PinLockout.LOCK_MS, PinLockout.lockedUntilAfterFailure(10, now))
    }
}

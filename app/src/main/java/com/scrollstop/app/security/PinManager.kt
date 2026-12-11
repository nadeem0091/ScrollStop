package com.scrollstop.app.security

import com.scrollstop.app.data.Prefs
import com.scrollstop.app.data.PrefsRepository
import java.security.MessageDigest
import java.security.SecureRandom

/** Pure hashing helpers (unit-tested). The PIN itself is never stored. */
object PinHasher {
    private val random = SecureRandom()

    fun newSalt(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return bytes.toHex()
    }

    /** SHA-256(salt + ":" + secret), hex encoded. */
    fun hash(secret: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest("$salt:$secret".toByteArray(Charsets.UTF_8)).toHex()
    }

    /** Constant-time comparison. */
    fun verify(secret: String, salt: String, expectedHash: String): Boolean =
        MessageDigest.isEqual(hash(secret, salt).toByteArray(), expectedHash.toByteArray())

    /** New PINs have 6 digits. PINs saved by older versions (4 digits) keep working. */
    const val PIN_LENGTH = 6
    const val LEGACY_PIN_LENGTH = 4

    fun isValidPin(pin: String): Boolean = pin.length == PIN_LENGTH && pin.all { it in '0'..'9' }

    /** Answers are compared without case or extra spaces ("  Lahore " == "lahore"). */
    fun normalizeAnswer(answer: String): String = answer.trim().lowercase().replace(Regex("\\s+"), " ")

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}

/** After every [FAILS_PER_LOCK] wrong PINs, wait [LOCK_MS] before trying again. */
object PinLockout {
    const val FAILS_PER_LOCK = 5
    const val LOCK_MS = 30_000L

    fun lockedUntilAfterFailure(newFailCount: Int, nowMs: Long): Long =
        if (newFailCount > 0 && newFailCount % FAILS_PER_LOCK == 0) nowMs + LOCK_MS else 0L
}

sealed interface PinResult {
    data object Ok : PinResult
    data object Wrong : PinResult
    data class LockedOut(val untilMs: Long) : PinResult
}

class PinManager(private val repo: PrefsRepository) {

    suspend fun setPin(pin: String, question: Int, answer: String) {
        require(PinHasher.isValidPin(pin)) { "PIN must be 6 digits" }
        val pinSalt = PinHasher.newSalt()
        val answerSalt = PinHasher.newSalt()
        repo.savePin(
            pinHash = PinHasher.hash(pin, pinSalt),
            pinSalt = pinSalt,
            question = question,
            answerHash = PinHasher.hash(PinHasher.normalizeAnswer(answer), answerSalt),
            answerSalt = answerSalt,
        )
    }

    suspend fun verifyPin(pin: String, nowMs: Long = System.currentTimeMillis()): PinResult {
        val p = repo.current()
        if (!p.hasPin) return PinResult.Ok
        if (p.pinLockedUntil > nowMs) return PinResult.LockedOut(p.pinLockedUntil)
        return if (PinHasher.verify(pin, p.pinSalt!!, p.pinHash!!)) {
            repo.setPinFailures(0, 0L)
            PinResult.Ok
        } else {
            val fails = p.pinFailCount + 1
            val until = PinLockout.lockedUntilAfterFailure(fails, nowMs)
            repo.setPinFailures(fails, until)
            if (until > 0) PinResult.LockedOut(until) else PinResult.Wrong
        }
    }

    suspend fun verifyAnswer(answer: String, nowMs: Long = System.currentTimeMillis()): PinResult {
        val p: Prefs = repo.current()
        val hash = p.answerHash ?: return PinResult.Wrong
        val salt = p.answerSalt ?: return PinResult.Wrong
        if (p.pinLockedUntil > nowMs) return PinResult.LockedOut(p.pinLockedUntil)
        return if (PinHasher.verify(PinHasher.normalizeAnswer(answer), salt, hash)) {
            repo.setPinFailures(0, 0L)
            PinResult.Ok
        } else {
            val fails = p.pinFailCount + 1
            val until = PinLockout.lockedUntilAfterFailure(fails, nowMs)
            repo.setPinFailures(fails, until)
            if (until > 0) PinResult.LockedOut(until) else PinResult.Wrong
        }
    }

    suspend fun clearPin() = repo.clearPin()
}

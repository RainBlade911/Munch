package com.example.munch.data.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Slow hash and random-salt correctness test (Section 6.1). */
class Pbkdf2PasswordHasherTest {
    private val hasher = Pbkdf2PasswordHasher()

    @Test fun `stored hash accepts right password and rejects wrong password`() {
        val digest = hasher.hash("correct-horse-battery")
        assertTrue(hasher.verify("correct-horse-battery", digest))
        assertFalse(hasher.verify("wrong-horse-battery", digest))
    }

    @Test fun `same password uses different salts`() {
        val one = hasher.hash("correct-horse-battery")
        val two = hasher.hash("correct-horse-battery")
        assertNotEquals(one.salt, two.salt)
        assertNotEquals(one.hash, two.hash)
    }
}

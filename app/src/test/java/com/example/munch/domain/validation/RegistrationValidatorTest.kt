package com.example.munch.domain.validation

import com.example.munch.domain.model.Goal
import com.example.munch.domain.model.RegistrationError
import com.example.munch.domain.model.RegistrationInput
import com.example.munch.domain.model.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** TDD Section 13: plain JVM domain tests (no emulator needed). */
class RegistrationValidatorTest {
    private val validator = RegistrationValidator()
    private val valid = RegistrationInput("alex_2026", "secure-password-123", 30, Sex.OTHER, 76.5, Goal.STAY_HEALTHY)

    @Test fun `accepts complete account inputs`() {
        assertTrue(validator.validate(valid).isEmpty())
    }

    @Test fun `rejects blank and invalid usernames`() {
        assertEquals(setOf(RegistrationError.USERNAME), validator.validate(valid.copy(username = "A!")))
    }

    @Test fun `rejects short passwords`() {
        assertEquals(setOf(RegistrationError.PASSWORD), validator.validate(valid.copy(password = "1234")))
    }

    @Test fun `accepts every password length from five through twenty`() {
        (5..20).forEach { length ->
            assertTrue(validator.validate(valid.copy(password = "a".repeat(length))).isEmpty())
        }
    }

    @Test fun `rejects passwords longer than twenty`() {
        assertEquals(setOf(RegistrationError.PASSWORD), validator.validate(valid.copy(password = "a".repeat(21))))
    }

    @Test fun `rejects missing sex and goal`() {
        assertEquals(
            setOf(RegistrationError.SEX, RegistrationError.GOAL),
            validator.validate(valid.copy(sex = null, goal = null))
        )
    }

    @Test fun `rejects implausible weight`() {
        assertEquals(setOf(RegistrationError.WEIGHT), validator.validate(valid.copy(weightKg = 501.0)))
    }

    @Test fun `allows minors to register but not generate plans in this milestone`() {
        assertTrue(validator.validate(valid.copy(age = 16)).isEmpty())
    }

    @Test fun `rejects non finite weight and age outside allowed range`() {
        assertEquals(
            setOf(RegistrationError.WEIGHT, RegistrationError.AGE),
            validator.validate(valid.copy(weightKg = Double.NaN, age = 130))
        )
    }
}

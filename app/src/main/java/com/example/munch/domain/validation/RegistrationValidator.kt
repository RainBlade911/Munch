package com.example.munch.domain.validation

import com.example.munch.domain.model.RegistrationError
import com.example.munch.domain.model.RegistrationInput

/** Pure domain validation; UI maps field keys to localized messages. */
class RegistrationValidator {
    fun validate(input: RegistrationInput): Set<RegistrationError> = buildSet {
        if (!USERNAME.matches(input.username.trim())) add(RegistrationError.USERNAME)
        // Enforce inclusive registration limits here so every caller receives the same policy.
        if (input.password.length !in 5..20) add(RegistrationError.PASSWORD)
        if (input.age == null || input.age !in 1..120) add(RegistrationError.AGE)
        if (input.sex == null) add(RegistrationError.SEX)
        if (input.weightKg == null || !input.weightKg.isFinite() || input.weightKg !in 20.0..500.0) {
            add(RegistrationError.WEIGHT)
        }
        if (input.heightCm != null && input.heightCm !in 100.0..250.0) {
            add(RegistrationError.HEIGHT)
        }
        if (input.goal == null) add(RegistrationError.GOAL)
    }

    companion object {
        private val USERNAME = Regex("^[A-Za-z0-9_]{3,24}$")
    }
}

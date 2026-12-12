package com.example.munch.domain.model

/** Password is short-lived input; never store it in a persisted model or log it. */
data class RegistrationInput(
    val username: String,
    val password: String,
    val age: Int?,
    val sex: Sex?,
    val weightKg: Double?,
    val goal: Goal?,
    val heightCm: Double? = null
)

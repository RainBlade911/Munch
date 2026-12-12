package com.example.munch.domain.model

/** Account and profile are intentionally separate to allow future profile fields. */
data class Account(
    val userId: Long,
    val username: String,
    val age: Int,
    val sex: Sex,
    val weightKg: Double,
    val goal: Goal,
    val heightCm: Double? = null,
    val activityLevel: ActivityLevel = ActivityLevel.LOW
)

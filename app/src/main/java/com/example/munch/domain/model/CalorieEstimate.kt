package com.example.munch.domain.model

import kotlin.math.roundToInt

enum class ActivityLevel(val multiplier: Double) {
    LOW(1.2), MODERATE(1.55), HIGH(1.725)
}

object CalorieEstimate {
    const val ASSUMED_HEIGHT_CM = 170.0

    fun forAccount(account: Account): Int? {
        if (account.age < 18) return null
        val height = account.heightCm ?: ASSUMED_HEIGHT_CM
        val sexAdjustment = when (account.sex) {
            Sex.MALE -> 5
            Sex.FEMALE -> -161
            Sex.OTHER, Sex.PREFER_NOT_TO_SAY -> -78
        }
        // Mifflin St Jeor estimates resting energy. Activity and goal adjust the daily estimate.
        val resting = 10 * account.weightKg + 6.25 * height - 5 * account.age + sexAdjustment
        val maintenance = (resting * account.activityLevel.multiplier).coerceAtLeast(1500.0)
        val adjusted = when (account.goal) {
            Goal.STAY_HEALTHY -> maintenance
            Goal.GAIN_MUSCLE -> maintenance + 200
            Goal.LOSE_WEIGHT -> (maintenance - 200).coerceAtLeast(1500.0)
        }
        return adjusted.roundToInt()
    }
}

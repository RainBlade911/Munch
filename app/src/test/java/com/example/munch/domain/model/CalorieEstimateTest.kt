package com.example.munch.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalorieEstimateTest {
    private val account = Account(
        userId = 1,
        username = "munch",
        age = 30,
        sex = Sex.MALE,
        weightKg = 75.0,
        goal = Goal.STAY_HEALTHY
    )

    @Test
    fun existingProfileUsesFallbackHeight() {
        assertEquals(2001, CalorieEstimate.forAccount(account))
    }

    @Test
    fun measuredHeightAndActivityChangeTheEstimate() {
        val updated = account.copy(heightCm = 180.0, activityLevel = ActivityLevel.MODERATE)
        assertEquals(2682, CalorieEstimate.forAccount(updated))
    }

    @Test
    fun goalChangesTheDailyEstimate() {
        val healthy = requireNotNull(CalorieEstimate.forAccount(account))
        val gain = requireNotNull(CalorieEstimate.forAccount(account.copy(goal = Goal.GAIN_MUSCLE)))
        val lose = requireNotNull(CalorieEstimate.forAccount(account.copy(goal = Goal.LOSE_WEIGHT)))
        assertTrue(gain > healthy && healthy > lose)
    }

    @Test
    fun minorsDoNotReceiveAnAdultCalorieEstimate() {
        assertNull(CalorieEstimate.forAccount(account.copy(age = 17)))
    }
}

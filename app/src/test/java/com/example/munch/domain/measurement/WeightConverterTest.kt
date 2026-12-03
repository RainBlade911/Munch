package com.example.munch.domain.measurement

import com.example.munch.domain.model.Goal
import com.example.munch.domain.model.RegistrationInput
import com.example.munch.domain.model.Sex
import com.example.munch.domain.model.RegistrationError
import com.example.munch.domain.validation.RegistrationValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeightConverterTest {
    @Test fun `converts pounds to metric storage without rounding`() {
        assertEquals(81.6466266, WeightConverter.poundsToKilograms(180.0), 0.0000001)
    }

    @Test fun `converts existing metric profiles to pounds`() {
        assertEquals(176.3698097, WeightConverter.kilogramsToPounds(80.0), 0.0000001)
    }

    @Test fun `round trip preserves entered pounds`() {
        assertEquals(180.5, WeightConverter.kilogramsToPounds(
            WeightConverter.poundsToKilograms(180.5)), 0.0000001)
    }

    @Test fun `validates pounds using existing metric safety bounds`() {
        val validator = RegistrationValidator()
        val input = RegistrationInput("alex", "12345", 30, Sex.OTHER,
            WeightConverter.poundsToKilograms(180.0), Goal.STAY_HEALTHY)
        assertTrue(validator.validate(input).isEmpty())
        listOf(0.0, -1.0, 44.0, 1103.0, Double.NaN, Double.POSITIVE_INFINITY).forEach {
            assertEquals(setOf(RegistrationError.WEIGHT),
                validator.validate(input.copy(weightKg = WeightConverter.poundsToKilograms(it))))
        }
    }
}

package com.example.munch.domain.measurement

/** Pure unit conversions shared by registration and profile presentation. */
object WeightConverter {
    // International avoirdupois pound: exactly 0.45359237 kilograms.
    private const val KILOGRAMS_PER_POUND = 0.45359237

    /** Preserve full precision when translating user-entered pounds for metric storage. */
    fun poundsToKilograms(pounds: Double): Double = pounds * KILOGRAMS_PER_POUND

    /** Convert existing metric profiles to pounds; rounding belongs only in display formatting. */
    fun kilogramsToPounds(kilograms: Double): Double = kilograms / KILOGRAMS_PER_POUND
}

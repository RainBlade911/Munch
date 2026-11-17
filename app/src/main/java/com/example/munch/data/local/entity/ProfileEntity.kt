package com.example.munch.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Future onboarding fields are nullable by design; no misleading calorie target yet.
 * All stored body measurements are metric.
 */
@Entity(
    tableName = "profiles",
    foreignKeys = [ForeignKey(
        entity = UserEntity::class,
        parentColumns = ["id"],
        childColumns = ["userId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("userId")]
)
data class ProfileEntity(
    @PrimaryKey val userId: Long,
    val age: Int,
    val sex: String,
    val weightKg: Double,
    val goal: String,
    val displayName: String? = null,
    val heightCm: Double? = null,
    val activityLevel: String? = null,
    val dailyKcalTarget: Int? = null
)

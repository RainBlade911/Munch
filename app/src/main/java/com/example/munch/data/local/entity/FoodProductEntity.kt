package com.example.munch.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Cached packaged or generic food. Nutrients are expressed per 100 grams when available. */
@Entity(
    tableName = "food_products",
    indices = [
        Index(value = ["barcode"], unique = true),
        Index(value = ["name"])
    ]
)
data class FoodProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val barcode: String? = null,
    val name: String,
    val brand: String? = null,
    val caloriesPer100g: Double? = null,
    val proteinPer100g: Double? = null,
    val carbohydratePer100g: Double? = null,
    val fatPer100g: Double? = null,
    val imageUrl: String? = null,
    val source: String? = null,
    val updatedAt: Long
)

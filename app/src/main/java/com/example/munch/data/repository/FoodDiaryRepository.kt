package com.example.munch.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.munch.data.local.MunchDatabase
import com.example.munch.data.local.entity.FoodLogEntity
import com.example.munch.data.local.entity.FoodProductEntity

data class Nutrients(
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double
) {
    operator fun times(factor: Double) =
        Nutrients(calories * factor, protein * factor, carbs * factor, fat * factor)
}

class FoodDiaryRepository(context: Context, private val database: MunchDatabase) {
    private val foodDao = database.foodDao()
    private val api = NutritionApi()
    private val goals = context.getSharedPreferences("nutrition_goals", Context.MODE_PRIVATE)

    suspend fun findBarcode(barcode: String) =
        foodDao.findProductByBarcode(barcode) ?: api.findBarcode(barcode)

    suspend fun search(query: String) = api.searchUsda(query)

    fun observeLogs(userId: Long, start: Long, end: Long) =
        foodDao.observeFoodLogsBetween(userId, start, end)

    suspend fun log(
        userId: Long,
        food: FoodProductEntity,
        grams: Double,
        per100g: Nutrients,
        meal: String
    ) = database.withTransaction {
        val eaten = per100g * (grams / 100)
        val productId = if (food.barcode != null && food.source == "Open Food Facts") {
            foodDao.upsertProduct(food)
        } else null
        foodDao.insertFoodLog(FoodLogEntity(
            userId = userId,
            productId = productId,
            foodName = food.name,
            quantityGrams = grams,
            calories = eaten.calories,
            proteinGrams = eaten.protein,
            carbohydrateGrams = eaten.carbs,
            fatGrams = eaten.fat,
            mealType = meal,
            loggedAt = System.currentTimeMillis()
        ))
    }

    suspend fun delete(userId: Long, entryId: Long) = foodDao.deleteFoodLog(entryId, userId)

    fun getGoals(userId: Long): Nutrients? {
        val values = goals.getString(userId.toString(), null)
            ?.split(',')?.mapNotNull(String::toDoubleOrNull) ?: return null
        if (values.size != 4) return null
        return Nutrients(values[0], values[1], values[2], values[3])
    }

    fun setGoals(userId: Long, targets: Nutrients) {
        val values = listOf(targets.calories, targets.protein, targets.carbs, targets.fat)
        goals.edit().putString(userId.toString(), values.joinToString(",")).apply()
    }
}

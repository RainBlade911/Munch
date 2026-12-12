package com.example.munch.data.repository

import android.net.Uri
import com.example.munch.data.local.entity.FoodProductEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection

class NutritionApi {
    suspend fun findBarcode(barcode: String): FoodProductEntity? = withContext(Dispatchers.IO) {
        val fields = "product_name,brands,nutriments"
        val response = request(
            "https://world.openfoodfacts.org/api/v2/product/$barcode?fields=$fields",
            missingIsNull = true
        )
        val food = response?.optJSONObject("product") ?: return@withContext null
        val name = food.optString("product_name").trim().ifEmpty { "Product $barcode" }
        val nutrients = food.optJSONObject("nutriments")
        FoodProductEntity(
            barcode = barcode,
            name = name,
            brand = food.optString("brands").takeIf { it.isNotBlank() },
            caloriesPer100g = nutrients?.number("energy-kcal_100g")
                ?: nutrients?.number("energy-kj_100g")?.div(4.184),
            proteinPer100g = nutrients?.number("proteins_100g"),
            carbohydratePer100g = nutrients?.number("carbohydrates_100g"),
            fatPer100g = nutrients?.number("fat_100g"),
            source = "Open Food Facts",
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun searchUsda(query: String): List<FoodProductEntity> = withContext(Dispatchers.IO) {
        val response = request(
            "https://api.nal.usda.gov/fdc/v1/foods/search?api_key=DEMO_KEY" +
                "&query=${Uri.encode(query)}&dataType=Foundation,SR%20Legacy&pageSize=15"
        )
        val foods = response?.optJSONArray("foods") ?: return@withContext emptyList()
        buildList {
            for (index in 0 until foods.length()) {
                val food = foods.optJSONObject(index) ?: continue
                val name = food.optString("description").trim()
                if (name.isEmpty()) continue
                val nutrients = food.optJSONArray("foodNutrients") ?: continue
                val amounts = buildMap {
                    for (position in 0 until nutrients.length()) {
                        val nutrient = nutrients.optJSONObject(position) ?: continue
                        val amount = nutrient.number("value") ?: continue
                        put(nutrient.optInt("nutrientId"), amount)
                    }
                }
                add(FoodProductEntity(
                    name = name,
                    caloriesPer100g = amounts[1008] ?: amounts[2048] ?: amounts[2047],
                    proteinPer100g = amounts[1003],
                    carbohydratePer100g = amounts[1005],
                    fatPer100g = amounts[1004],
                    source = "USDA FoodData Central",
                    updatedAt = System.currentTimeMillis()
                ))
            }
        }
    }

    private fun request(url: String, missingIsNull: Boolean = false): JSONObject? {
        val connection = URL(url).openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty(
                "User-Agent", "Munch/0.1.0 (https://openfoodfacts.org)"
            )
            val status = connection.responseCode
            if (missingIsNull && status == 404) return null
            if (status == 429) throw NutritionRateLimitException()
            if (status != 200) throw IOException("Food database returned HTTP $status")
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use {
                JSONObject(it.readText())
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun JSONObject.number(key: String): Double? =
        optDouble(key).takeIf { it.isFinite() && it >= 0 }
}

class NutritionRateLimitException : IOException()

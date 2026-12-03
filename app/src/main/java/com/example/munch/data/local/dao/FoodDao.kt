package com.example.munch.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.munch.data.local.entity.FoodLogEntity
import com.example.munch.data.local.entity.FoodProductEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProduct(product: FoodProductEntity): Long

    @Update
    suspend fun updateProduct(product: FoodProductEntity)

    @Query("SELECT * FROM food_products WHERE barcode = :barcode LIMIT 1")
    suspend fun findProductByBarcode(barcode: String): FoodProductEntity?

    @Query("SELECT * FROM food_products WHERE id = :productId LIMIT 1")
    suspend fun findProductById(productId: Long): FoodProductEntity?

    /** Barcode is unique when present; generic foods can be stored with a null barcode. */
    @Transaction
    suspend fun upsertProduct(product: FoodProductEntity): Long {
        val existing = product.barcode?.let { findProductByBarcode(it) }
        if (existing == null) return insertProduct(product)
        val updated = product.copy(id = existing.id)
        updateProduct(updated)
        return existing.id
    }

    @Query(
        "SELECT * FROM food_products " +
            "WHERE name LIKE '%' || :query || '%' " +
            "OR barcode LIKE '%' || :query || '%' " +
            "ORDER BY name LIMIT 50"
    )
    fun searchProducts(query: String): Flow<List<FoodProductEntity>>

    @Insert
    suspend fun insertFoodLog(entry: FoodLogEntity): Long

    @Query(
        "SELECT * FROM food_logs " +
            "WHERE userId = :userId AND loggedAt >= :startInclusive AND loggedAt < :endExclusive " +
            "ORDER BY loggedAt DESC"
    )
    fun observeFoodLogsBetween(
        userId: Long,
        startInclusive: Long,
        endExclusive: Long
    ): Flow<List<FoodLogEntity>>

    @Query("DELETE FROM food_logs WHERE id = :entryId AND userId = :userId")
    suspend fun deleteFoodLog(entryId: Long, userId: Long)
}

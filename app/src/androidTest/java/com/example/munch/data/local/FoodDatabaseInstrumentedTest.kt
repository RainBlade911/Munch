package com.example.munch.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.munch.data.local.entity.BarcodeScanEntity
import com.example.munch.data.local.entity.FoodLogEntity
import com.example.munch.data.local.entity.FoodProductEntity
import com.example.munch.data.local.entity.UserEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Requires an Android emulator; verifies barcode, product, and food-log persistence. */
@RunWith(AndroidJUnit4::class)
class FoodDatabaseInstrumentedTest {
    private lateinit var db: MunchDatabase

    @Before
    fun createDatabase() {
        db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            MunchDatabase::class.java
        ).build()
    }

    @After
    fun closeDatabase() {
        db.close()
    }

    @Test
    fun savesScansProductsAndFoodLogEntries() = runBlocking {
        val userId = db.accountDao().insertUser(
            UserEntity(
                username = "food-test",
                passwordHash = "test-hash",
                salt = "test-salt",
                hashIterations = 600_000,
                createdAt = 0L
            )
        )
        val barcodeId = db.barcodeScanDao().insert(
            BarcodeScanEntity(
                userId = userId,
                barcode = "012345678905",
                format = "UPC-A",
                scannedAt = 100L
            )
        )
        val scans = db.barcodeScanDao().observeRecentScans(userId).first()
        assertEquals(1, scans.size)
        assertEquals(barcodeId, scans.first().id)
        assertEquals("012345678905", scans.first().barcode)

        val product = FoodProductEntity(
            barcode = "012345678905",
            name = "Sample Oat Bar",
            brand = "Munch Test",
            caloriesPer100g = 420.0,
            proteinPer100g = 12.0,
            carbohydratePer100g = 65.0,
            fatPer100g = 14.0,
            updatedAt = 100L
        )
        val productId = db.foodDao().upsertProduct(product)
        val storedProduct = db.foodDao().findProductByBarcode(requireNotNull(product.barcode))
        assertEquals(product.copy(id = productId), storedProduct)

        val entryId = db.foodDao().insertFoodLog(
            FoodLogEntity(
                userId = userId,
                productId = productId,
                foodName = product.name,
                quantityGrams = 40.0,
                calories = 168.0,
                proteinGrams = 4.8,
                carbohydrateGrams = 26.0,
                fatGrams = 5.6,
                mealType = "SNACK",
                loggedAt = 200L
            )
        )
        val logs = db.foodDao().observeFoodLogsBetween(userId, 0L, 1_000L).first()
        assertEquals(1, logs.size)
        assertEquals(entryId, logs.first().id)
        assertEquals("Sample Oat Bar", logs.first().foodName)
        assertNotNull(db.foodDao().findProductById(productId))

        // Generic foods can be cached without a retail barcode (for example, an apple).
        val genericFoodId = db.foodDao().upsertProduct(
            FoodProductEntity(name = "Apple", caloriesPer100g = 52.0, updatedAt = 300L)
        )
        assertEquals("Apple", db.foodDao().findProductById(genericFoodId)?.name)

        val otherUserId = db.accountDao().insertUser(
            UserEntity(
                username = "another-user",
                passwordHash = "test-hash",
                salt = "test-salt-2",
                hashIterations = 600_000,
                createdAt = 0L
            )
        )
        assertEquals(0, db.barcodeScanDao().observeRecentScans(otherUserId).first().size)
        assertEquals(0, db.foodDao().observeFoodLogsBetween(otherUserId, 0L, 1_000L).first().size)
    }
}

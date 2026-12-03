package com.example.munch.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.munch.data.local.dao.AccountDao
import com.example.munch.data.local.dao.BarcodeScanDao
import com.example.munch.data.local.dao.FoodDao
import com.example.munch.data.local.entity.BarcodeScanEntity
import com.example.munch.data.local.entity.FoodLogEntity
import com.example.munch.data.local.entity.FoodProductEntity
import com.example.munch.data.local.entity.ProfileEntity
import com.example.munch.data.local.entity.UserEntity

/** Local Munch database. Version 2 adds barcode history and food-tracking tables. */
@Database(
    entities = [
        UserEntity::class,
        ProfileEntity::class,
        BarcodeScanEntity::class,
        FoodProductEntity::class,
        FoodLogEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class MunchDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun barcodeScanDao(): BarcodeScanDao
    abstract fun foodDao(): FoodDao

    companion object {
        /** Preserve existing accounts and profiles while adding the food-tracking schema. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """CREATE TABLE IF NOT EXISTS `barcode_scans` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `userId` INTEGER NOT NULL,
                        `barcode` TEXT NOT NULL,
                        `format` TEXT NOT NULL,
                        `scannedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )""".trimIndent()
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_barcode_scans_userId` " +
                        "ON `barcode_scans` (`userId`)"
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_barcode_scans_scannedAt` " +
                        "ON `barcode_scans` (`scannedAt`)"
                )
                database.execSQL(
                    """CREATE TABLE IF NOT EXISTS `food_products` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `barcode` TEXT,
                        `name` TEXT NOT NULL,
                        `brand` TEXT,
                        `caloriesPer100g` REAL,
                        `proteinPer100g` REAL,
                        `carbohydratePer100g` REAL,
                        `fatPer100g` REAL,
                        `imageUrl` TEXT,
                        `source` TEXT,
                        `updatedAt` INTEGER NOT NULL
                    )""".trimIndent()
                )
                database.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_food_products_barcode` " +
                        "ON `food_products` (`barcode`)"
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_food_products_name` " +
                        "ON `food_products` (`name`)"
                )
                database.execSQL(
                    """CREATE TABLE IF NOT EXISTS `food_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `userId` INTEGER NOT NULL,
                        `productId` INTEGER,
                        `foodName` TEXT NOT NULL,
                        `quantityGrams` REAL NOT NULL,
                        `calories` REAL NOT NULL,
                        `proteinGrams` REAL NOT NULL,
                        `carbohydrateGrams` REAL NOT NULL,
                        `fatGrams` REAL NOT NULL,
                        `mealType` TEXT NOT NULL,
                        `loggedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`productId`) REFERENCES `food_products`(`id`)
                            ON UPDATE NO ACTION ON DELETE SET NULL
                    )""".trimIndent()
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_food_logs_userId` " +
                        "ON `food_logs` (`userId`)"
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_food_logs_productId` " +
                        "ON `food_logs` (`productId`)"
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_food_logs_loggedAt` " +
                        "ON `food_logs` (`loggedAt`)"
                )
            }
        }
    }
}

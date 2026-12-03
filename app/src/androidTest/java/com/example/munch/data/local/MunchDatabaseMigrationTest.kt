package com.example.munch.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Verifies that upgrading a v1 install keeps the existing local account and profile. */
@RunWith(AndroidJUnit4::class)
class MunchDatabaseMigrationTest {
    private val helper by lazy {
        MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            MunchDatabase::class.java
        )
    }

    @Test
    fun migrationFromVersion1PreservesAccountsAndCreatesFoodTables() {
        helper.createDatabase(TEST_DATABASE, 1).apply {
            execSQL(
                "INSERT INTO users (username, passwordHash, salt, hashIterations, createdAt) " +
                    "VALUES ('existing-user', 'hash', 'salt', 600000, 10)"
            )
            execSQL(
                "INSERT INTO profiles (userId, age, sex, weightKg, goal) " +
                    "VALUES (1, 30, 'MALE', 80.0, 'STAY_HEALTHY')"
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            TEST_DATABASE,
            2,
            true,
            MunchDatabase.MIGRATION_1_2
        )
        try {
            migrated.query("SELECT username FROM users WHERE id = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("existing-user", cursor.getString(0))
            }
            migrated.query("SELECT age FROM profiles WHERE userId = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(30, cursor.getInt(0))
            }
            migrated.query(
                "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' " +
                    "AND name IN ('barcode_scans', 'food_products', 'food_logs')"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(3, cursor.getInt(0))
            }
        } finally {
            migrated.close()
            InstrumentationRegistry.getInstrumentation().targetContext.deleteDatabase(TEST_DATABASE)
        }
    }

    private companion object {
        const val TEST_DATABASE = "munch-migration-test"
    }
}

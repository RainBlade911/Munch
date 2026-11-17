package com.example.munch.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.munch.data.local.entity.ProfileEntity
import com.example.munch.data.local.entity.UserEntity
import com.example.munch.domain.measurement.WeightConverter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlinx.coroutines.runBlocking

/** Requires an Android emulator: validates user/profile transactional storage. */
@RunWith(AndroidJUnit4::class)
class AccountDaoInstrumentedTest {
    private lateinit var db: MunchDatabase

    @Before fun createDatabase() {
        db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            MunchDatabase::class.java
        ).build()
    }

    @After fun closeDatabase() { db.close() }

    @Test fun createsAUserAndRelatedProfile() = runBlocking {
        val id = db.accountDao().createAccount(
            UserEntity(username = "alex", passwordHash = "test-hash", salt = "test-salt", hashIterations = 600000, createdAt = 0),
            ProfileEntity(userId = 0, age = 30, sex = "MALE", weightKg = WeightConverter.poundsToKilograms(180.0), goal = "STAY_HEALTHY")
        )
        // Exercise the same conversion as registration against real Room persistence.
        val storedWeight = requireNotNull(db.accountDao().findProfile(id)).weightKg
        assertEquals(81.6466266, storedWeight, 0.0000001)
        assertEquals(180.0, WeightConverter.kilogramsToPounds(storedWeight), 0.0000001)
        assertNotNull(db.accountDao().findUserById(id))
        assertEquals("STAY_HEALTHY", db.accountDao().findProfile(id)?.goal)
        assertNull(db.accountDao().findUserByUsername("nobody"))
    }
}

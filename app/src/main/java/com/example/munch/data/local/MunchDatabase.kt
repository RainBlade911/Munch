package com.example.munch.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.munch.data.local.dao.AccountDao
import com.example.munch.data.local.entity.ProfileEntity
import com.example.munch.data.local.entity.UserEntity

/** V1 schema: account and profile only; new entities require an explicit migration. */
@Database(
    entities = [UserEntity::class, ProfileEntity::class],
    version = 1,
    exportSchema = true
)
abstract class MunchDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
}

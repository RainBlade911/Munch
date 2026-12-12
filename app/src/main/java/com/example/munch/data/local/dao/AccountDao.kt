package com.example.munch.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.example.munch.data.local.entity.ProfileEntity
import com.example.munch.data.local.entity.UserEntity

/** Atomic creation prevents orphaned users if the profile insert fails. */
@Dao
interface AccountDao {
    @Query("SELECT * FROM users WHERE username = :username LIMIT 1")
    suspend fun findUserByUsername(username: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun findUserById(userId: Long): UserEntity?

    @Query("SELECT * FROM profiles WHERE userId = :userId LIMIT 1")
    suspend fun findProfile(userId: Long): ProfileEntity?

    @Query("UPDATE profiles SET heightCm = :heightCm, activityLevel = :activityLevel WHERE userId = :userId")
    suspend fun updateNutritionProfile(userId: Long, heightCm: Double?, activityLevel: String): Int

    @Insert
    suspend fun insertUser(user: UserEntity): Long

    @Insert
    suspend fun insertProfile(profile: ProfileEntity)

    @Transaction
    suspend fun createAccount(user: UserEntity, profile: ProfileEntity): Long {
        val userId = insertUser(user)
        insertProfile(profile.copy(userId = userId))
        return userId
    }
}

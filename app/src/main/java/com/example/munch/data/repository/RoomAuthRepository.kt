package com.example.munch.data.repository

import android.database.sqlite.SQLiteConstraintException
import com.example.munch.data.local.dao.AccountDao
import com.example.munch.data.local.entity.ProfileEntity
import com.example.munch.data.local.entity.UserEntity
import com.example.munch.data.security.PasswordDigest
import com.example.munch.data.security.PasswordHasher
import com.example.munch.domain.model.Account
import com.example.munch.domain.model.ActivityLevel
import com.example.munch.domain.model.Goal
import com.example.munch.domain.model.RegistrationInput
import com.example.munch.domain.model.Sex
import com.example.munch.domain.repository.AuthRepository
import com.example.munch.domain.repository.UsernameAlreadyExistsException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** All password work and database I/O are off the UI thread (TDD Section 8). */
class RoomAuthRepository(
    private val dao: AccountDao,
    private val hasher: PasswordHasher
) : AuthRepository {
    override suspend fun register(input: RegistrationInput): Account = withContext(Dispatchers.IO) {
        val username = canonical(input.username)
        if (dao.findUserByUsername(username) != null) throw UsernameAlreadyExistsException()

        val digest = hasher.hash(input.password)
        val user = UserEntity(
            username = username,
            passwordHash = digest.hash,
            salt = digest.salt,
            hashIterations = digest.iterations,
            createdAt = System.currentTimeMillis()
        )
        val profile = ProfileEntity(
            userId = 0,
            age = requireNotNull(input.age),
            sex = requireNotNull(input.sex).name,
            weightKg = requireNotNull(input.weightKg),
            goal = requireNotNull(input.goal).name,
            heightCm = input.heightCm
        )
        val id = try {
            dao.createAccount(user, profile)
        } catch (_: SQLiteConstraintException) {
            // An insert racing another device-local registration is still handled.
            throw UsernameAlreadyExistsException()
        }
        toAccount(user.copy(id = id), profile.copy(userId = id))
    }

    override suspend fun authenticate(username: String, password: String): Account? =
        withContext(Dispatchers.IO) {
            val user = dao.findUserByUsername(canonical(username)) ?: return@withContext null
            val stored = PasswordDigest(user.passwordHash, user.salt, user.hashIterations)
            if (!hasher.verify(password, stored)) return@withContext null
            val profile = dao.findProfile(user.id) ?: return@withContext null
            toAccount(user, profile)
        }

    override suspend fun findById(userId: Long): Account? = withContext(Dispatchers.IO) {
        val user = dao.findUserById(userId) ?: return@withContext null
        val profile = dao.findProfile(user.id) ?: return@withContext null
        toAccount(user, profile)
    }

    private fun toAccount(user: UserEntity, profile: ProfileEntity) = Account(
        userId = user.id,
        username = user.username,
        age = profile.age,
        sex = Sex.valueOf(profile.sex),
        weightKg = profile.weightKg,
        goal = Goal.valueOf(profile.goal),
        heightCm = profile.heightCm,
        activityLevel = ActivityLevel.entries.firstOrNull { it.name == profile.activityLevel }
            ?: ActivityLevel.LOW
    )

    private fun canonical(username: String): String = username.trim().lowercase(Locale.ROOT)
}

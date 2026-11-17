package com.example.munch.domain.usecase

import com.example.munch.domain.model.Account
import com.example.munch.domain.model.AuthResult
import com.example.munch.domain.model.Goal
import com.example.munch.domain.model.RegistrationInput
import com.example.munch.domain.model.Sex
import com.example.munch.domain.repository.AuthRepository
import com.example.munch.domain.repository.SessionRepository
import com.example.munch.domain.repository.UsernameAlreadyExistsException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fakes demonstrate that the domain is independent of Android, Room and DataStore. */
class AuthUseCasesTest {
    private val account = Account(10, "alex", 30, Sex.MALE, 80.0, Goal.GAIN_MUSCLE)
    private val data = FakeAuthRepository(account)
    private val session = FakeSessionRepository()

    @Test fun `registration saves a session`() = runBlocking {
        val result = RegisterUseCase(data, session)(
            RegistrationInput("alex", "password-long-enough", 30, Sex.MALE, 80.0, Goal.GAIN_MUSCLE)
        )
        assertTrue(result is AuthResult.Success)
        assertEquals(10L, session.signedInUserId.value)
    }

    @Test fun `registration enforces password limits before persistence or session creation`() = runBlocking {
        listOf(4, 21).forEach { length ->
            val result = RegisterUseCase(data, session)(
                RegistrationInput("alex", "a".repeat(length), 30, Sex.MALE, 80.0, Goal.GAIN_MUSCLE)
            )
            assertTrue(result is AuthResult.InvalidInput)
            assertEquals(0, data.registrationCalls)
            assertEquals(null, session.signedInUserId.value)
        }
    }

    @Test fun `registration accepts inclusive password boundaries`() = runBlocking {
        listOf(5, 20).forEach { length ->
            assertTrue(RegisterUseCase(data, session)(
                RegistrationInput("alex", "a".repeat(length), 30, Sex.MALE, 80.0, Goal.GAIN_MUSCLE)
            ) is AuthResult.Success)
        }
        assertEquals(2, data.registrationCalls)
    }

    @Test fun `repeated username is rejected`() = runBlocking {
        data.taken = true
        val result = RegisterUseCase(data, session)(
            RegistrationInput("alex", "password-long-enough", 30, Sex.MALE, 80.0, Goal.GAIN_MUSCLE)
        )
        assertEquals(AuthResult.UsernameTaken, result)
    }

    @Test fun `login rejects incorrect password without a session`() = runBlocking {
        val result = LoginUseCase(data, session)("alex", "bad-password")
        assertEquals(AuthResult.InvalidCredentials, result)
        assertEquals(null, session.signedInUserId.value)
    }

    @Test fun `saved session is read only for an existing account`() = runBlocking {
        session.signIn(10L)
        assertEquals(account, GetSignedInAccountUseCase(data, session)())
        session.signIn(11L)
        assertEquals(null, GetSignedInAccountUseCase(data, session)())
        assertEquals(null, session.signedInUserId.value)
    }

    @Test fun `logout clears local session`() = runBlocking {
        session.signIn(10L)
        LogoutUseCase(session)()
        assertEquals(null, session.signedInUserId.value)
    }
}

private class FakeAuthRepository(private val account: Account) : AuthRepository {
    var taken: Boolean = false
    var registrationCalls = 0
    override suspend fun register(input: RegistrationInput): Account {
        registrationCalls++
        if (taken) throw UsernameAlreadyExistsException()
        return account
    }
    override suspend fun authenticate(username: String, password: String): Account? =
        account.takeIf { username == "alex" && password == "password-long-enough" }
    override suspend fun findById(userId: Long): Account? = account.takeIf { it.userId == userId }
}
private class FakeSessionRepository : SessionRepository {
    override val signedInUserId = MutableStateFlow<Long?>(null)
    override suspend fun signIn(userId: Long) { signedInUserId.value = userId }
    override suspend fun signOut() { signedInUserId.value = null }
}

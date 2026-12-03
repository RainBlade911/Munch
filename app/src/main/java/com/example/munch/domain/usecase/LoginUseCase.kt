package com.example.munch.domain.usecase

import com.example.munch.domain.model.AuthResult
import com.example.munch.domain.repository.AuthRepository
import com.example.munch.domain.repository.SessionRepository

/** Checks credentials without exposing which field was incorrect. */
class LoginUseCase(
    private val authRepository: AuthRepository,
    private val sessions: SessionRepository
) {
    suspend operator fun invoke(username: String, password: String): AuthResult {
        val account = authRepository.authenticate(username.trim(), password)
            ?: return AuthResult.InvalidCredentials
        sessions.signIn(account.userId)
        return AuthResult.Success(account)
    }
}

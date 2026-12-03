package com.example.munch.domain.usecase

import com.example.munch.domain.repository.SessionRepository

/** Clears the local session; future services may add token revocation here. */
class LogoutUseCase(private val sessions: SessionRepository) {
    suspend operator fun invoke() = sessions.signOut()
}

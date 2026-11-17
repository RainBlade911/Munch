package com.example.munch.domain.usecase

import com.example.munch.domain.model.Account
import com.example.munch.domain.repository.AuthRepository
import com.example.munch.domain.repository.SessionRepository
import kotlinx.coroutines.flow.first

/** A stored ID is checked against Room; stale sessions are revoked automatically. */
class GetSignedInAccountUseCase(
    private val authRepository: AuthRepository,
    private val sessions: SessionRepository
) {
    suspend operator fun invoke(): Account? {
        val id = sessions.signedInUserId.first() ?: return null
        val account = authRepository.findById(id)
        if (account == null) sessions.signOut()
        return account
    }
}

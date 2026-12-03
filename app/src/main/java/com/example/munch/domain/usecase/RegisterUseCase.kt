package com.example.munch.domain.usecase

import com.example.munch.domain.model.AuthResult
import com.example.munch.domain.model.RegistrationInput
import com.example.munch.domain.repository.AuthRepository
import com.example.munch.domain.repository.SessionRepository
import com.example.munch.domain.repository.UsernameAlreadyExistsException
import com.example.munch.domain.validation.RegistrationValidator

/** Registers the profile atomically in the repository, then records the local session. */
class RegisterUseCase(
    private val authRepository: AuthRepository,
    private val sessions: SessionRepository,
    private val validator: RegistrationValidator = RegistrationValidator()
) {
    suspend operator fun invoke(input: RegistrationInput): AuthResult {
        val problems = validator.validate(input)
        if (problems.isNotEmpty()) return AuthResult.InvalidInput(problems)
        return try {
            val account = authRepository.register(input)
            sessions.signIn(account.userId)
            AuthResult.Success(account)
        } catch (_: UsernameAlreadyExistsException) {
            AuthResult.UsernameTaken
        }
    }
}

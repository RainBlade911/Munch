package com.example.munch.domain.model

/** Explicit result types prevent data errors leaking into the view as exceptions. */
sealed interface AuthResult {
    data class Success(val account: Account) : AuthResult
    data class InvalidInput(val errors: Set<RegistrationError>) : AuthResult
    data object UsernameTaken : AuthResult
    data object InvalidCredentials : AuthResult
}

enum class RegistrationError {
    USERNAME, PASSWORD, AGE, SEX, WEIGHT, GOAL, HEIGHT
}

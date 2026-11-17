package com.example.munch.domain.repository

import com.example.munch.domain.model.Account
import com.example.munch.domain.model.RegistrationInput

/** Storage-agnostic local account operations; replaceable by server auth later. */
interface AuthRepository {
    /** Throws UsernameAlreadyExistsException if the canonical username is occupied. */
    suspend fun register(input: RegistrationInput): Account
    suspend fun authenticate(username: String, password: String): Account?
    suspend fun findById(userId: Long): Account?
}

class UsernameAlreadyExistsException : Exception()

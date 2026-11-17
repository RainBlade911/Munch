package com.example.munch.domain.repository

import kotlinx.coroutines.flow.Flow

/** Isolated session operations; no Android or DataStore type leaks into domain. */
interface SessionRepository {
    val signedInUserId: Flow<Long?>
    suspend fun signIn(userId: Long)
    suspend fun signOut()
}

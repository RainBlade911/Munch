package com.example.munch.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.munch.domain.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Exactly one app-scoped DataStore instance for the session preferences file. */
private val Context.sessionStore by preferencesDataStore(name = "munch_session")

/** Session ID contains no password or token; it is local account separation only. */
class DataStoreSessionRepository(context: Context) : SessionRepository {
    private val store = context.applicationContext.sessionStore

    override val signedInUserId: Flow<Long?> = store.data.map { preferences ->
        preferences[USER_ID]
    }

    override suspend fun signIn(userId: Long) {
        store.edit { it[USER_ID] = userId }
    }

    override suspend fun signOut() {
        store.edit { it.remove(USER_ID) }
    }

    private companion object { val USER_ID = longPreferencesKey("signed_in_user_id") }
}

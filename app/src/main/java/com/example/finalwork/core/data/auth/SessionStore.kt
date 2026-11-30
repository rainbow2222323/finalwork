package com.example.finalwork.core.data.auth

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.finalwork.core.network.AuthPayload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Session(
    val token: String,
    val userId: Long,
    val username: String,
    val nickname: String
)

sealed interface SessionState {
    data object LoggedOut : SessionState
    data class LoggedIn(val session: Session) : SessionState
}

interface SessionStore {
    val sessionState: Flow<SessionState>
    suspend fun save(payload: AuthPayload)
    suspend fun clear()
}

internal fun toSessionState(
    token: String?,
    userId: Long,
    username: String?,
    nickname: String?
): SessionState {
    if (token.isNullOrBlank()) return SessionState.LoggedOut
    return SessionState.LoggedIn(
        Session(token, userId, username.orEmpty(), nickname.orEmpty())
    )
}

private val Context.authDataStore by preferencesDataStore(name = "auth_session")

class DataStoreSessionStore(private val context: Context) : SessionStore {

    private object Keys {
        val token = stringPreferencesKey("token")
        val userId = longPreferencesKey("userId")
        val username = stringPreferencesKey("username")
        val nickname = stringPreferencesKey("nickname")
    }

    override val sessionState: Flow<SessionState> = context.authDataStore.data.map { prefs ->
        toSessionState(
            token = prefs[Keys.token],
            userId = prefs[Keys.userId] ?: 0L,
            username = prefs[Keys.username],
            nickname = prefs[Keys.nickname]
        )
    }

    override suspend fun save(payload: AuthPayload) {
        context.authDataStore.edit { prefs ->
            prefs[Keys.token] = payload.token
            prefs[Keys.userId] = payload.user.id
            prefs[Keys.username] = payload.user.username
            prefs[Keys.nickname] = payload.user.nickname
        }
    }

    override suspend fun clear() {
        context.authDataStore.edit { it.clear() }
    }
}

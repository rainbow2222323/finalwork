package com.example.finalwork.core.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.finalwork.core.data.auth.SessionState
import com.example.finalwork.core.rememberAppContainer
import com.example.finalwork.feature.auth.AuthScreen

/**
 * 登录门控：未登录展示登录/注册页，登录后进入主界面。
 */
@Composable
fun FocusRoot() {
    val container = rememberAppContainer()
    val state by container.sessionStore.sessionState
        .collectAsStateWithLifecycle(initialValue = null)

    when (val current = state) {
        null -> Box(Modifier.fillMaxSize())
        SessionState.LoggedOut -> AuthScreen(container)
        is SessionState.LoggedIn -> {
            LaunchedEffect(current.session.userId) {
                container.claimLegacyData(current.session.userId)
            }
            FocusNavHost(userId = current.session.userId)
        }
    }
}

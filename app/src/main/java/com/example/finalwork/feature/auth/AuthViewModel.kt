package com.example.finalwork.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.finalwork.core.data.auth.SessionState
import com.example.finalwork.core.data.auth.SessionStore
import com.example.finalwork.core.network.ApiResult
import com.example.finalwork.core.network.AuthApi
import com.example.finalwork.core.network.AuthPayload
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthMode { LOGIN, REGISTER }

data class AuthUiState(
    val mode: AuthMode = AuthMode.LOGIN,
    val username: String = "",
    val password: String = "",
    val confirm: String = "",
    val nickname: String = "",
    val loading: Boolean = false,
    val error: String? = null
)

class AuthViewModel(
    private val api: AuthApi,
    private val sessionStore: SessionStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        // 退出登录后清空密码类输入，避免共用设备上残留的凭据可直接再次登录。
        viewModelScope.launch {
            sessionStore.sessionState.collect { state ->
                if (state is SessionState.LoggedOut) {
                    _uiState.update { it.copy(password = "", confirm = "") }
                }
            }
        }
    }

    fun setMode(mode: AuthMode) {
        _uiState.update { it.copy(mode = mode, error = null) }
    }

    fun onUsernameChange(value: String) {
        _uiState.update { it.copy(username = value, error = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, error = null) }
    }

    fun onConfirmChange(value: String) {
        _uiState.update { it.copy(confirm = value, error = null) }
    }

    fun onNicknameChange(value: String) {
        _uiState.update { it.copy(nickname = value, error = null) }
    }

    fun submit() {
        val state = _uiState.value
        if (state.loading) return

        val error = validate(state)
        if (error != null) {
            _uiState.update { it.copy(error = error) }
            return
        }

        _uiState.update { it.copy(loading = true, error = null) }
        if (state.mode == AuthMode.LOGIN) {
            api.login(state.username, state.password, ::handleResult)
        } else {
            api.register(
                state.username,
                state.password,
                state.nickname.ifBlank { null },
                ::handleResult
            )
        }
    }

    private fun validate(state: AuthUiState): String? {
        if (state.username.isBlank()) return "请输入用户名"
        if (state.password.length < 6) return "密码至少 6 位"
        if (state.mode == AuthMode.REGISTER && state.password != state.confirm) {
            return "两次密码不一致"
        }
        return null
    }

    private fun handleResult(result: ApiResult<AuthPayload>) {
        when (result) {
            is ApiResult.Success -> viewModelScope.launch {
                sessionStore.save(result.data)
                _uiState.update { it.copy(loading = false, error = null) }
            }

            is ApiResult.ApiError -> _uiState.update {
                it.copy(loading = false, error = result.message)
            }

            is ApiResult.NetworkError -> _uiState.update {
                it.copy(loading = false, error = result.message)
            }
        }
    }
}

fun authViewModelFactory(
    api: AuthApi,
    sessionStore: SessionStore
): ViewModelProvider.Factory = viewModelFactory {
    initializer { AuthViewModel(api, sessionStore) }
}

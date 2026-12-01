package com.example.finalwork.feature.auth

import com.example.finalwork.core.data.auth.Session
import com.example.finalwork.core.data.auth.SessionState
import com.example.finalwork.core.data.auth.SessionStore
import com.example.finalwork.core.network.ApiResult
import com.example.finalwork.core.network.AuthApi
import com.example.finalwork.core.network.AuthPayload
import com.example.finalwork.core.network.UserInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = StandardTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val fakeApi = FakeAuthApi()
    private val fakeStore = FakeSessionStore()
    // 延迟到测试方法内（MainDispatcherRule 生效后）再构造，避免 init 中的
    // viewModelScope.launch 在测试调度器安装前访问 Dispatchers.Main。
    private val viewModel: AuthViewModel by lazy { AuthViewModel(fakeApi, fakeStore) }

    @Test
    fun blankUsernameShowsError() {
        viewModel.onUsernameChange("")
        viewModel.onPasswordChange("secret1")

        viewModel.submit()

        assertEquals("请输入用户名", viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.loading)
    }

    @Test
    fun shortPasswordShowsError() {
        viewModel.onUsernameChange("alice")
        viewModel.onPasswordChange("123")

        viewModel.submit()

        assertEquals("密码至少 6 位", viewModel.uiState.value.error)
    }

    @Test
    fun mismatchedConfirmShowsError() {
        viewModel.setMode(AuthMode.REGISTER)
        viewModel.onUsernameChange("alice")
        viewModel.onPasswordChange("secret1")
        viewModel.onConfirmChange("secret2")

        viewModel.submit()

        assertEquals("两次密码不一致", viewModel.uiState.value.error)
    }

    @Test
    fun loginSuccessSavesSessionAndClearsLoading() {
        fakeApi.loginResponse = ApiResult.Success(
            AuthPayload("token-1", UserInfo(1, "alice", "小艾"))
        )
        viewModel.onUsernameChange("alice")
        viewModel.onPasswordChange("secret1")

        viewModel.submit()
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        assertNotNull(fakeStore.saved)
        assertEquals("token-1", fakeStore.saved?.token)
        assertFalse(viewModel.uiState.value.loading)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun loggedOutClearsPasswordAndConfirmButKeepsUsername() {
        val store = MutableFakeSessionStore()
        val vm = AuthViewModel(fakeApi, store)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        vm.onUsernameChange("alice")
        vm.onPasswordChange("secret1")
        vm.setMode(AuthMode.REGISTER)
        vm.onConfirmChange("secret1")

        store.state.value = SessionState.LoggedIn(Session("token-1", 1, "alice", "小艾"))
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()
        assertEquals("secret1", vm.uiState.value.password)

        store.state.value = SessionState.LoggedOut
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        assertEquals("alice", vm.uiState.value.username)
        assertEquals("", vm.uiState.value.password)
        assertEquals("", vm.uiState.value.confirm)
    }

    @Test
    fun apiErrorShowsMessage() {
        fakeApi.loginResponse = ApiResult.ApiError(401, "用户名或密码错误")
        viewModel.onUsernameChange("alice")
        viewModel.onPasswordChange("secret1")

        viewModel.submit()
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        assertEquals("用户名或密码错误", viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.loading)
    }
}

private class FakeAuthApi : AuthApi {
    var loginResponse: ApiResult<AuthPayload> = ApiResult.NetworkError("unset")

    override fun register(
        username: String,
        password: String,
        nickname: String?,
        onResult: (ApiResult<AuthPayload>) -> Unit
    ) {
        onResult(loginResponse)
    }

    override fun login(
        username: String,
        password: String,
        onResult: (ApiResult<AuthPayload>) -> Unit
    ) {
        onResult(loginResponse)
    }

    override fun me(token: String, onResult: (ApiResult<UserInfo>) -> Unit) {
        onResult(ApiResult.NetworkError("unused"))
    }
}

private class MutableFakeSessionStore : SessionStore {
    val state = MutableStateFlow<SessionState>(SessionState.LoggedOut)

    override val sessionState: Flow<SessionState> = state

    override suspend fun save(payload: AuthPayload) {
        state.value = SessionState.LoggedIn(
            Session(payload.token, payload.user.id, payload.user.username, payload.user.nickname)
        )
    }

    override suspend fun clear() {
        state.value = SessionState.LoggedOut
    }
}

private class FakeSessionStore : SessionStore {
    var saved: AuthPayload? = null

    override val sessionState: Flow<SessionState> = flowOf(SessionState.LoggedOut)

    override suspend fun save(payload: AuthPayload) {
        saved = payload
    }

    override suspend fun clear() {
        saved = null
    }
}

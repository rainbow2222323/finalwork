package com.example.finalwork.core

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.example.finalwork.core.data.auth.DataStoreSessionStore
import com.example.finalwork.core.data.auth.SessionStore
import com.example.finalwork.core.data.db.AppDatabase
import com.example.finalwork.core.data.repo.FocusRepository
import com.example.finalwork.core.data.repo.TaskRepository
import com.example.finalwork.core.data.settings.UserPreferencesRepository
import com.example.finalwork.core.network.AuthApi
import com.example.finalwork.core.network.VolleyAuthApi

/**
 * 应用入口。持有全局唯一的 [AppContainer]（手工依赖注入容器）。
 * 成员 A（张恩鸣）负责维护。
 */
class FocusPlanetApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/**
 * 依赖注入容器：数据库、仓库、偏好设置。
 * 只依赖 core 内部类型，不依赖任何 feature 页面。
 */
class AppContainer(context: Context) {

    private val database: AppDatabase = AppDatabase.build(context)

    val taskRepository: TaskRepository = TaskRepository(database.taskDao())
    val focusRepository: FocusRepository =
        FocusRepository(database.focusRecordDao(), database.treeDao())
    val userPreferencesRepository: UserPreferencesRepository =
        UserPreferencesRepository(context)
    val sessionStore: SessionStore = DataStoreSessionStore(context)
    val authApi: AuthApi = VolleyAuthApi(context)

    /** 首次登录时把迁移前无归属的旧数据认领给该账号。 */
    suspend fun claimLegacyData(userId: Long) {
        taskRepository.claimLegacy(userId)
        focusRepository.claimLegacy(userId)
    }
}

/** 在 Compose 中获取全局容器。 */
@Composable
fun rememberAppContainer(): AppContainer {
    val context = LocalContext.current
    val app = context.applicationContext
    return if (app is FocusPlanetApp) app.container else error("Application 不是 FocusPlanetApp")
}

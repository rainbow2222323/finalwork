# 账号 Web 服务 + Android 登录注册 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 新增 Spring Boot 账号服务（注册/登录/查询当前账号，H2 持久化），并在 Android 端加入登录注册页与登录态门控。

**Architecture:** 仓库内新建独立 `server/` Gradle 工程，Spring Boot 4.2 + JPA + H2 文件库，BCrypt 存密码，JWT 作登录凭证。Android 端用现有 Volley + Gson 调接口，token 与用户信息存独立 DataStore，根路由根据 SessionState 决定显示登录页还是现有底部导航。

**Tech Stack:** Kotlin 2.2.10、Spring Boot 4.2.0、Java 21、Gradle 9.5.1、H2、jjwt 0.12.6、spring-security-crypto；Android Jetpack Compose、Volley 1.2.1、Gson 2.13.2、DataStore 1.3.0。

**Spec:** `docs/superpowers/specs/2026-12-03-account-web-task-ui-design.md`

**本计划范围：** 设计文档 §6–§7 以及 §8.1 中的账号数据隔离（账号 Web 服务、Android 登录注册、登录态、`ownerId` 本地隔离）。任务页细化（Room v3 字段/UI）与 §9 全局美化另立计划（见文末）。

## Global Constraints

- 后端端口 `8080`；模拟器通过 `http://10.0.2.2:8080/` 访问。
- 后端构建使用阿里云镜像：`https://maven.aliyun.com/repository/public`（中央）、`.../gradle-plugin`（插件）；不使用 MySQL/Docker。
- `username`：3–20 位，正则 `^[A-Za-z0-9_]+$`；`password` 至少 6 位；`nickname` ≤ 20，缺省等于 username。
- 密码只用 BCrypt 存哈希；JWT HS256，有效期 7 天（`604800000` ms），密钥可由环境变量 `JWT_SECRET` 覆盖。
- H2：开发/运行 `jdbc:h2:file:./data/focusdb;DB_CLOSE_ON_EXIT=FALSE`，测试用内存库 `jdbc:h2:mem:testdb`。
- Android：`minSdk 24`、`compileSdk 37.1`。
- 业务数据按账号隔离：`tasks`/`focus_records`/`trees` 增加 `@ColumnInfo(defaultValue = "0") ownerId: Long = 0L`，所有查询带 `ownerId = :userId`；旧数据（`ownerId=0`）由本设备首个登录账号认领（UPDATE 置为该 userId）；退出登录不清空数据。
- 所有网络回调在主线程；错误统一 `ApiResult`。后端错误体统一 `{code, message}`。
- Spring Boot 4 的测试注解包已模块化：`@DataJpaTest`、`@AutoConfigureMockMvc` 等以 `C:\Users\forever alone\Downloads\final-springboot-library\demo`（同为 Boot 4.2）里的 import 为准。
- 每个任务结束必须能独立通过其验证命令并提交。

## Review Focus

1. 模拟器访问主机后端（地址/端口错误或后端未启动会一直网络错误）→ Task 6 配置测试 + Task 10 手动联调。
2. 重复用户名注册返回 500 而非 409（唯一约束异常未转换）→ Task 3/4 测试。
3. 空/空白用户名或密码被放行，或非法输入 500 → Task 4 校验测试、Task 9 客户端校验测试。
4. token 无效/过期时 App 卡在主界面不退出 → Task 10 手动步骤（清空 token 后验证回登录页）。
5. 进程重启后登录态丢失或闪一下登录页 → Task 8 SessionState 测试 + Task 10 手动重启验证。
6. 账号 B 登录后看到账号 A 的任务/统计，或旧数据升级后消失 → Task 11 DAO 隔离/认领测试 + 手动双账号验证。

---

### Task 1: 搭建 `server/` Spring Boot 工程

**Files:**
- Create: `server/settings.gradle.kts`、`server/build.gradle.kts`、`server/gradle.properties`
- Create: `server/src/main/kotlin/com/example/finalwork/server/ServerApplication.kt`
- Create: `server/src/main/resources/application.yml`、`server/src/test/resources/application.yml`
- Create: `server/src/test/kotlin/com/example/finalwork/server/ServerApplicationTest.kt`
- Modify: 根目录 `.gitignore`（追加 `server/build/`、`server/data/`、`server/.gradle/`）
- Copy: Android 工程根目录的 `gradlew`、`gradlew.bat`、`gradle/wrapper/gradle-wrapper.jar`；新建 `server/gradle/wrapper/gradle-wrapper.properties`，`distributionUrl=https\://services.gradle.org/distributions/gradle-9.5.1-bin.zip`（本机已缓存该版本）

**Interfaces:**
- Produces: 可运行的 Gradle 工程；`ServerApplication` 启动类；`ServerApplicationTest.contextLoads()`

- [ ] **Step 1: 复制 wrapper 并写构建文件**

`server/build.gradle.kts`：

```kotlin
plugins {
    kotlin("jvm") version "2.2.10"
    kotlin("plugin.spring") version "2.2.10"
    kotlin("plugin.jpa") version "2.2.10"
    id("org.springframework.boot") version "4.2.0"
    id("io.spring.dependency-management") version "1.1.7"
}
group = "com.example"
version = "0.0.1-SNAPSHOT"
java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }
repositories {
    maven("https://maven.aliyun.com/repository/public")
    maven("https://maven.aliyun.com/repository/google")
}
dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.security:spring-security-crypto")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("io.jsonwebtoken:jjwt-api:0.12.6")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:0.12.6")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.12.6")
    runtimeOnly("com.h2database:h2")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
tasks.test { useJUnitPlatform() }
```

`server/settings.gradle.kts`：`rootProject.name = "server"`，并在 `pluginManagement.repositories` 里放 `gradlePluginPortal()`、`maven("https://maven.aliyun.com/repository/gradle-plugin")`、`maven("https://maven.aliyun.com/repository/public")`。

`server/gradle.properties`：`org.gradle.jvmargs=-Xmx1g`。

根 `.gitignore` 追加三行：`server/build/`、`server/data/`、`server/.gradle/`（H2 数据文件不入库）。

- [ ] **Step 2: 写启动类与配置**

`ServerApplication.kt`：`@SpringBootApplication class ServerApplication` + `fun main(args: Array<String>) { runApplication<ServerApplication>(*args) }`。

`application.yml`（main）：`server.port: 8080`；datasource 的 url/driver/username(`sa`)/空 password；`jpa.hibernate.ddl-auto: update`、`open-in-view: false`；`h2.console.enabled: true`；`app.jwt.secret: ${JWT_SECRET:dev-only-secret-change-me-please-32bytes-min}`、`app.jwt.expiration-ms: 604800000`。

`application.yml`（test）：`jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1`、`ddl-auto: create-drop`。

- [ ] **Step 3: 写上下文测试**

```kotlin
@SpringBootTest
class ServerApplicationTest {
    @Test fun contextLoads() { }
}
```

- [ ] **Step 4: 运行验证**

Run: `cd server && ./gradlew test --tests "com.example.finalwork.server.ServerApplicationTest" --console=plain`
Expected: `BUILD SUCCESSFUL`（首次会从阿里云下载依赖）。

- [ ] **Step 5: Commit**

```bash
git add server
git commit -m "feat(server): 搭建 Spring Boot 账号服务工程"
```

---

### Task 2: 账号实体与仓库

**Files:**
- Create: `server/src/main/kotlin/com/example/finalwork/server/account/Account.kt`
- Create: `server/src/main/kotlin/com/example/finalwork/server/account/AccountRepository.kt`
- Test: `server/src/test/kotlin/com/example/finalwork/server/account/AccountRepositoryTest.kt`

**Interfaces:**
- Produces:
  - `@Entity @Table(name="accounts") data class Account(@Id @GeneratedValue var id: Long? = null, @Column(unique=true, nullable=false) var username: String, var passwordHash: String, var nickname: String, var createdAt: Instant)`
  - `interface AccountRepository : JpaRepository<Account, Long> { fun findByUsername(username: String): Account?; fun existsByUsername(username: String): Boolean }`

- [ ] **Step 1: 写失败测试**

`@DataJpaTest` 两个用例：`savesAndFindsByUsername`（save+flush 后 `findByUsername` 命中且 passwordHash 一致）；`rejectsDuplicateUsername`（同 username 第二次 `saveAndFlush` 断言抛 `DataIntegrityViolationException`）。

- [ ] **Step 2: 运行确认失败**

Run: `cd server && ./gradlew test --tests "*AccountRepositoryTest*" --console=plain`
Expected: FAIL（找不到 `Account`/`AccountRepository`）。

- [ ] **Step 3: 实现实体与仓库**（按 Interfaces 的签名与注解）

- [ ] **Step 4: 运行确认通过**

Run: `cd server && ./gradlew test --tests "*AccountRepositoryTest*" --console=plain`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add server/src
git commit -m "feat(server): 账号实体与仓库"
```

---

### Task 3: JWT、密码编码与账号服务

**Files:**
- Create: `server/src/main/kotlin/com/example/finalwork/server/common/ApiException.kt`
- Create: `server/src/main/kotlin/com/example/finalwork/server/auth/JwtService.kt`
- Create: `server/src/main/kotlin/com/example/finalwork/server/auth/AuthService.kt`
- Create: `server/src/main/kotlin/com/example/finalwork/server/auth/dto/UserView.kt`、`AuthResult.kt`
- Create: `server/src/main/kotlin/com/example/finalwork/server/config/SecurityConfig.kt`（只提供 `BCryptPasswordEncoder` Bean）
- Test: `server/src/test/kotlin/com/example/finalwork/server/auth/AuthServiceTest.kt`

**Interfaces:**
- Produces:
  - `class ApiException(val status: HttpStatus, override val message: String) : RuntimeException(message)`
  - `data class UserView(val id: Long, val username: String, val nickname: String)`（注册/登录响应中的 user）
  - `data class MeView(val id: Long, val username: String, val nickname: String, val createdAt: Instant)`（`/me` 响应）
  - `data class AuthResult(val token: String, val user: UserView)`
  - `class JwtService { fun generate(account: Account): String; fun parseAccountId(token: String): Long }`（无效/过期抛 `ApiException(UNAUTHORIZED,"登录已失效")`）
  - `class AuthService { fun register(username: String, password: String, nickname: String?): AuthResult; fun login(username: String, password: String): AuthResult; fun me(token: String): MeView }`
  - `AuthService` 校验规则：username 正则、密码长度；重复用户名抛 `ApiException(CONFLICT,"用户名已存在")`；登录失败抛 `ApiException(UNAUTHORIZED,"用户名或密码错误")`。

- [ ] **Step 1: 写失败测试**

`@SpringBootTest` + `@Autowired AuthService`、`AccountRepository`。用例：
- `registerCreatesAccountAndReturnsToken`：register("alice","secret1",null) 返回 token 非空、user.username=="alice"、nickname=="alice"；库中 passwordHash 不等于明文且以 `$2` 开头。
- `registerRejectsDuplicateUsername`：断言 `ApiException` 且 `status == CONFLICT`。
- `registerRejectsInvalidUsername`：`"a b"` → 异常且 `status == BAD_REQUEST`。
- `loginRejectsWrongPassword`：`status == UNAUTHORIZED`。
- `meRejectsInvalidToken`：`status == UNAUTHORIZED`。
- `meReturnsUserForValidToken`：register 后用 token 调 me，id/username 一致。

- [ ] **Step 2: 运行确认失败**

Run: `cd server && ./gradlew test --tests "*AuthServiceTest*" --console=plain`
Expected: FAIL（类不存在）。

- [ ] **Step 3: 实现**（jjwt 0.12 API：`Jwts.builder().subject(id).issuedAt().expiration().signWith(key).compact()`；解析用 `Jwts.parser().verifyWith(key).build().parseSignedClaims(token)`；密钥 `Keys.hmacShaKeyFor(secret.toByteArray())`，secret 不足 32 字节补足到 32）。`register` 先 `existsByUsername` 再保存；`nickname?.takeIf{it.isNotBlank()} ?: username`。

- [ ] **Step 4: 运行确认通过**

Run: `cd server && ./gradlew test --tests "*AuthServiceTest*" --console=plain`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add server/src
git commit -m "feat(server): JWT 与账号注册登录服务"
```

---

### Task 4: REST 接口、校验与错误处理

**Files:**
- Create: `server/src/main/kotlin/com/example/finalwork/server/auth/AuthController.kt`
- Create: `server/src/main/kotlin/com/example/finalwork/server/auth/dto/RegisterRequest.kt`、`LoginRequest.kt`（响应直接复用 Task 3 的 `AuthResult` / `MeView`）
- Create: `server/src/main/kotlin/com/example/finalwork/server/common/GlobalExceptionHandler.kt`
- Test: `server/src/test/kotlin/com/example/finalwork/server/auth/AuthControllerTest.kt`

**Interfaces:**
- Produces（HTTP）：
  - `POST /api/auth/register` body `{username,password,nickname?}` → 201 `{token,user:{id,username,nickname}}`
  - `POST /api/auth/login` body `{username,password}` → 200 同上
  - `GET /api/auth/me` header `Authorization: Bearer <token>` → 200 `{id,username,nickname,createdAt}`
  - 错误 JSON：`{"code":<status>,"message":"..."}`
- `RegisterRequest`：`@field:Pattern(regexp="^[A-Za-z0-9_]{3,20}$") username`、`@field:Size(min=6) password`、`@field:Size(max=20) nickname: String?`；`LoginRequest`：`@field:NotBlank username`、`@field:NotBlank password`。

- [ ] **Step 1: 写失败测试**

`@SpringBootTest` + `@AutoConfigureMockMvc`。用例：
- `registerReturns201WithToken`
- `registerDuplicateReturns409`
- `registerInvalidBodyReturns400`
- `loginReturns200WithToken`
- `loginWrongPasswordReturns401`
- `meWithoutTokenReturns401`
- `meWithTokenReturnsUser`

断言 content 类型为 JSON、字段存在、错误体含 `code` 与 `message`。

- [ ] **Step 2: 运行确认失败**

Run: `cd server && ./gradlew test --tests "*AuthControllerTest*" --console=plain`
Expected: FAIL。

- [ ] **Step 3: 实现**：`@RestController @RequestMapping("/api/auth")`；`@PostMapping`/`@GetMapping`；`@Valid @RequestBody`；`GlobalExceptionHandler` 处理 `ApiException`、`MethodArgumentNotValidException`（取第一个字段错误 → 400）、`DataIntegrityViolationException`（→ 409 "用户名已存在"）。`me` 从 `@RequestHeader("Authorization")` 取 `Bearer ` 前缀，缺失或不匹配抛 401。

- [ ] **Step 4: 运行确认通过**

Run: `cd server && ./gradlew test --tests "*AuthControllerTest*" --console=plain`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add server/src
git commit -m "feat(server): 注册登录 REST 接口与统一错误处理"
```

---

### Task 5: 启动服务并用 curl 冒烟

**Files:** 无新增（仅修复冒烟发现的问题）

- [ ] **Step 1: 打包并启动**

```bash
cd server && ./gradlew bootJar --console=plain && cd ..
java -jar server/build/libs/server-0.0.1-SNAPSHOT.jar > /tmp/server.log 2>&1 &
```

等待日志出现 `Started ServerApplication`（`sleep 5 && grep "Started ServerApplication" /tmp/server.log`）。

- [ ] **Step 2: 冒烟**

```bash
curl -s -X POST http://localhost:8080/api/auth/register -H "Content-Type: application/json" -d '{"username":"smoke_user","password":"secret1"}'
curl -s -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d '{"username":"smoke_user","password":"secret1"}'
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d '{"username":"smoke_user","password":"secret1"}' | sed -E 's/.*"token":"([^"]+)".*/\1/')
curl -s http://localhost:8080/api/auth/me -H "Authorization: Bearer $TOKEN"
curl -s -o /dev/null -w "%{http_code}\n" -X POST http://localhost:8080/api/auth/register -H "Content-Type: application/json" -d '{"username":"smoke_user","password":"secret1"}'
```

Expected：注册 201 且含 token；登录 200；me 200 且 username 为 `smoke_user`；第二次注册输出 `409`。

- [ ] **Step 3: 停止服务并清理测试数据**

`jps -l` 找到 `server-0.0.1-SNAPSHOT.jar` 的 pid 后 `kill <pid>`；服务停止后删除 `server/data/focusdb.mv.db`（仅本次冒烟数据）。

- [ ] **Step 4: Commit（如有修复）**

```bash
git add server && git commit -m "fix(server): 冒烟测试修正"
```

---

### Task 6: Android 基础配置（API 地址与明文放行）

**Files:**
- Modify: `app/build.gradle.kts`（`buildFeatures { buildConfig = true }`；`defaultConfig` 加 `buildConfigField("String","API_BASE_URL","\"http://10.0.2.2:8080/\"")`）

**Interfaces:**
- Produces: `BuildConfig.API_BASE_URL`（String，带结尾 `/`）

- [ ] **Step 1: 修改构建配置**

现有 `network_security_config.xml` 的 `base-config` 已全局允许明文，无需改动。

- [ ] **Step 2: 验证**

Run: `./gradlew :app:assembleDebug --console=plain`
Expected: `BUILD SUCCESSFUL`；`app/build/generated/source/buildConfig/debug/com/example/finalwork/BuildConfig.java` 含 `API_BASE_URL`。

- [ ] **Step 3: Commit**

```bash
git add app/build.gradle.kts
git commit -m "feat(app): 配置账号服务地址"
```

---

### Task 7: Android 网络层（Volley + Gson）

**Files:**
- Create: `app/src/main/java/com/example/finalwork/core/network/ApiClient.kt`
- Create: `app/src/main/java/com/example/finalwork/core/network/ApiResult.kt`
- Create: `app/src/main/java/com/example/finalwork/core/network/AuthModels.kt`
- Create: `app/src/main/java/com/example/finalwork/core/network/AuthApi.kt`
- Test: `app/src/test/java/com/example/finalwork/core/network/AuthModelsTest.kt`

**Interfaces:**
- Produces:
  - `object ApiClient { fun requestQueue(context: Context): RequestQueue; val gson: Gson }`（RequestQueue 按 `context.applicationContext` 惰性创建并缓存，Gson 用 `GsonBuilder().create()`）
  - `sealed interface ApiResult<out T> { data class Success<T>(val data: T): ApiResult<T>; data class ApiError(val code: Int, val message: String): ApiResult<Nothing>; data class NetworkError(val message: String): ApiResult<Nothing> }`
  - `data class UserInfo(val id: Long, val username: String, val nickname: String)`（字段名与后端一致，Gson 无需 `@SerializedName`）
  - `data class AuthPayload(val token: String, val user: UserInfo)`
  - `data class ApiErrorBody(val code: Int = 0, val message: String = "")`
  - `interface AuthApi { fun register(username: String, password: String, nickname: String?, onResult: (ApiResult<AuthPayload>) -> Unit); fun login(username: String, password: String, onResult: (ApiResult<AuthPayload>) -> Unit); fun me(token: String, onResult: (ApiResult<UserInfo>) -> Unit) }`
  - `class VolleyAuthApi(private val context: Context) : AuthApi`（RequestQueue 与 Gson 取自 `ApiClient`（`ApiClient.requestQueue(context)`）；`POST {API_BASE_URL}api/auth/register|login`、`GET {API_BASE_URL}api/auth/me`，body 用 `JsonObjectRequest`，`me` 带 `Authorization: Bearer <token>`；HTTP 非 2xx 时用 `ApiClient.gson` 解析 `ApiErrorBody` 为 `ApiError`；VolleyError 无响应为 `NetworkError`）

- [ ] **Step 1: 写失败测试**

`AuthModelsTest`（纯 JVM，Gson）：`parsesAuthPayload`（JSON `{"token":"t","user":{"id":1,"username":"a","nickname":"n"}}` → 字段一致）；`parsesErrorBody`（`{"code":409,"message":"用户名已存在"}`）。

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew :app:testDebugUnitTest --tests "*AuthModelsTest*" --console=plain`
Expected: FAIL（类不存在）。

- [ ] **Step 3: 实现**（按 Interfaces；Gson 用 `GsonBuilder().create()`；回调通过 `Handler(Looper.getMainLooper())` 保证主线程不是必须——Volley 回调本身在主线程，直接调用 `onResult`）。

- [ ] **Step 4: 运行确认通过**

Run: `./gradlew :app:testDebugUnitTest --tests "*AuthModelsTest*" --console=plain`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/example/finalwork/core/network app/src/test/java/com/example/finalwork/core/network
git commit -m "feat(app): 账号接口网络层"
```

---

### Task 8: 登录态存储与会话状态

**Files:**
- Create: `app/src/main/java/com/example/finalwork/core/data/auth/SessionStore.kt`
- Modify: `app/src/main/java/com/example/finalwork/core/FocusPlanetApp.kt`（`AppContainer` 增加 `val sessionStore: SessionStore = DataStoreSessionStore(context)` 与 `val authApi: AuthApi = VolleyAuthApi(context)`）
- Test: `app/src/test/java/com/example/finalwork/core/data/auth/SessionStateTest.kt`

**Interfaces:**
- Produces:
  - `data class Session(val token: String, val userId: Long, val username: String, val nickname: String)`
  - `sealed interface SessionState { data object LoggedOut: SessionState; data class LoggedIn(val session: Session): SessionState }`
  - `interface SessionStore { val sessionState: Flow<SessionState>; suspend fun save(payload: AuthPayload); suspend fun clear() }`
  - `class DataStoreSessionStore(context: Context) : SessionStore`（独立 DataStore 文件名 `auth_session`，键 token/userId/username/nickname）
  - `internal fun toSessionState(token: String?, userId: Long, username: String?, nickname: String?): SessionState`（token 为 null 或空白 → LoggedOut）

- [ ] **Step 1: 写失败测试**：`toSessionState(null,0,null,null)` → LoggedOut；`toSessionState("t",1,"a","n")` → LoggedIn 且字段一致；`toSessionState("  ",1,"a","n")` → LoggedOut。

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew :app:testDebugUnitTest --tests "*SessionStateTest*" --console=plain`
Expected: FAIL。

- [ ] **Step 3: 实现**（`preferencesDataStore(name="auth_session")`；`save` 写四个键；`clear` 清空；`sessionState = data.map{...}`）。

- [ ] **Step 4: 运行确认通过**

Run: `./gradlew :app:testDebugUnitTest --tests "*SessionStateTest*" --console=plain`
Expected: PASS；再跑 `./gradlew :app:assembleDebug` 确认容器改动可编译。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/example/finalwork/core/data/auth app/src/main/java/com/example/finalwork/core/FocusPlanetApp.kt app/src/test/java/com/example/finalwork/core/data/auth
git commit -m "feat(app): 登录态持久化"
```

---

### Task 9: 登录/注册页与 ViewModel

**Files:**
- Create: `app/src/main/java/com/example/finalwork/feature/auth/AuthViewModel.kt`
- Create: `app/src/main/java/com/example/finalwork/feature/auth/AuthScreen.kt`
- Modify: `gradle/libs.versions.toml`（新增 `coroutines = "1.10.2"`、`kotlinx-coroutines-test`）
- Modify: `app/build.gradle.kts`（`testImplementation(libs.kotlinx.coroutines.test)`）
- Test: `app/src/test/java/com/example/finalwork/feature/auth/AuthViewModelTest.kt`（含 `MainDispatcherRule`，使用 `StandardTestDispatcher`）

**Interfaces:**
- Produces:
  - `enum class AuthMode { LOGIN, REGISTER }`
  - `data class AuthUiState(val mode: AuthMode = LOGIN, val username: String = "", val password: String = "", val confirm: String = "", val nickname: String = "", val loading: Boolean = false, val error: String? = null)`
  - `class AuthViewModel(private val api: AuthApi, private val sessionStore: SessionStore) : ViewModel()`，方法：`setMode`、`onUsernameChange`、`onPasswordChange`、`onConfirmChange`、`onNicknameChange`、`submit()`
  - `fun authViewModelFactory(api: AuthApi, sessionStore: SessionStore): ViewModelProvider.Factory`
  - `@Composable fun AuthScreen(container: AppContainer)`
- 校验规则（客户端）：username 空白 → "请输入用户名"；password 少于 6 位 → "密码至少 6 位"；注册模式 confirm 不一致 → "两次密码不一致"；loading 时忽略 submit。

- [ ] **Step 1: 写失败测试**：假 `AuthApi` 与假 `SessionStore`。
  - `blankUsernameShowsError`
  - `shortPasswordShowsError`
  - `mismatchedConfirmShowsError`（注册模式）
  - `loginSuccessSavesSessionAndClearsLoading`（假 api 回调 Success；断言 `saved != null`、`state.loading == false`、`state.error == null`）
  - `apiErrorShowsMessage`（回调 ApiError(401,"用户名或密码错误")；断言 state.error 为该文案）

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew :app:testDebugUnitTest --tests "*AuthViewModelTest*" --console=plain`
Expected: FAIL。

- [ ] **Step 3: 实现 ViewModel**（`viewModelScope.launch` 调 api；回调里 `sessionStore.save` 也用 `viewModelScope.launch`）。

- [ ] **Step 4: 实现 AuthScreen**：`Scaffold`；品牌标题"专注星球"；`TabRow` 登录/注册；`OutlinedTextField`（密码 `PasswordVisualTransformation`）；主按钮 loading 时禁用并显示 `CircularProgressIndicator`；错误 `Text` 用 `colorScheme.error`；注册模式多两个字段。用 `viewModel(factory = authViewModelFactory(container.authApi, container.sessionStore))`。

- [ ] **Step 5: 运行验证**

Run: `./gradlew :app:testDebugUnitTest --tests "*AuthViewModelTest*" --console=plain && ./gradlew :app:assembleDebug --console=plain`
Expected: 测试 PASS、构建 SUCCESSFUL。

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/example/finalwork/feature/auth app/src/test/java/com/example/finalwork/feature/auth gradle/libs.versions.toml app/build.gradle.kts
git commit -m "feat(app): 登录注册页"
```

---

### Task 10: 登录门控、退出登录与联调

**Files:**
- Create: `app/src/main/java/com/example/finalwork/core/nav/FocusRoot.kt`
- Modify: `app/src/main/java/com/example/finalwork/MainActivity.kt`（改调 `FocusRoot()`）
- Modify: `app/src/main/java/com/example/finalwork/feature/profile/ProfileScreen.kt`（底部退出登录卡片 + 确认对话框）
- Modify: `app/src/main/java/com/example/finalwork/feature/profile/ProfileViewModel.kt`（构造参数增加 `sessionStore: SessionStore`，新增 `val session: StateFlow<Session?>` 与 `fun logout()`；工厂同步改）

**Interfaces:**
- Produces:
  - `@Composable fun FocusRoot()`：`rememberAppContainer()`；`val state by container.sessionStore.sessionState.collectAsStateWithLifecycle(initialValue = null)`；null → 空 Box；LoggedOut → `AuthScreen(container)`；LoggedIn → 现有 `FocusNavHost()`
  - `ProfileViewModel.session: StateFlow<Session?>`（`sessionState.map { (it as? SessionState.LoggedIn)?.session }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)`）
  - `fun ProfileViewModel.logout()`（`viewModelScope.launch { sessionStore.clear() }`）；ProfileScreen 从 `session` 显示当前用户名，并展示"退出登录"按钮

- [ ] **Step 1: 实现 FocusRoot 与 MainActivity 接线**

- [ ] **Step 2: 实现退出登录**

ProfileScreen 末尾加一张卡片：显示 `退出登录`，点击弹 `AlertDialog` 确认，确认后 `vm.logout()`；session 清空后 `FocusRoot` 自动切回登录页。

- [ ] **Step 3: 编译验证**

Run: `./gradlew :app:assembleDebug --console=plain`
Expected: `BUILD SUCCESSFUL`。

- [ ] **Step 4: 端到端手动验证（模拟器 + 本机后端）**

1. 启动后端（Task 5 的 jar 或 `./gradlew bootRun`）。
2. `adb install -r app/build/outputs/apk/debug/app-debug.apk`，启动应用。
3. 首次进入应显示登录页；注册 `demo_user/secret1` → 自动进入主界面。
4. 杀掉进程重开 → 直接进入主界面（登录态保留）。
5. "我的" → 退出登录 → 回到登录页；用同一账号登录成功。
6. 错误密码登录 → 行内提示"用户名或密码错误"。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/example/finalwork/core/nav/FocusRoot.kt app/src/main/java/com/example/finalwork/MainActivity.kt app/src/main/java/com/example/finalwork/feature/profile
git commit -m "feat(app): 登录门控与退出登录"
```

---

### Task 11: 业务数据按账号隔离（Room v2）

**Files:**
- Modify: `app/src/main/java/com/example/finalwork/core/data/entity/TaskEntity.kt`、`FocusRecordEntity.kt`、`TreeEntity.kt`
- Modify: `app/src/main/java/com/example/finalwork/core/data/db/AppDatabase.kt`（version 2 + `MIGRATION_1_2`）
- Modify: `app/src/main/java/com/example/finalwork/core/data/dao/TaskDao.kt`、`FocusRecordDao.kt`、`TreeDao.kt`
- Modify: `app/src/main/java/com/example/finalwork/core/data/repo/TaskRepository.kt`、`FocusRepository.kt`
- Modify: `app/src/main/java/com/example/finalwork/core/FocusPlanetApp.kt`（`AppContainer.claimLegacyData`）
- Modify: `app/src/main/java/com/example/finalwork/feature/task/TaskViewModel.kt`、`feature/timer/TimerViewModel.kt`、`feature/stats/StatsViewModel.kt`、`feature/profile/ProfileViewModel.kt`
- Modify: `app/src/main/java/com/example/finalwork/feature/task/TaskScreen.kt`、`feature/timer/TimerScreen.kt`、`feature/stats/StatsScreen.kt`、`feature/profile/ProfileScreen.kt`
- Modify: `app/src/main/java/com/example/finalwork/core/nav/FocusNavHost.kt`、`FocusRoot.kt`
- Test: `app/src/androidTest/java/com/example/finalwork/core/data/AccountDataIsolationTest.kt`

**Interfaces:**
- Produces:
  - 实体新增 `@ColumnInfo(defaultValue = "0") val ownerId: Long = 0L`（放在 `id` 之后；三张表一致）
  - `TaskDao.observeByDate(ownerId: Long, epochDay: Long)`、`observeAll(ownerId)`、`findById(ownerId, id)`、`claimLegacy(ownerId): Int`
  - `FocusRecordDao.observeAll(ownerId)`、`observeByDate(ownerId, epochDay)`、`observeBetween(ownerId, from, to)`、`observeCount(ownerId)`、`observeTotalMinutes(ownerId)`、`claimLegacy(ownerId): Int`
  - `TreeDao.observeAll(ownerId)`、`observeCount(ownerId)`、`observeTotalMinutes(ownerId)`、`claimLegacy(ownerId): Int`（claim SQL：`UPDATE <表> SET ownerId = :userId WHERE ownerId = 0`）
  - `TaskRepository.observeToday(userId, epochDay)`、`observeAll(userId)`、`add(userId, title, epochDay)`、`findById(userId, id)`、`claimLegacy(userId)`
  - `FocusRepository.observeRecords(userId)`、`observeTodayRecords(userId, epochDay)`、`observeRecordsBetween(userId, from, to)`、`observeTrees(userId)`、`observeTreeCount(userId)`、`observeTotalMinutes(userId)`、`recordFocus(userId, taskId, taskTitle, durationMinutes, startMillis, epochDay)`、`plantTree(userId, taskTitle, durationMinutes, epochDay)`、`claimLegacy(userId)`
  - `AppContainer.claimLegacyData(userId: Long)`：依次调用任务、记录、树的 `claimLegacy`
  - ViewModel 构造首参增加 `userId: Long`；工厂签名改为 `taskViewModelFactory(container, userId)`、`timerViewModelFactory(container, userId)`、`statsViewModelFactory(container, userId)`、`profileViewModelFactory(application, container, userId)`
  - 页面签名：`TaskScreen(userId, onStartTimer)`、`TimerScreen(userId, taskId)`、`StatsScreen(userId)`、`ProfileScreen(userId)`；`FocusNavHost(userId: Long, ...)` 向内传递
  - `FocusRoot`：LoggedIn 分支 `LaunchedEffect(session.userId) { container.claimLegacyData(session.userId) }`，并传 `FocusNavHost(userId = session.userId)`
  - `MIGRATION_1_2`：三条 `ALTER TABLE <表> ADD COLUMN ownerId INTEGER NOT NULL DEFAULT 0`；`Room.databaseBuilder(...).addMigrations(MIGRATION_1_2)`
- 约束：`@ColumnInfo(defaultValue = "0")` 必须与迁移 SQL 的 `DEFAULT 0` 一致，否则 Room 校验失败。

- [ ] **Step 1: 写失败测试**

`AccountDataIsolationTest` 用内存库（`Room.inMemoryDatabaseBuilder(...).allowMainThreadQueries().build()`），三个用例：
- `taskQueriesAreScopedToOwner`：插入 `ownerId=1` 与 `ownerId=2` 的两条同日期任务，断言 `observeByDate(1,100)` 只含 1 的标题、`observeAll(2)` 只含 2 的标题。
- `focusAndTreeQueriesAreScopedToOwner`：两个 owner 各插入记录与树，断言 `observeTotalMinutes(1)==10`、`observeTotalMinutes(2)==20`、`observeCount(1)==1`、`treeDao.observeCount(2)==1`。
- `claimLegacyAssignsUnownedRowsToFirstUser`：插入 `ownerId` 缺省（0）的任务/记录/树，调用三个 `claimLegacy(7)` 后，断言 7 能查到这些数据、累计分钟与树数为对应值。

- [ ] **Step 2: 运行确认失败**

Run: `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.finalwork.core.data.AccountDataIsolationTest --console=plain`
Expected: FAIL（`ownerId` 与带 userId 的 DAO 方法尚未定义，编译失败）。

- [ ] **Step 3: 实体、迁移与 DAO**

三实体加 `ownerId`；`AppDatabase` 升到 2 并加 `MIGRATION_1_2` 与 `.addMigrations(...)`；DAO 查询全部带 `ownerId = :ownerId`，并加 `claimLegacy`。

- [ ] **Step 4: 运行确认通过**

Run: 同 Step 2。
Expected: `BUILD SUCCESSFUL`，3 个用例通过（模拟器需在线：`adb devices` 有设备）。

- [ ] **Step 5: 仓库与 ViewModel/页面接线**

按 Interfaces 改 `TaskRepository`/`FocusRepository`、四个 ViewModel 与工厂、四个页面、`FocusNavHost`、`FocusRoot`、`AppContainer`。`TaskViewModel` 的 `add` 与 `TimerViewModel` 的 `recordFocus/plantTree` 一律传 `userId`；`ProfileViewModel` 的统计合并改用 `userId` 版查询。

- [ ] **Step 6: 编译验证**

Run: `./gradlew :app:assembleDebug --console=plain`
Expected: `BUILD SUCCESSFUL`。

- [ ] **Step 7: 双账号与迁移手动验证**

1. `./gradlew :app:installDebug`（保留旧数据库）。
2. 登录账号 A（若是升级后首次登录，旧任务/统计应被认领并可见）；新建任务"A 的任务"。
3. 退出登录，注册并登录账号 B：任务列表为空、统计为 0；新建"B 的任务"。
4. 退出并重新登录 A：只看到"A 的任务"，看不到"B 的任务"；B 的记录不进入 A 的统计。
5. 若升级前有旧数据，确认迁移后仍在（归 A）。

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java app/src/androidTest
git commit -m "feat(app): 业务数据按账号隔离"
```

---

## 后续计划

任务页细化（Room v3：备注/优先级/预计时长）与全局美化另立计划：`docs/superpowers/plans/2026-12-04-task-ui-and-theme.md`（本计划完成后编写）。

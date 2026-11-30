# finalwork：账号 Web 服务 + 任务页细化 + 全局美化 设计文档

- 日期：2026-12-03
- 状态：待批准
- 范围：Android 应用（finalwork）+ 新增 Spring Boot 后端（server/）

## 1. 意图与原因

给"专注星球"增加账号体系：用户注册/登录后才能进入主界面，账号数据由自有 Web 服务持久化。同时细化任务页交互，并统一全应用配色与层次，提升最终验收时的完成度。

## 2. 目标

1. 新增独立 Spring Boot Web 服务，提供注册、登录、查询当前账号三个接口，账号落库（H2 文件库），密码 BCrypt 加盐。
2. Android 端新增登录/注册页，未登录不能进入主界面；登录态（token + 用户信息）存 DataStore；"我的"页提供退出登录。
3. 任务页细化：备注、优先级、预计时长；按 全部/未完成/已完成 筛选；完成进度；编辑与删除确认；空态区分。
4. 全局样式统一：一套协调的绿色系配色、统一的圆角/间距/卡片层次、深色模式可读，登录页与主界面风格一致。
5. 业务数据按账号隔离：任务、专注记录、树增加 `ownerId`，查询按当前登录账号过滤；升级前的旧数据（`ownerId=0`）由该设备上首个登录的账号认领。

## 3. 非目标（本次不做）

- 不做找回密码、邮箱/手机验证、第三方登录、头像上传。
- 不做专注记录/任务数据的服务端同步——本次只持久化"账号"，业务数据仍存本地 Room；账号间隔离在本地通过 `ownerId` 实现，不上传服务端。
- 不做 HTTPS、公网部署、多环境配置；仅本地演示（后端跑在电脑上，模拟器通过 `10.0.2.2:8080` 访问）。
- 不引入 MySQL/Docker；不改动现有成员负责的模块职责划分。

## 4. 约束

- 环境：JDK 21；Spring Boot 4.2.0 + Gradle 9.5.1（与本机实验七工程一致，均已缓存）；构建走阿里云 Maven 镜像。
- 数据库：H2 文件模式，避免安装 MySQL。
- Android：minSdk 24、compileSdk 37.1；已有 Volley + Gson、Room、DataStore；`network_security_config.xml` 已允许明文 HTTP，需要为 `10.0.2.2` 追加放行。
- Room 实体加字段必须写迁移（version 1 → 2），不能用破坏性重建，保护现有用户数据。

## 5. 方案对比与选择

- **方案 A（已选）：Spring Boot 4.2 + H2 文件库 + JWT**
  - 零额外安装，一条命令启动；账号数据落 `server/data/`；与现有 Java/Spring 技术栈一致。
  - 代价：H2 不是 MySQL；若答辩硬性要求 MySQL 需另换数据源（接口层不变，只改配置与驱动）。
- **方案 B：Spring Boot + Docker 中的 MySQL 8**
  - 更"正式"，但需启动 Docker、拉镜像，环节多、失败面大，本机 Docker 服务当前未运行。
- **方案 C：复用实验七工程**
  - 省搭建，但后端与项目分离，验收演示不整体，不推荐。

## 6. 后端设计（server/）

### 6.1 工程

- 独立 Gradle 工程，放在仓库 `server/`，不加入 Android 构建。
- 技术：Spring Boot 4.2.0、Java 21、`spring-boot-starter-web`、`spring-boot-starter-validation`、`spring-boot-starter-data-jpa`、`com.h2database:h2`、`spring-security-crypto`（仅 BCrypt，不引入完整 Security 过滤链）、`jjwt` 0.12.x。
- 启动：`cd server && ./gradlew bootRun`，端口 8080。

### 6.2 数据模型

`accounts` 表（JPA 实体 `Account`）：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | Long 自增主键 | |
| username | String，唯一索引 | 3–20 位，字母/数字/下划线 |
| password_hash | String | BCrypt |
| nickname | String | 默认为 username |
| created_at | Instant | 注册时间 |

### 6.3 接口

| 方法 | 路径 | 请求 | 成功响应 |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | `{username, password, nickname?}` | 201 `{token, user:{id,username,nickname}}` |
| POST | `/api/auth/login` | `{username, password}` | 200 同上 |
| GET | `/api/auth/me` | Header `Authorization: Bearer <token>` | 200 `{id,username,nickname,createdAt}` |

- 失败统一：HTTP 状态 + `{code, message}`；如用户名已存在 409、密码错误 401、参数不合法 400、token 无效 401。
- JWT：HS256，7 天过期，密钥在 `application.yml`（开发默认值，允许环境变量覆盖）。
- 参数校验：username 3–20 且 `^[A-Za-z0-9_]+$`；password ≥ 6 位；nickname ≤ 20。

### 6.4 代码结构

```
server/src/main/java/com/example/finalwork/server/
  ServerApplication.kt
  auth/ (AuthController, AuthService, JwtService, dto/)
  account/ (Account, AccountRepository)
  common/ (ApiException, GlobalExceptionHandler)
server/src/main/resources/application.yml
server/src/test/... (AuthServiceTest / AuthControllerTest)
```

### 6.5 H2 配置

- `jdbc:h2:file:./data/focusdb;DB_CLOSE_ON_EXIT=FALSE`
- `spring.jpa.hibernate.ddl-auto=update`
- 控制台（开发用）：`/h2-console` 开启。

## 7. Android 端设计

### 7.1 网络层

- `core/network/ApiClient`：Volley 单例 RequestQueue + Gson。
- `core/network/AuthApi`：`register`、`login`、`me`；JSON body；回调用 sealed `ApiResult<T>`（成功/业务错误/网络错误）。
- Base URL 通过 `BuildConfig.API_BASE_URL` 注入，默认 `http://10.0.2.2:8080/`（模拟器），真机演示时可改为电脑局域网 IP。

### 7.2 会话与路由

- `core/data/auth/SessionStore`：DataStore（独立文件 `auth_session`），字段 token、userId、username、nickname；暴露 `sessionFlow`。
- 根路由改造：`FocusNavHost` 外层观察登录态——无 token 显示 `AuthScreen`，有 token 显示现有底部导航 Scaffold。
- 退出登录：ProfileScreen 底部新增"退出登录"项 + 确认对话框；清除 SessionStore 后自动回到登录页。
- 退出登录不清空本地业务数据；任务/记录/树按 `ownerId` 区分账号，账号 B 不会看到账号 A 的数据。

### 7.3 登录/注册页

- 单页面 `AuthScreen`，顶部 登录 / 注册 两个 Tab，同一套表单风格。
- 字段：用户名、密码、确认密码（注册）、昵称（注册，可选）。
- 状态：提交中禁用按钮并显示进度；错误以行内文案展示（如"用户名或密码错误""两次密码不一致"）。
- 校验前置在客户端做一遍，服务端仍校验。

### 7.4 受影响文件

- 新增：`feature/auth/AuthScreen.kt`、`AuthViewModel.kt`、`core/network/*`、`core/data/auth/SessionStore.kt`。
- 修改：`FocusNavHost.kt`（根路由）、`ProfileScreen.kt`（退出登录）、`FocusPlanetApp.kt` / `AppContainer`（注入 SessionStore）、`AndroidManifest.xml` / `network_security_config.xml`（放行 10.0.2.2）、`app/build.gradle.kts`（BuildConfig 字段）。

## 8. 任务页细化

### 8.1 数据

账号隔离先占用 Room v2：`TaskEntity`/`FocusRecordEntity`/`TreeEntity` 增加 `@ColumnInfo(defaultValue = "0") val ownerId: Long = 0L`，`MIGRATION_1_2` 用 `ALTER TABLE ... ADD COLUMN ownerId INTEGER NOT NULL DEFAULT 0`；所有查询带 `ownerId = :userId`。旧数据（`ownerId=0`）在该设备上首次登录成功后归该账号。

任务页新增字段（Room v3 + `MIGRATION_2_3`，在下一份计划中实现）：

- `note: String = ""`
- `priority: Int = 0`（0 低、1 普通、2 高）
- `estimateMinutes: Int = 0`（0 表示未设置）

### 8.2 交互

- 顶部：标题 + "已完成 2/5" + 细进度条。
- 筛选条：全部 / 未完成 / 已完成（FilterChip）。
- 任务卡片：左侧优先级色条，标题（完成后删除线置灰），备注单行预览，预计时长小标签；右侧开始按钮 + "更多"菜单（编辑、删除）。
- 添加/编辑对话框：标题、备注、优先级三选一、预计时长（数字）。
- 删除：二次确认对话框。
- 空态：按当前筛选给出不同文案与图标。

### 8.3 受影响文件

- `TaskEntity.kt`、`AppDatabase.kt`（版本 + 迁移）、`TaskDao.kt`（无需大改）、`TaskRepository.kt`（新增 update 全字段）、`TaskViewModel.kt`、`TaskScreen.kt`、`TaskRow.kt`。

## 9. 视觉统一（颜色协调、有层次）

- 调色板：以现有森林绿为主色，补全 Material 3 角色（primary/secondary/tertiary、surfaceContainer 系列、outline、error）；新增一组中性绿灰用于背景与分隔，避免纯白/纯黑直撞。
- 层次：页面背景用低饱和底色；卡片使用 `surfaceContainerLow` + 20dp 圆角 + 1dp 细边框或极轻阴影；重要数字用 primary，次要说明用 onSurfaceVariant。
- 统一间距令牌：页面 16dp、卡片内 16dp、卡片间 12dp、元素间 8dp。
- 顶部栏：统一为透明/同底色 + 大标题，去掉各页的花色差异。
- 底部导航：选中态用 primaryContainer 药丸 + 图标/文字同步着色。
- 计时页：进度环保持绿→橙渐变，但色值从统一调色板取值；按钮/时长芯片圆角与任务页一致。
- 登录页：柔和渐变背景 + 品牌标题 + 圆角卡片，与主界面同一套色。
- 深色模式：补全 darkColorScheme 的 surface/onSurface/outline 等，校验对比度。
- 覆盖范围：计时、任务、记录、天气、我的、登录注册六个界面统一。

## 10. 验证方式

- 后端：单元/接口测试覆盖注册成功、重复用户名、登录成功、密码错误、无 token 访问 /me。
- Android：`./gradlew :app:assembleDebug` 通过；模拟器安装运行，走通"注册 → 登录 → 各页面 → 退出登录"。
- Room 迁移：用旧版数据库升级后任务不丢失，且旧数据归属首个登录账号（手动验证）。
- 账号隔离：账号 A 建任务/产生记录 → 退出 → 账号 B 登录看到空数据 → 再登录 A 数据仍在（模拟器手动验证）；DAO 层用内存库测试过滤与认领。
- 截图对照：改动前后各页面截图检查配色与层次。

## 11. 实施顺序

1. `server/` 后端工程 + 接口 + 测试
2. Android 网络层、SessionStore、登录/注册页、根路由改造、退出登录
3. 业务数据按账号隔离（Room v2 + ownerId + 查询过滤 + 旧数据认领）
4. 任务页数据与 UI 细化（Room v3 迁移）
5. 全局主题与各页面样式统一
6. 整体联调与回归（截图验收）

## 12. 留给实施者的决定

- JWT 具体过期时长（默认 7 天）。
- 错误文案措辞与 API 错误码细节。
- 卡片阴影 vs 细边框的取舍（以真机/模拟器截图效果为准）。
- 后端是否补充 `/h2-console` 生产开关（默认仅开发开启）。
- 业务数据按账号隔离（用户 2026-12-04 决定）：`ownerId` 存本地，旧数据由首个登录账号认领；退出登录不删数据。
- 登录态不在启动时调 `/me` 校验，避免后端未启动时把有效会话弹回登录页；`/me` 仍供服务端与后续调用使用。
- 任务筛选"全部"仍限今日任务，不跨日期。

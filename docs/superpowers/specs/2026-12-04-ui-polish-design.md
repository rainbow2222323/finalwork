# 页面美化设计（清爽简洁 · 有设计感）

**日期：** 2026-12-04
**状态：** 待用户确认

## 1. 意图与原因

当前 App 的界面是 Material 3 默认外观加少量覆盖色：主题只定义了 10 来个颜色位，其余颜色位（卡片、导航栏、表面容器等）全部落回 Material 默认紫色系，导致浅绿标题栏配淡紫卡片、淡紫导航栏配橙色选中胶囊，视觉上不协调、缺少层次。

用户希望：**清爽简洁，交互按钮和页面有设计感**；沿用之前定下的「颜色统一协调，有层次感」。方案选型为 A（定制设计系统 + 轻量重排），而非品牌化渐变风（B）或极简列表风（C）。

## 2. 目标

- 一套完整、协调的绿白配色体系，覆盖全部 Material 3 颜色位，浅色/深色双主题都成立。
- 每个页面统一使用同一套「背景—卡片—标题栏—按钮」语言，形成清楚的层次：背景最浅、卡片纯白、选中/强调为淡绿、主操作为深绿。
- 交互控件（按钮、FAB、导航、输入框、标签）有明确的形态规则：主/次/危险三级、统一圆角与高度、可预期的按压反馈。
- 登录页与计时页各有一处「设计感锚点」（顶部渐变、渐变圆环），其余页面保持克制。

## 3. 非目标（本次不做）

- 不改任何业务逻辑、导航结构、数据层、账号逻辑。
- 不做任务细化（备注/优先级/预计时长）——属于后续独立计划。
- 不引入自定义字体、图标包或新依赖；只使用现有 Material Icons 与 Compose。
- 不做启动页动画、转场动画或插画资源。
- 不改文案（除个别空态提示外）。

## 4. 反目标（即便“好看”也不接受）

- 大面积高饱和渐变、多彩撞色：违背「清爽」。
- 深色主题下对比度不足、卡片与背景分不清。
- 为了视觉效果引入动画或自定义绘制导致卡顿。
- 改动后浅色/深色只维护一套，另一套坏掉。

## 5. 约束

- Compose Material 3，现有 Kotlin/AGP 版本不变。
- 文本对比度满足 WCAG AA（正文 ≥ 4.5:1；大标题 ≥ 3:1）。
- 可点击区域 ≥ 48dp。
- 现有自动化测试（AuthViewModelTest、AccountDataIsolationTest 等）不得因样式改动而修改或失效。
- 所有页面改动只涉及样式参数与布局排列，不触碰 ViewModel/Repository 行为。

## 6. 方案对比（已选 A）

| 方案 | 描述 | 取舍 |
|------|------|------|
| **A. 定制设计系统 + 轻量重排（已选）** | 补全配色、形状、组件样式，逐页应用；两处设计感锚点 | 改动集中、风险低、见效快；风格克制 |
| B. 品牌化渐变风 | 渐变、插画式树/星球元素、仪式感动画 | 更炫但工作量大，课程演示性价比低 |
| C. 极简列表风 | 无卡片、细分割线、纯排版层级 | 干净但设计感弱，需重构列表结构 |

## 7. 设计系统

### 7.1 颜色（浅色）

| 角色 | 值 | 用途 |
|------|-----|------|
| primary | `#2E7D32` | 主按钮、强调、进度、选中图标 |
| onPrimary | `#FFFFFF` | 主色上的文字/图标 |
| primaryContainer | `#CDEBD3` | 淡绿强调底、选中胶囊、渐变起点 |
| onPrimaryContainer | `#0F2D16` | 淡绿底上的文字 |
| secondary | `#526B55` | 次级强调（少量使用） |
| secondaryContainer | `#D9E8DA` | 导航选中指示、标签选中底 |
| onSecondaryContainer | `#1A2C1D` | 其上文字 |
| tertiary | `#B0732C` | 点缀（连续打卡、圆环渐变末端） |
| tertiaryContainer | `#F6E3C8` | 点缀底 |
| background | `#F7F9F5` | 全局页面背景（近白暖灰绿） |
| surface | `#FFFFFF` | 卡片、标题栏、导航栏 |
| onSurface | `#1A211B` | 主正文 |
| surfaceVariant | `#EDF2EA` | 输入框底、次级容器 |
| onSurfaceVariant | `#4A564B` | 次正文、辅助文字 |
| outline | `#C8D4C7` | 输入框描边 |
| outlineVariant | `#E2EAE0` | 卡片描边、分割线 |
| surfaceContainerLowest/Low/Container/High/Highest | `#FFFFFF` / `#FBFDF9` / `#F3F7F1` / `#EEF3EC` / `#E8EFE5` | M3 各容器层级，避免回退默认紫 |
| error | `#B3261E` | 错误、删除、退出登录 |

### 7.2 颜色（深色）

| 角色 | 值 |
|------|-----|
| primary | `#9CD6A4` |
| onPrimary | `#0A3612` |
| primaryContainer | `#1F4D26` |
| onPrimaryContainer | `#C9EDCE` |
| secondary | `#B9CDB9` |
| secondaryContainer | `#37493A` |
| onSecondaryContainer | `#D5E8D5` |
| tertiary | `#E0BE8E` |
| tertiaryContainer | `#5A4426` |
| background | `#101510` |
| surface | `#161C16` |
| onSurface | `#E2E9E2` |
| surfaceVariant | `#2A332A` |
| onSurfaceVariant | `#B9C6B9` |
| outline | `#556456` |
| outlineVariant | `#3A453B` |
| surfaceContainerLowest/Low/Container/High/Highest | `#0B0F0B` / `#141A14` / `#1A211A` / `#202820` / `#263026` |

热力图色阶沿用现有绿色五级，仅保证与 primary 同一色相家族（Hue ≈ 120°）。

### 7.3 形状与间距

- 形状：extraSmall 6dp、small 10dp、medium 16dp、large 20dp、extraLarge 28dp。
- 页面内边距 20dp；卡片内边距 20dp（列表项 16dp）；卡片间距 12–16dp。
- 按钮高度 52dp（主/次），圆角 extraLarge（28dp，胶囊感）；小号文字按钮除外。

### 7.4 字体

沿用现有 FocusTypography，补充 `headlineSmall`（24sp Bold）、`titleMedium`（16sp SemiBold）、`bodyMedium`（14sp）、`labelMedium`（12sp Medium），页面标题统一用 `titleLarge`（20sp SemiBold）。

## 8. 组件规则

| 组件 | 规则 |
|------|------|
| 顶部标题栏 | 背景 = background，无阴影；标题 `titleLarge` 加粗，颜色 onBackground；不再使用整块绿色/淡紫底 |
| 底部导航 | 背景 surface，tonalElevation 0；选中指示 = secondaryContainer 胶囊，图标/文字 onSecondaryContainer；未选中 onSurfaceVariant；图标 24dp，文字 labelMedium |
| 卡片 | `Card`：containerColor surface，elevation 1dp，圆角 large；列表类用 `OutlinedCard`：1dp outlineVariant 描边、elevation 0 |
| 主按钮 | `Button`：primary 填充、白字、高 52dp、圆角 28dp、全宽（页面主操作） |
| 次按钮 | `FilledTonalButton`：secondaryContainer 底、onSecondaryContainer 字 |
| 危险操作 | 文字按钮 error 色；对话框确认按钮同样用 error 文字 |
| FAB | primary 底、onPrimary 图标、圆角 large（20dp） |
| 输入框 | `OutlinedTextField`：默认 outline 描边，聚焦 primary；背景透明 |
| Chips | `FilterChip`：选中 secondaryContainer 底 + onSecondaryContainer 字；未选中 surface + outlineVariant 描边 |
| 对话框 | surface 底、圆角 extraLarge；标题 titleMedium；操作按钮按主/次/危险规则 |
| 头像 | 圆形 primaryContainer 底，居中 onPrimaryContainer 首字（用户名首字符大写） |

## 9. 逐页要点

**登录/注册页**
- 页面顶部约 200dp 淡绿→背景渐变（primaryContainer → background）作为标题区背景。
- 「专注星球」用 headlineMedium 加粗 + onPrimaryContainer 色；副标题 bodyMedium onSurfaceVariant。
- 表单放入白色卡片（圆角 28dp、内边距 20dp、elevation 1dp），Tab（登录/注册）用 PrimaryTabRow，选中指示 primary。
- 登录/注册按钮全宽 52dp；错误提示 error 色小字。

**计时页（首页）**
- 标题「专注星球 · 计时」白底。
- 任务选择行改为横向 chips；未选任务显示「自由专注」。
- 圆环：底弧 outlineVariant，进度弧主色→tertiary 线性渐变，线宽 14dp；圆环中心显示剩余时间（headlineMedium 等宽数字感由字号体现）。
- 时长预设 chips 统一；开始按钮全宽 52dp；暂停/放弃并排，暂停主按钮、放弃文字按钮。

**任务页**
- 任务项用 OutlinedCard 列表：左侧 Checkbox（M3 默认形状，选中 primary），标题 bodyLarge；完成态删除线 + onSurfaceVariant；右侧播放（primary 图标）与删除（onSurfaceVariant，点击仍走原有逻辑）。
- 空态居中：淡绿圆底图标 + 「今天还没有任务」+ 次文字提示。
- FAB 按组件规则；新增任务对话框按对话框规则。

**记录页**
- 两张卡片（本周柱状图、12 周热力图）用 Card 规则；柱状图柱体 primary、底轨 surfaceVariant；热力图色阶沿用绿色五级；最佳一天文案 primary 色。

**我的页**
- 账号卡：头像 + 用户名 + 昵称，退出登录为 error 文字按钮。
- 目标卡、提醒卡、统计卡统一 Card 规则；目标进度条 primary；开关用默认样式。

**天气页 / 城市列表 / 天气详情**
- 仅应用标题栏、卡片、按钮、列表项的统一规则；不改变天气数据逻辑与布局结构。

## 10. 交互与状态

- 按钮禁用态使用 Material 默认低透明度，不影响布局尺寸。
- 加载中：按钮内 CircularProgressIndicator（20dp，strokeWidth 2dp），保持按钮高度。
- 按压反馈：使用默认 ripple/indication，不额外添加自定义动画。
- 对话框、FAB、导航行为不变。

## 11. 验收标准

1. 五个底部标签页 + 登录页 + 城市列表 + 天气详情全部使用新设计系统，无残留默认紫色（M3 默认 surface 容器色）。
2. 浅色与深色主题下，页面均使用同一套层级规则，文字对比度达到 AA。
3. 所有既有测试保持通过（`./gradlew :app:testDebugUnitTest`、`./testDebugAndroidTest` 不因样式改动而变更）。
4. 模拟器上逐页截图核对：背景/卡片/标题栏层次清楚，按钮形态一致。
5. 不改动任何 ViewModel/Repository/网络层代码。

## 12. 留给实现者的决定

- 设计 token 的具体命名（如 `FocusColors` 对象或直接写进 `lightColorScheme`）。
- 是否抽取公共组件（`SectionCard`、`ScreenTopBar`）以避免重复；倾向抽取 2–3 个最小公共件。
- 深色主题下渐变与热力图的细微校准。
- 城市列表/天气详情现有配色细节的具体对齐方式。

## 13. 文件影响面（预估）

- `core/ui/theme/Color.kt`（token 重写）
- `core/ui/theme/Theme.kt`（完整 light/dark scheme + shapes）
- `core/ui/theme/Type.kt`（补充字号位）
- `core/ui/theme/` 新增公共组件（可选）
- `feature/auth/AuthScreen.kt`
- `feature/timer/TimerScreen.kt`（含 TimerRing 绘制）
- `feature/task/TaskScreen.kt`
- `feature/stats/StatsScreen.kt`
- `feature/profile/ProfileScreen.kt`
- `feature/weather/*Screen.kt`
- `core/nav/FocusNavHost.kt`（导航栏样式）

# Android 客户端架构

本文说明 Android 客户端的模块边界、数据流和关键约束。功能清单、构建步骤和发布流程见 [`../README.md`](../README.md)，跨端接口约定见后端仓库的 [`docs/api-conventions.md`](https://github.com/GdeiAssistant/GdeiAssistant/blob/master/docs/api-conventions.md)。

## 1. 上下文

```mermaid
flowchart LR
    UI[Jetpack Compose] --> VM[ViewModel]
    VM --> Repo[Repository]
    Repo --> Remote[Retrofit / OkHttp]
    Repo --> Mock[本地 Mock 数据源]
    Repo --> Store[DataStore / EncryptedSharedPreferences]
    Remote --> API[GdeiAssistant API]
```

客户端不直接访问学校系统，也不持有服务端密钥。所有校园数据、登录态和业务写操作都经由后端 API。

## 2. 模块结构

```text
app/src/main/java/cn/gdeiassistant/
├── ui/          Compose 页面、组件、导航、主题
├── data/        Repository、数据源切换、Mapper
├── model/       领域模型与 DTO
├── network/     Retrofit、OkHttp、拦截器、Mock 路由、契约
├── scheduleimport/ 端上课表导入引擎与本地课表存储（见 [`schedule-import.md`](schedule-import.md)）
├── di/          Hilt 模块
├── event/       应用内事件
└── util/        工具函数
```

新增业务按 `ui/<feature>` + `data` + `model` 分层放置，不要把网络调用直接写进 Composable。

## 3. 分层与数据流

1. Compose 页面只消费 ViewModel 暴露的 UI state。
2. ViewModel 调用 Repository，不直接持有 Retrofit service。
3. Repository 根据当前数据源选择 remote 或 mock，并把 DTO 转成领域模型。
4. 网络错误在拦截器或 Repository 层归一化，UI 按稳定错误码分支，不解析文案。

社交实时通道使用 WebSocket，认证、重连和登出清理由 `SocialRealtimeManager` 负责；服务端契约见 [`social-messaging.md`](https://github.com/GdeiAssistant/GdeiAssistant/blob/master/docs/social-messaging.md)。

## 4. 数据源与登录态

- 默认 `DEFAULT_MOCK_MODE_ENABLED=false`，即连接真实后端。
- 只有 Debug 构建能在登录页和设置页切换 mock；Release 构建被 `SettingsRepository.canUseDemoMode()` 和 `canChangeNetworkEnvironment()` 锁定为 `remote` + `prod`。
- `SessionManager` 管理当前用户、Token 和 Cookie 会话；`TokenUtils` 使用 `EncryptedSharedPreferences` 存储 Token；`AuthInterceptor` 注入鉴权头；`ResponseInterceptor` 统一处理错误和 401。
- mock 数据只用于界面联调和回归验证，不是真实校园业务数据。

## 5. 导航

底部三个 Tab：首页、消息、我的。业务页面按域组织为 `service`、`community`、`information`、`account` 四张导航图，子页面在各自导航图内跳转，避免跨域直接依赖。

起始页由 `ui/MainActivity.kt` 和 `ui/scheduleimport/ImportPresentation.kt` 的 `startRoute` 决定，顺序是：有账号会话进首页；否则有可读的本地课表进本地模式（`local_home`）；否则进登录页。本地模式与导入页在 `ui/scheduleimport/` 的 `localModeGraph` 中，不属于上述四张导航图。

## 5.1 课表与端上导入

- 账号课表在 `ui/schedule/`，数据来自后端 `GET /api/schedule`。服务端返回 `week: 0` 表示校历未知、列表是整学期课程，客户端把它作为「全部周」选项（`ui/schedule/presentation/ScheduleWeeks.kt`，状态在 `ScheduleViewModel`）；此时没有日期和「今天」高亮。
- 同一天同一节次有多门课时，只在网格里画第一门，其余列在网格下方（`scheduleGridLayout` 的 `stacked`）。
- 学校不在后端支持范围内的用户可在登录页进入本地模式：在专用 WebView 中运行经固定提交校验的适配脚本导入课表，保存在应用私有存储，不上传。信任模型、校验、镜像、HTTP 策略和固定清单的更新方法见 [`schedule-import.md`](schedule-import.md)。

## 6. 契约

- `network/RemoteContract.kt` 固定路径、字段和错误码约定。
- `app/src/test/.../data/*ContractTest.kt` 校验 Repository 与后端契约一致。
- 后端字段变更时，先更新 `docs/openapi.yaml`，再更新 DTO、Mapper 和契约测试。
- 设计令牌由后端 `design/tokens.json` 生成 `GeneratedDesignTokens.kt`，不要手改生成产物。

## 7. 构建与发布

- 本地检查：`./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`，以及 `python3 scripts/check_locale_resources.py`。
- Release 通过 `android-release.yml` 手动触发，先跑 lint 和单元测试，再执行 `assembleRelease` / `bundleRelease`。
- 签名材料只放在仓库 secret 或 `android-production` environment，不进入源码。

## 8. 已知约束

- 单元测试用 `app/src/test/.../MainDispatcherRule.kt` 安装测试 Main 调度器，ViewModel 辅助见 `ui/ViewModelTestSupport.kt`；测试里不用墙钟等待（`delay`、`Thread.sleep`）。
- 新增功能放进独立的 `ui/<feature>` 包；超过 600 行的文件不能再增长，由 CI 检查。
- 网络层同时维护 Retrofit 与 Mock 路由，新增接口必须两条路径都能工作。
- Release 构建禁止切换环境或 mock，避免测试配置进入正式包。

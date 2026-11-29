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
- 只有 Debug 构建能在关于页切换 mock；Release 构建被 `SettingsRepository.canUseDemoMode()` 和 `canChangeNetworkEnvironment()` 锁定为 `remote` + `prod`。
- `SessionManager` 管理当前用户、Token 和 Cookie 会话；`TokenUtils` 使用 `EncryptedSharedPreferences` 存储 Token；`AuthInterceptor` 注入鉴权头；`ResponseInterceptor` 统一处理错误和 401。
- mock 数据只用于界面联调和回归验证，不是真实校园业务数据。

## 5. 导航

底部三个 Tab：首页、消息、我的。业务页面按域组织为 `service`、`community`、`information`、`account` 四张导航图，子页面在各自导航图内跳转，避免跨域直接依赖。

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

- 页面和 ViewModel 体量较大，新增功能优先拆分到独立 feature 包。
- 网络层同时维护 Retrofit 与 Mock 路由，新增接口必须两条路径都能工作。
- Release 构建禁止切换环境或 mock，避免测试配置进入正式包。

# EGUI — Elegant Geek UI

> Miuix 的固定上游硬分叉分支：在 Miuix 基线上只增加两处 EGUI 自有能力——`EgPopupDeck` 牌堆与固定主题色（默认绿 `#36D167`，无默认系统壁纸取色）。

EGUI 是 [Miuix](https://github.com/compose-miuix-ui/miuix)（Apache-2.0）的 fork 分支，上游始终固定为 Miuix；Miuix 源码保留原包名与许可声明。在此基础上 EGUI 目前只增加两处自有能力：
- **PopupDeck 牌堆**：唯一 Maven artifact `com.elegantgeek.egui:egui:0.6.8`，以 `Eg*` 公共 API 提供牌堆与手势原语；
- **固定主题色**：默认绿色 `#36D167`，可在绿 / 蓝 / 紫 / 黄 / 橙 / 粉 / 青 7 套预设色间切换，默认/系统壁纸动态取色已移除；亮 / 暗 / 跟随系统仍走 MiuixTheme。

本仓库同时保留 Miuix 源码以及一个只通过 SDK 公共 API 组装的 Demo / Showcase 验证壳。

## 功能

- **单模块 EGUI SDK**：模块 `:egui`，artifact `com.elegantgeek.egui:egui:0.6.8`，包名 `com.elegantgeek.egui.ext`，公共 API 前缀 `Eg*`；组件按需 import，不拆分 egui-core / egui-popupdeck 等多模块。
- **固定主题色**：默认绿 `#36D167`，7 套预设色（绿 / 蓝 / 紫 / 黄 / 橙 / 粉 / 青），无 Default / 系统壁纸动态取色；亮 / 暗 / 跟随系统用 `ThemeController` + `MiuixTheme` 派生。
- **弹出式卡片牌堆（`EgPopupDeck`）**：多张叠放、卡片弹入/沉底/浮回、顶部横条上拉展开为完整全屏页（无横条、无收起按钮，返回键退出放大）、点空白直接收起回宿主正常页、再次「新加」重新展开、关闭手势。 牌堆显示期间与底部导航栏同层：紧凑布局的普通 / 悬浮 / 玻璃底部导航栏仍显示在牌堆遮罩之上并可点击切页。
- **牌堆横滑切卡（0.6.2 打磨 + 0.6.3 复审修复 + 0.6.4 左滑拉回）**：previous-from-stack 后卡从深度姿态连续抬升回顶卡（smoothstep 先稳后升、目标卡终点精确归中、整卡压暗连续变化）；顶卡跟手横移避让，后台视差只作用于非目标卡；forward / closed-restore 连续进入；`VelocityTracker` 读取速度并投影到切卡方向后喂给速度感知 spring 提交/回弹；松手首帧保持行程不闪回；同一手势反向越过起点会切换方向并重新认领目标。0.6.3 修复：横条横向滑动先触发展开回弹再转横滑时取消展开动画防两层并发、恢复 / 扶正顶卡改 0ms 吸附并保留深度动画状态避免沉底跳变与半透明淡回、边缘提交后 `snapTo(0)` 仅在代次未变时执行。 0.6.4 修复：左滑 forward 恢复卡改为与离场顶卡共用同一线性进度 p 的 1:1 纯横向拉回（去掉 easeOut 抢跑、0.86→1 缩放、淡入、下沉 6% 与旋转），恢复预览移入牌堆内层 zIndex 99（高于普通后卡、低于当前顶卡）；牌堆显示期间底部导航栏与牌堆同层显示并可点击。 0.6.5 修复：左滑 / 右滑恢复（HISTORY_RESTORE）改为「节距 = 实际卡宽」的无缝整页滑动——顶卡与恢复卡共用同一线性进度 p 与同一实测卡宽 C，`historyTopX = dir · (W − m) · p`、`historyX(p, dir, W, C)` 前 6% 收口后两卡边缘严格贴合（0 空隙），`p ≥ C / exitDist` 恢复卡居中、顶卡独自滑出；顶卡在此期间纯平移（不缩放 / 不旋转 / 不下沉），目标手势期间普通后卡整卡 `alpha = 0`（不销毁节点），提交时先原子清零手势字段再无挂起点切换状态，消除夹缝露后卡 / 提交期露边条带 / 提交后残留视差帧。 0.6.6 修复：历史恢复（HISTORY_RESTORE）改为覆盖语义——当前顶卡 B 全程原地不动（`edgeX/Y=0`、`scale=1`、`rotation=0`），恢复卡（如前卡之后的 C）按 `historyX(p, dir, W, C) = −dir · exitDist · (1 − p)` 从手势反方向屏外 1:1 线性滑入并叠在顶卡之上（预览层 `LayerEdgePreview=140` > `LayerTop=100`），`p=1` 精确居中与顶卡重合、提交后无缝接管，取消时滑回屏外；`STACK_PREVIOUS` 右滑抬升保持一行不改。同一版本 `EgPopupDeckState` 新增可观察 `isExpansionActive`（拖动展开 / 松手展开 / 展开态保持 / 收起回牌堆全程 true），Demo 同层导航栏条件加 `!egPopupDeck.isExpansionActive`，展开成完整窗口后不再压住卡片按钮。 0.6.7 修复：① 边缘切卡提交改为「待提交事务」——松手提交即同步登记 `EgEdgeCommitLedger`（+1 右滑 / -1 左滑），提交弹簧到位凭 token 一次性落账；新指针按下 / 横条 / 卡身 / 空白点击 / 横滑认领前先 `finalizePending()` 把 pending 提前落账并执行 `goNext/goPrevious`，提交尾段不再被新手势取消吞掉（右滑提交后立刻左滑会先把上一张正式置顶，再把 forward 卡从屏外拉回，不再瞬间跳回旧顶卡或退化成边界 overscroll）；提交弹簧改 `spring(dampingRatio = 0.88, stiffness = 700, visibilityThreshold = 0.5px)` 并对投影初速度 clamp 到 `0..3×屏宽/秒`，状态切换紧跟视觉到位（约 0.25~0.35s，原默认 0.01px 阈值尾拖 0.57~0.77s）。② 新顶卡 stale depth 帧消除：`direct`（边缘切卡 / 历史恢复扶正的新顶卡）当帧直接取顶卡精确姿态（`scale = 1 / offsetX = 0 / offsetY = 0 / dim = 1 / shadow = 26dp / alpha = 1`），不再等 `animate*AsState` 下一帧收口，消除每次提交瞬间的缩卡 / 叠影闪一下；旧顶卡沉到后卡仍走原 spring 连续下沉，普通 push / 关闭浮回动画不变。 0.6.8 修复：① 展开层「展开↔收起」挂载连续 —— 新增 `EgExpandBridge`（状态机在 `expanded` 翻转前同步回调宿主）与 `EgExpandLayerController`（`mounted / collapsing / pendingDismissId` 快照状态机，mounted 只在回弹到位 / 收起到位 / 强制中止时卸载），`expanded` 翻 false 的那一帧展开层保持挂载并立刻进入收起态（`collapseReveal(progress)` 让全屏正文随进度平滑淡出），不再露出牌堆闪一帧；展开窗口 Cancel / Confirm（`dismissCard(expandedCardId)`）改为「先连续收回到卡片位 → 弹簧到底 → 该卡再走正常退场」，不再全屏→小卡片瞬移；过渡期（拖起 / 回弹 / 收起）调度器按 `EXPANDED` 保持 PASSIVE 且展开层内 `!interactive` 时消费全部指针事件，不穿透误触下方卡片；展开层卸载时清 `expandedCardId`，修复展开→收起→旧卡关闭→新卡展开时预览层回落到旧卡（stale marker）。② 多卡（≥3 张）横滑连续 —— 删除 `hiddenUnderEdge` 整卡 `alpha = 0` 隐藏，更深层背景卡全程可见；背景卡姿态改为「当前离散 depth 的连续弹簧值 + 随 p 衰减到 0 的视差」`backgroundParallaxX(topOffsetX, hasTarget, targetKind, maxOverscrollPx, progress)`（`backgroundOffsetX(..., progress=0f)` 默认保持旧值；`HISTORY_RESTORE` 恒 0），p=1 视差精确归 0 与提交后背景卡从当前值出发的新 depth 弹簧无缝衔接，取消随 settle 连续退回 0；`settledDirect` 改为只对顶卡有效的一次性标记：新卡压顶 / 恢复卡盖住 / 普通关闭浮回 / 退场一律清除，不再永久粘滞导致非边缘路径回顶卡直接吸附跳帧。③ 状态一致性 —— 空栈关闭最后一张卡时清掉 `_forward`（日志 `droppedForward`），重新 push 后右缘左滑不再复活上一副牌堆未关闭的幽灵卡（`_closed` 仍保留为可拉回的关闭历史）；`checkInvariants()` 增加「空栈无 forward」「`settledDirect` 至多一张且只能是顶卡」校验。
- **Demo 全组件 Showcase**：`egui-app` 只通过 `:egui` 公共 API 组装所有组件与交互，兼作验收台；Demo 宿主另带 EGLC 应用内日志与内置 MCP 服务（不进入 SDK）。

## SDK 与 Demo 的关系

- **SDK**：`egui` 模块（`com.elegantgeek.egui:egui:0.6.8`，包名 `com.elegantgeek.egui.ext`，公共 API 前缀 `Eg*`）——唯一交付物，组件按需 import。
- **Demo**：`egui-app` + `egui-app:shared`（版本同为 0.6.8 / versionCode 25，`applicationId = com.elegantgeek.egui.app`）。它是 **EGUI 全部组件的组装示例 / 验收台**：只通过 `:egui` 的公共 API 把 PopupDeck 全套交互（新加卡片、点空白直接收起、再次新加唤出、横滑切卡、展开 / 收起等）拼在一起，用来证明把所有 SDK 组件组装起来就是 EGUI 的完整样子；日志页 / 内置 MCP / 生命周期等属于 Demo 宿主自身能力，不进入 SDK。Demo 不是第二套产品线或另一套牌堆代码，后续 SDK 新增组件时继续在 Demo 中拼入展示。
- **SDK 边界**：`egui` 模块只依赖 `miuix-ui`（`api`）、`miuix-blur`（`implementation`）与 Compose foundation，**不包含也不依赖** App 外壳、EGLC、`egui-log-jni`、MCP、`LogPage`、`EgDebugTrace` 或任何 JNI。

## 技术栈 / 目录

- 技术栈：Kotlin 2.5.0 · Compose Multiplatform 1.13 · Miuix 0.9.5 · AGP 9.5.3 · JDK 21 · Android minSdk 26 / compileSdk·targetSdk 37。

| 模块 | 说明 |
| --- | --- |
| `egui` | **唯一 EGUI SDK**（KMP library，Android 目标；`group = com.elegantgeek.egui`，artifact `egui`，版本 0.6.8；包名 / namespace `com.elegantgeek.egui.ext`）。包含 `EgPopupDeckHost` / `EgPopupDeckState` / `EgPopupCard` / `EgCardRow` / `LocalEgPopupDeck` / `rememberEgPopupDeckState`，以及 `EgPopupEdgeGesture`（`EgEdgeGesture` / `EgEdgeDrawPose` / `EdgeTargetKind` / `EgEdgeCommitLedger`）、`EgDeckTouchRouter`（纯手势路由 + 默认静默的 `EgPopupDeckDebug`）、`EgExpandGesture`、`EgPopupExpandScale`、`EgTokens` |
| `egui-app` | 内部验证 Demo / 全组件组装 Showcase（源 Miuix example:android），版本 0.6.8 (25)；底部 6 个分页 Home / Icon / Color / TextStyle / EGUI / Settings，全界面支持简体中文 / English 双语切换；依赖 `projects.egui` 并仅通过 SDK 公共 API 组装牌堆 |
| `egui-app:shared` | Demo 的共享 UI 源码（源 example:shared，仅保留 Android 目标，依赖 `projects.egui`） |
| `egui-native` | Elegant Geek UI 原生 View 框架（`com.elegantgeek.egui`，类前缀 `Eg*`，纯 Kotlin + 原生 View），保留源码、单元测试、docs 与 NOTICE；不属于 Compose SDK，也不参与 App 打包 |
| `miuix-core` / `miuix-ui` / `miuix-preference` / `miuix-material` / `miuix-blur` / `miuix-glass` / `miuix-squircle` / `miuix-icons-symbol` / `miuix-nav` / `miuix-window` | Miuix 源码（硬分叉基线，基本保持原样；SDK 实际只引用 `miuix-ui` 与 `miuix-blur`） |
| `build-logic` | Gradle 约定插件（AGP 9.5.3 / Kotlin 2.5.0 / Compose 1.13 / compileSdk·targetSdk 37 / minSdk 26 / JDK 21 toolchain）；`module.egui-publication` 为 EGUI SDK 专用发布约定 |
| `eglc` | 内嵌的 [EGLC](https://github.com/ElegantGeek/eglc) v0.15.0 Rust 日志核心（上游原样 vendored，MIT，无 MCP feature/bin）：仅 Demo 日志能力使用，不属于 SDK |
| `egui-log-jni` | EGLC 的 Android Rust JNI bridge + 日志插件 MCP 适配层（cdylib `libegui_log_jni.so`，内嵌 rmcp Streamable HTTP `/mcp`，仅 `127.0.0.1`），由 `tools/build-eglc-android.sh` 使用 cargo-ndk 构建 arm64-v8a / armeabi-v7a / x86_64；仅 Demo 宿主使用，不属于 SDK |
| `docs/` | 上游文档（参考用；`docs/demo`、`docs/iconGen` 等非 Android 模块已移除） |

已移除用不到的桌面 / Web / macOS / iOS 示例模块与 baselineprofile 模块；原 `egui-ext` 已整体迁移为单模块 `egui`（不存在 egui-ext / egui-core / egui-popupdeck 多模块拆分）。

## 使用

### Agent Skill（接入开发文档）

- [EGUI Skill 开发文档](docs/EGUI-SKILL.md)：面向接入方 AI 的 EGUI SDK 0.6.8 使用手册（Gradle 依赖、MiuixTheme 前置、Demo/宿主接线、`EgPopupDeck` 公共 API、手势参数、常见坑与验收）；可直接作为 Agent Skill `egui` 使用。

### 坐标与依赖

```kotlin
// settings.gradle.kts 或根 build.gradle.kts 中（本地仓库 zip 解压后的目录）
repositories {
    maven { url = uri("/path/to/EGUI-0.6.8-maven") }
}

dependencies {
    implementation("com.elegantgeek.egui:egui:0.6.8")
}
```

- **单 artifact 坐标**：`com.elegantgeek.egui:egui:0.6.8`（KMP 根模块 `pom`/`module` + Android 目标模块 `com.elegantgeek.egui:egui-android:0.6.8`，含 `-sources.jar`；Gradle 通过 root `.module` 的 `available-at` 自动解析到 Android 变体，消费者只需声明根坐标）。
- **包名与 API**：`com.elegantgeek.egui.ext`，公共名保持 `Eg*`（如 `EgPopupDeckHost`、`EgPopupDeckState`、`EgPopupCard`、`EgCardRow`、`LocalEgPopupDeck`、`rememberEgPopupDeckState`、`EgPopupDeckDebug` 等），按需 import。
- **Miuix 传递依赖**：SDK 的 POM / `.module` 声明 `top.yukonga.miuix.kmp:miuix-ui:0.9.5`（compile / api）与 `top.yukonga.miuix.kmp:miuix-blur:0.9.5`（runtime，经 `miuix-ui` 传递出 `miuix-core` / `miuix-squircle` / `miuix-material` / `miuix-icons-symbol` 等），以及 `org.jetbrains.compose.foundation:foundation:1.13.0`、`kotlin-stdlib:2.5.0`。**Miuix 0.9.5 是本仓库 vendored 版本，Maven Central 只有 `0.9.5-rc06`，不能只靠 Maven Central 解析**；本仓库 `EGUI-0.6.8-maven.zip` 只含 `com/elegantgeek/egui/**`，不打包 Miuix。消费者需先在本仓库执行 `./gradlew -Prelease :miuix-core:publishToMavenLocal :miuix-squircle:publishToMavenLocal :miuix-material:publishToMavenLocal :miuix-icons-symbol:publishToMavenLocal :miuix-ui:publishToMavenLocal :miuix-blur:publishToMavenLocal --no-daemon --console=plain`，并在宿主 `repositories` 加 `mavenLocal()`（或把六个模块各自的 `build/repository/local/` 合并进 EGUI 本地仓库目录，只配该本地仓）；宿主 `dependencies` **只声明** `com.elegantgeek.egui:egui:0.6.8`，不要单独引入 Miuix——它只是传递依赖解析来源。
- **本地 Maven 包**：`EGUI-0.6.8-maven.zip` 只包含 EGUI SDK 自身（`com/elegantgeek/egui/**`，即 `egui` 根模块与 `egui-android` 目标：pom/module/aar/sources.jar/checksum），不混入 Miuix 发布物；Demo/宿主日志与 MCP 均不在包内。

### 发布 / 本地仓库

```bash
# 发布到仓库本地仓库：/home/user/egui/build/repository/local
./gradlew -Prelease :egui:publishAllPublicationsToLocalRepository --no-daemon --console=plain
# 或发布到 ~/.m2/repository
./gradlew -Prelease :egui:publishToMavenLocal --no-daemon --console=plain
```

`build-logic/src/main/kotlin/module.egui-publication.gradle.kts` 提供 `maven-publish`（无 signing、无云端凭据要求），POM 元数据为 EGUI（Apache-2.0、`https://github.com/ElegantGeek/egui`），不会复用 Miuix 的 group/url/签名配置。

## Demo（全组件 Showcase）与交互能力

Demo 独立成页：底部导航第 5 页（EGUI）承载 `EgPopupDeck` 演示与交互说明，以及原 Home「Other」区的 EGUI 页面入口（Navigation test / MultiScaffold Test / Nested Navigation Test / Overscroll + Load More Test）；Home / Icon / Color / TextStyle / Settings 等 Miuix 原生页面不插入任何 EGUI 包装组件或 EGUI 页面入口。独立 `GlassPage`（`egui-glass` / `Route.Glass`）已删除，玻璃组件统一使用 Miuix 自带 `miuix-glass`。

- **弹出式卡片牌堆（SDK 的 `EgPopupDeck`）**：Compose + Miuix 实现。点击触发按钮卡片弹出（spring 缩放 + 上移 + 淡入，背景模糊遮罩），28dp 大圆角，顶部拖拽小横条、标题/副标题、序号徽标；无右上角圆形清除/关闭按钮，可滚动正文行，底部 Cancel / Confirm 按钮条。
  - 多张叠放与「新加 / 收起」：正常页点「新加」即 push 一张卡并弹出排队窗口；不显示顶部工具条 / 计数 / 控制按钮，也没有独立隐藏界面。点空白直接收起回宿主正常界面（`hide()`，保留全部卡片与顺序）；再次点「新加」重新唤出牌堆并新增一张。新卡 push 时旧卡 spring 沉到后台（每层缩放 −6.5%、下移 +24dp、左右交错 ±5dp、压暗 12%、旋转 ±1.7°/层、阴影递减），关闭顶卡后下一张逆向 spring 浮回前景。
  - 顶部横条上拉展开（0.6.3 等比缩放 + 两阶段淡变）：**拖动手势全程跟手缩放预览 + 圆角卡片等比放大铺满 + 旧文字先淡出 + 铺满后页面内容再渐显**。外框以顶卡 host-local 几何为起点严格等比放大（`scaleX==scaleY`、长宽同时增大、中心移到宿主中心、不透明 `surfaceContainer`）；拖动 / 松手回弹期间展开层用当前顶卡做预览（`state.expandedCard ?: state.topCard`），不再等提交后才出现；视觉圆角随卡片等比放大像整张圆角卡一起 scale，接近铺满（0.72–1）才平滑收到 0；不再铺全屏背景层，缩放全程圆角边界可见。旧卡文字随放大早期淡出（`FadeStart 0.04 → ScaledFadeEnd 0.42`），只剩圆角空卡表面继续铺满；**铺满完成后**再启动独立的页面渐显动画（`PageRevealDurationMs = 260`，`pageContentAlpha/TranslateY/Scale` 从 0 渐显，不再借用缩放进度），两阶段严格串行、无拖大残字与双字叠影。提交/取消使用带手势进度与初速度的 spring；松手首帧通过 `releasing/releaseStart` 承接进度不闪回，展开 / 渐显动画有可取消 Job 与归零清理，避免拖动、横滑、收起互相覆盖。展开完成是完整独立全屏页：不显示顶部横条、无「收起」按钮/文字，整屏不透明 `surfaceContainer` 铺满并延伸到状态栏/导航栏，内容按 `statusBars/navigationBars/imePadding` 安全留白，正常 Miuix 字号、正文可滚动、底部 Cancel/Confirm 固定可达，不套 0.94f/420dp 卡片限宽；返回键在展开态先平滑收起回牌堆（不关闭卡片），折叠后才关顶卡；展开态调度器 PASSIVE，进度 ≥0.97 且页面渐显 ≥0.90 才启用正文滚动与按钮，反向收起走同一弹簧回到原卡位置。拖动中进度与透明度只在 draw lambda 内求值，pointer move 不重组宿主/卡片列表；44dp 触控区、190dp 满进度与单一宿主 Initial-pass 调度器/HANDLE 路由保留。
  - **顶卡横滑切卡（0.6.0 深度抬升 + 0.6.2 打磨）**：
    - 两种目标分别用 `EgEdgeDrawPose` 连续姿态函数计算（纯函数，只在 `graphicsLayer{}` / draw lambda 读取进度，pointer move 不触发宿主 / 卡片列表 / 预览 / 工具条 / 遮罩重组）：
      - **previous-from-stack（右滑把栈内后面的卡 1 拉回，重点修复）**：后卡不从屏外平推，而是留在栈层按拖动进度从深度姿态（`scale 0.935 → 1`、下移 `24dp → 0`、旋转 `+1.7° → 0`、压暗系数 `0.88 → 1`、阴影 `21dp → 26dp`、交错位移收回）连续抬升到顶卡姿态；压暗用整卡绘制后的 draw-phase 黑色叠层 `targetTintAlpha = (1 − targetDim)·0.8` 连续提亮（同时压暗背景、文字与按钮），阴影用 `graphicsLayer.shadowElevation` 连续变化；抬升用 smoothstep（前半段保持深度、后半段扶正），目标卡水平终点精确为 0、不再额外侧偏 4dp，后台视差只叠在非目标卡上；顶卡 1:1 跟手横移并带轻微缩放（1→0.97）、旋转（反向 2.5°）、下沉避让 10dp。`p=0` 与栈内 depth=1 姿态一致、`p=1` 与顶卡颜色/阴影/姿态完全一致，提交同帧无跳变。
      - **forward / closed-restore（左滑下一张或从 forward / closed 历史恢复，0.6.6 覆盖语义）**：把划走的恢复卡重新拉回并盖在当前顶卡之上——当前顶卡（B）全程原地不动（`edgeX/Y = 0`、`scale = 1`、`rotation = 0`，不下沉不旋转不跟手）；恢复卡与顶卡共用同一实测卡宽 C（Host `topCardWidthPx`，未测量时按卡片约束兜底），令 m=(W−C)/2、exitDist=(W+C)/2，`historyX(p, dir, W, C) = −dir · exitDist · (1 − p)`：dir=−1（左滑拉 forward）p=0 位移 +exitDist、左缘 = W 整卡在右侧屏外；dir=+1（右滑拉 closed 历史）p=0 左缘 = −C、右缘 = 0 整卡在左侧屏外；p=1 位移精确 0 居中并与顶卡完全重合。恢复卡全程 `scale = 1`、整卡不透明（p=0 屏外隐藏防阴影渗出）、垂直偏移 0、旋转 0，只做横向平移。恢复预览在牌堆内层 `zIndex = 140`（高于当前顶卡 100 与离场卡 120），拖入过程盖在顶卡上，提交后作为新顶卡同帧无缝接管；取消时滑回屏外，顶卡原样不动。目标手势期间普通后卡整卡 `alpha = 0`（不销毁节点）。
    - **动量与弹簧（0.6.2 修正）**：宿主 `VelocityTracker` 同时读取 x / y 速度，x 速度经 `EgEdgeRelease.velocityXPx` 透传并以 `projectedVelocity(vx, dir)` 投影到「沿语义方向的非负行程」坐标系后喂给释放弹簧（`initialVelocity`），修复左滑提交先反向缩回再前进的顿挫；提交用速度感知弹簧平滑滑到完整屏宽（0.6.7 起 `spring(dampingRatio = 0.88, stiffness = 700, visibilityThreshold = 0.5px)` + 投影初速度 clamp 到 `0..3×屏宽/秒`，约 0.25~0.35s 视觉到位即结算切卡；此前为 `spring(0.88 / 460)` 默认 0.01px 阈值，尾拖 0.57~0.77s），取消用 `spring(0.6 / 280)`（无目标边界 0.38 / 280）弹性回位；方向一致且 `|vx| ≥ 900 px/s` 的快速甩动即使行程未达阈值也提交，反向或低速仍回弹，`canNavigate=false` 的边界任何速度都不提交。松手后动画协程同步 `settle` 前继续读 `dragPx`，消除松手首帧闪回 0；同一手势反向越过 touchSlop 会重新认领方向与目标，不再卡在 0 行程。0.6.7 起提交松手即同步登记 `EgEdgeCommitLedger` 待提交事务，弹簧到位凭 token 落账一次；指针按下 / 横条 / 卡身 / 空白点击 / 横滑认领前先 `finalizePending()` 提前落账（取消失效旧 token、清空手势姿态并同步 `goNext/goPrevious`），已提交切卡不会被下一次手势吞掉，也不存在 `goPrevious` 晚到导出的边界回弹帧。
    - 保留 0.5.5：共享 `EgPopupCardSurface`（Miuix Card、圆角、阴影、0.94f/420dp 约束、横条 + 内容排版）、无叠影 / 目标卡不重复绘制、提交后同帧衔接无跳变（旧顶卡 `parkedOffscreen` 不重播侧滑，新顶卡/恢复卡 `settledDirect` 直接就位且 `restored` 直接不透明，不再从 alpha 0 淡入造成闪回/双曝）、边界 34dp 阻尼 overscroll + 弹性回弹、card / closed / forward 单一归属历史、`leaving` 旁路单调代次 token、`edgeGeneration` + 旧 job cancel 防快速连续滑动重复提交；横滑 / 展开全程保持同一层 `textureBlur` 遮罩；预览/展开过渡态只锁定交互、按钮保持正常启用态配色不发灰；`PlainHolder` 避免组合期写 snapshot state，渲染集合按 id 去重防重复 key。
    - 手势仲裁：与卡身上滑关闭在同一宿主级单调度器里按主轴仲裁；down 不消费（卡内按钮可点），越过 touchSlop 后 `|dx| >= |dy|` 横向优先认领切卡，纵向向上走卡身上滑关闭；顶部横条默认纵向向上展开，首次明显位移为横向则复位横条转横滑。
    - `EgPopupDeckDebug` 默认完全静默（保留 listener 与 `eventCount` / `lastEvent` 观测机制；仅显式 `enabled = true` 且未设置 listener 时才输出 `egui-popup-deck` logcat 日志），不产生默认 println 噪音。
  - **底部导航栏与牌堆同层（0.6.4）**：紧凑布局中牌堆显示（`egPopupDeck.isShowing`）且当前为 Main 路由时，在 `EgPopupDeckHost` 之后、返回键之前渲染一层同级底部导航栏（普通 / 悬浮 / 玻璃样式复用页面现有 `NavigationBar`，传 `backdrop = null` 用稳定实色底），整条导航栏接管触摸，可点击切页且不会漏给牌堆被当点空白收起；无牌堆时仍由页面 Scaffold `bottomBar` 承担，不改页面内容区留白。 0.6.6 起该同层导航栏只在「悬浮牌堆 / 未铺满」态出现：条件追加 `!egPopupDeck.isExpansionActive`（`EgPopupDeckState` 新增的可观察状态，覆盖拖动展开、松手展开动画、展开态保持与收起回牌堆的完整过渡期），卡片上拉展开成完整窗口期间导航栏隐藏，回到牌堆后恢复，展开页底部不再压住卡片按钮（不在展开页内部补 padding）。
  - 关闭手势：展开态返回键先收起回牌堆；折叠态返回键只关闭最上层一张（`dismissTop`），无卡片时交还系统；在卡片除顶部横条外的区域上滑关闭当前卡（位移 + 淡出 + 下一张浮回）；Cancel / Confirm 保持关闭顶卡语义。
  - 点空白：调 `hide()` 直接收起整副堆叠回宿主正常界面（不销毁数据，`isShowing=false`，隐藏态不消费返回键；再次「新加」push 才重新展开）；不渲染独立隐藏提示界面或顶部控制按钮。
- **0.5.1 稳定性修复（保留）**：`EgPopupDeckHost` 不在 State 中持有 `LayoutCoordinates`（宿主回收后旧坐标 detach，读取 `positionInRoot()` 会抛异常），改为只保留 `Offset` 原点快照；所有 `onGloballyPositioned` 回调读取坐标前检查 `isAttached`。`LayerBackdropNode.draw()` 增加活跃录制检测与嵌套兜底，并保留 `EGUI_BLUR_NESTED` 诊断日志。
- **EGLC 应用内日志与内置 MCP（Demo 宿主能力，0.6.0 保留）**：
  - **边界**：EGLC 是原样 vendored 在 `eglc/` 的上游 0.15.0 Rust 日志 SDK（不改上游代码、不加 MCP feature/二进制）；EGUI 只做 Demo 的 Android 适配层与日志插件内 MCP：`egui-log-jni/src/mcp.rs` + `EgLog` + `LogPage`。**MCP 内置于日志插件的 Rust JNI 适配层，随 `libegui_log_jni.so` 打包，不是独立 CLI/二进制，也不进入 EGUI SDK / 公共 UI 核心**。
  - Rust 核心 vendored 在 `eglc/`，`egui-log-jni/` 提供 JNI bridge（`nativeInit/Event/Diag/Query/Recent/Stats/ExportDefault/Flush/Clear/Close/Environment` + `nativeStartMcp/StopMcp/McpPort`），`egui-app/src/main/jniLibs/{arm64-v8a,armeabi-v7a,x86_64}/libegui_log_jni.so` 随 Demo APK 打包；重建执行 `tools/build-eglc-android.sh`。
  - `EgLog`（`egui-app/shared` androidMain JNI/Android 实现）：`Config.dir = filesDir/eglc`、`app_id = com.elegantgeek.egui.app`、导出 hostName `EGUI`、`app_version = VersionInfo.VERSION_NAME`；异步队列容量 1024，所有 JNI 调用异常隔离；`LogPage` 的统计/最近记录/导出/清空/状态查询全部在 `Dispatchers.Default` 执行，主线程只更新 Compose 状态。
  - 解耦：Demo 公共代码通过中立的 `EgDebugTrace`/`EgDebugSink`（默认 no-op）上报分页、牌堆与生命周期事件；`initEgLog` 把 `EgLog` 注册为调试 sink，`EgPopupDeckState` 只保留通用 `onEvent` 钩子；SDK 不引用 `EgDebugTrace` / `EgLog` / `LogPage`。
  - 自动日志：`MainActivity` 启动初始化/记录 `app.start`，生命周期 `app.resume/pause/stop/destroy`（`onStop`/`onDestroy` 主动 `EgDebugTrace.flush()`，`onDestroy` 调用 `shutdownEgLog()` 停止内置 MCP），`Thread.setDefaultUncaughtExceptionHandler` 写 `app.crash`；主分页切换写 `ui.page`；牌堆写 `deck.card.push/dismiss/clear`、`deck.expand/collapse`、`deck.hide/restore`、`deck.switch`。不记录 token、密码、手机号、cookie、精确位置等敏感字段。
  - 入口：Settings → Other →「Logs / 日志」进入 `LogPage`（Miuix 风格、中英双语）：统计（记录数/字节/分段/队列健康/时间范围/MCP 状态与地址）、最近 100 条记录、刷新、导出 JSONL（`filesDir/eglc/exports/EGUI-<YYYYMMDD>-<HHMMSS>.jsonl`）、系统分享（`EgShare` + `FileProvider` + `res/xml/eglc_file_paths.xml`）与带确认的清空日志。
  - **内置 MCP 服务**：依赖 `rmcp =3.16.0`，Streamable HTTP 单端点 `/mcp`，只绑 `127.0.0.1`（AndroidManifest 增加 `INTERNET` 权限仅供 localhost 监听），不使用 stdio、不绑 `0.0.0.0`。`initEgLog` 初始化日志 core 后在后台 tokio runtime 启动，`MainActivity.onDestroy` 停止。首选端口默认常量 `17321`，可用环境变量 `EGUI_MCP_PORT` 覆盖（`0` 表示让系统分配）；端口被占用或绑定失败时自动回退到 `127.0.0.1:0` 取系统端口，实际端口由 `nativeStartMcp` 返回、`EgLog.mcpStatus()`/LogPage 展示，并记录 `mcp.start` 事件（fields 含 `port`/`host`/`preferred_port`）；停止记录 `mcp.stop`。启动失败不影响 App 日志。
  - **MCP 工具**（server name `egui-log-mcp`，进程内 EGLC `Core` clone，只读、不写/不清理日志目录）：`triage`、`query_logs`、`sessions`、`stats`、`share_logs`（内存生成 JSONL 并按 `max_bytes` 在 UTF-8 边界整行截断）。
  - **客户端接入**：LogPage 显示当前 `http://127.0.0.1:<设备端口>/mcp` 及 ADB 转发提示。先转发：`adb forward tcp:17321 tcp:<设备端口>`（以 LogPage 显示的实际设备端口为准），然后客户端连接 `http://127.0.0.1:17321/mcp`。
- **主题**：EGUI 固定主题色默认绿（`#36D167`），设置页可在绿 / 蓝 / 紫 / 黄 / 橙 / 粉 / 青之间切换；亮 / 暗 / 跟随系统模式均走 Miuix 主题系统，无 Default / 系统壁纸动态取色。
- **EGUI 独立页**：牌堆演示（点「新加」新增并唤出排队窗口；点空白直接收起回本页；再点「新加」重新唤出）与交互说明，以及原主页 Other 区的 EGUI 导航/滚动测试页入口。
- **中英双语**：`i18n/I18n.kt` 内置 `tr(en, zh)` 与完整中英词典/模板规则；`App(...)` 组合最前通过 `applyAppLanguage(appState.language)` 写入 `EgLocale.isChinese`，设置页提供「跟随系统 / 简体中文 / English」切换，立即生效并持久化（SharedPreferences）。
- **自动化校验（0.6.8）**：`python3 tools/check_i18n.py` 审计全部 `tr(...)` 词典覆盖（849 调用 / 574 词条 + 23 模板规则；0 缺失 / 0 空 zh / 0 残留硬编码中文 / 0 裸英文 UI 字面量）；`egui-app` JVM 单测 **170 测**（`I18nTest` 7、`PopupDeckTest` 9、`PopupExpandGestureTest` 8、`PopupEdgeGestureTest` 12、`PopupDeckTouchRouterTest` 12、`PopupDeckEdgeRouterTest` 20、`PopupDeckStressTest` 9、`PopupExpandScaleTest` 7、`PopupDeckEdgeDrawPoseTest` 23、`PopupDeckHistoryConsistencyTest` 9、`PopupExpandAdaptiveTest` 10、`PopupDeckEdgeCommitTest` 5、`PopupDeckEdgeCommitLedgerTest` 8、`PopupExpandLifecycleTest` 15、`PopupDeckStateConsistencyTest` 9、`PopupDeckMultiCardRenderTest` 7）；`egui-native` 保留 **55 测**；`egui-log-jni` 含 12 个 Rust 单测 + 1 个真实 HTTP 集成冒烟（MCP 127.0.0.1）。
- **应用图标**：不打包自定义 launcher 图标，改用 Android 系统默认图标；About 页仅保留标题与版本信息。
- **已移除**：原悬浮球/星形装饰组件、`egui-ext` 旧模块名，以及 `egui-core` / `egui-popupdeck` 多模块拆分均不存在；保留单一 SDK 模块 `egui`。

## 构建与运行

```bash
export JAVA_HOME=/home/user/egui-build/jdk21
export GRADLE_USER_HOME=/home/user/egui-build/gradle-home
export ANDROID_HOME=/home/user/android-sdk
export ANDROID_SDK_ROOT=/home/user/android-sdk
# 重建 EGLC 三 ABI 动态库（默认 NDK 27.2.12479018，cargo-ndk 离线构建；仅 Demo 需要）
./tools/build-eglc-android.sh
# i18n 审计、全模块单测、SDK 独立编译与 Release Demo APK
python3 tools/check_i18n.py
./gradlew :egui:assemble :egui-app:testDebugUnitTest :egui-native:testDebugUnitTest :egui-app:assembleRelease --no-daemon --console=plain
# 发布 EGUI SDK 到本地仓库并检查 com/elegantgeek/egui/egui/0.6.8
./gradlew -Prelease :egui:publishAllPublicationsToLocalRepository --no-daemon --console=plain
# Rust / JNI / MCP HTTP 集成测试
cd egui-log-jni && cargo test --offline
```

预编译的 `libegui_log_jni.so` 已放在 `egui-app/src/main/jniLibs/{arm64-v8a,armeabi-v7a,x86_64}/`，Gradle 离线构建直接打包，无需在每次 assemble 时调用 Rust。EGLC 0.15.0 上游本身不带 MCP feature/二进制；Demo 的 MCP 内置于日志插件适配层 `egui-log-jni/src/mcp.rs`（随 `.so` 打包），通过 localhost Streamable HTTP 提供只读日志工具，且不进入 SDK 模块依赖。

`local.properties` 中配置 `sdk.dir` 与签名（`KEYSTORE_PATH`/`KEYSTORE_PASS`/`KEY_ALIAS`/`KEY_PASSWORD`，keystore 别名 `egui`）。签名密钥与构建缓存放在仓库外 `/home/user/egui-build/`，不入库。

## 版本与发布

- 当前版本：`0.6.8`（Demo versionCode 25；SDK 与 Demo 统一版本）
- 产物 / 下载：SDK 坐标 `com.elegantgeek.egui:egui:0.6.8`；Release 资产 `EGUI-0.6.8.apk`（Demo 验证包）、`EGUI-0.6.8-maven.zip`（SDK 本地 Maven 仓库）、`EGUI-0.6.8-src.zip`（源码包）；仓库 <https://github.com/ElegantGeek/egui>，最新 Release <https://github.com/ElegantGeek/egui/releases/latest>。

## 许可证与来源

- 根 `LICENSE`：Apache License 2.0（Miuix 上游及本分叉）；各源文件保留原版权/SPDX 头。
- `egui-native/NOTICE.md` 与 `egui-native/docs/`：Elegant Geek UI 来源说明与设计文档。
- 关于页「License / Third Party Licenses」保留第三方开源许可声明。
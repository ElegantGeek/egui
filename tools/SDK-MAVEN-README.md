# EGUI SDK @@EGUI_VERSION@@ — 本地 Maven 仓库说明

本压缩包是一份**自包含的本地 Maven 仓库**：同时包含 EGUI 插件层 SDK（`com.elegantgeek.egui:egui:@@EGUI_VERSION@@`）与它依赖的**完整上游 Miuix @@MIUIX_VERSION@@** 产物。解压到任意目录、在宿主工程声明这一个仓库并依赖 `com.elegantgeek.egui:egui:@@EGUI_VERSION@@`，即可解析全部依赖（无需再把 Miuix 模块逐个发布到 mavenLocal）。

```kotlin
repositories {
    maven { url = uri("/path/to/EGUI-@@EGUI_VERSION@@-maven") }
    google()
    mavenCentral()
}

dependencies {
    implementation("com.elegantgeek.egui:egui:@@EGUI_VERSION@@")
}
```

> 只需声明根坐标 `com.elegantgeek.egui:egui:@@EGUI_VERSION@@`；KMP 的 Gradle 模块元数据会通过 `available-at` 自动把 Android 消费方解析到 `com.elegantgeek.egui:egui-android:@@EGUI_VERSION@@`。

## 1. 包内坐标

### EGUI 插件层（`com.elegantgeek.egui`）

- 根模块：`com.elegantgeek.egui:egui:@@EGUI_VERSION@@`（`.pom` / `.module` / `-sources.jar`）。
- Android 目标模块：`com.elegantgeek.egui:egui-android:@@EGUI_VERSION@@`（`.aar` / `.pom` / `.module` / `-sources.jar`）。
- 包名 / namespace：`com.elegantgeek.egui.ext`；公共 API 前缀 `Eg*`。

### 随包附带、完整上游 Miuix @@MIUIX_VERSION@@（`top.yukonga.miuix.kmp`）

Android 消费方所需的 7 个必要模块，每个都包含根模块元数据（`.pom` / `.module`）与 `-android` 产物（`.aar` / `.pom` / `.module` / `-sources.jar`）：

| 模块 | 说明 |
| --- | --- |
| `top.yukonga.miuix.kmp:miuix-core:@@MIUIX_VERSION@@` | 基础工具 / 圆角与布局能力 |
| `top.yukonga.miuix.kmp:miuix-material:@@MIUIX_VERSION@@` | 玻璃材质、描边、阴影（`GlassMaterials` 等） |
| `top.yukonga.miuix.kmp:miuix-squircle:@@MIUIX_VERSION@@` | 连续圆角 |
| `top.yukonga.miuix.kmp:miuix-icons-symbol:@@MIUIX_VERSION@@` | 符号图标 |
| `top.yukonga.miuix.kmp:miuix-ui:@@MIUIX_VERSION@@` | 基础 UI 组件与 Miuix 主题（`MiuixTheme` / `ThemeController` / `NavigationBar` / `NavigationRail`） |
| `top.yukonga.miuix.kmp:miuix-blur:@@MIUIX_VERSION@@` | 背景模糊与 `Backdrop` |
| `top.yukonga.miuix.kmp:miuix-glass:@@MIUIX_VERSION@@` | 液态玻璃组件与材质（`GlassNavigationBar` / `GlassNavigationRail` 等完整保留） |

这些 Miuix 产物直接来自**完整上游 Miuix 0.9.5 基线**：未对 Miuix 源码、组件、测试、资源做任何删减、改名或补丁；包名仍为 `top.yukonga.miuix.*`，公开类名仍为 `Miuix*` / 上游原名。EGUI 只是在旁边叠加的插件层，不改 Miuix 源码；Miuix 原生导航组件（`NavigationBar` / `NavigationRail` / `GlassNavigationBar` / `GlassNavigationRail`）完整保留，与 `:egui` 的默认 `EgNavigationBar` 互不冲突，宿主按需选用即可。

## 2. 依赖解析

`egui-android:@@EGUI_VERSION@@` 的 POM 声明：

- `top.yukonga.miuix.kmp:miuix-ui-android:@@MIUIX_VERSION@@`（compile）
- `top.yukonga.miuix.kmp:miuix-blur-android:@@MIUIX_VERSION@@`（compile）
- `top.yukonga.miuix.kmp:miuix-glass-android:@@MIUIX_VERSION@@`（compile）
- `org.jetbrains.compose.foundation:foundation-android:1.13.0`（runtime）
- `org.jetbrains.kotlin:kotlin-stdlib:2.5.0`

`miuix-*-android` 之间的传递依赖（`miuix-core-android`、`miuix-squircle-android`、`miuix-material-android`、`miuix-icons-symbol-android` 等）全部在包内 `@@MIUIX_VERSION@@` 目录中，因此宿主只需一个本地仓库即可解析。

其余第三方依赖（AndroidX、Jetpack Compose、Material Color Utilities、NavigationEvent 等）由宿主的 `google()` / `mavenCentral()` 解析。

## 3. 0.17.0 SDK 要点
- **新交互（0.17.0）**：顶部小横条纯静态不响应上滑/轻触，右上角新增 macOS 风液态玻璃关闭按钮（`GlassIconButton`，`fill 0x66FF5A52`，30dp，白色 X）执行 `onCancel + dismissCard`；卡身上滑不再关闭卡片，改为「滑动排队」（`EgQueueSwipe.thresholdPx = max(112dp, 顶卡高 × 0.38)`，顶卡跟手轻微缩小、下一张抬升接替，达标 `goPrevious()` 循环，不达标 `0.60/280` 弹簧 Q 弹回位；`HANDLE` passive、`queueThresholdPx`）。

- **完整上游 Miuix + EGUI 插件层**：同一仓库内 Miuix 10 个模块与上游 0.9.5 逐文件一致；`:egui` 只依赖 / 封装 Miuix，做加法，不改 Miuix 源码。
- **内置中英文**：`EgLanguage` / `LocalEgLanguage` / `EgLanguageProvider` / `EgStrings`；`EgTheme(language = ...)` 切换，面板 `texts` 可省略默认取内置中英文，弹窗默认取消/确认自动本地化。
- **所有弹窗只走排队**：SDK 自身仅 `EgPopupDeck` 提供弹窗 UI（无 GlassDialog / AlertDialog）；所有弹窗 / 对话框统一走 `push(...)`。
- **固定主题色（默认绿色）**：`EgTheme` / `rememberEgThemeController` / `EgThemeColor` / `EgColorMode` / `egThemeColorAt(index)`。默认绿色 `#36D167`，共 7 套预设（Green / Blue / Purple / Yellow / Orange / Pink / Teal）；始终以显式 `keyColor` 种子派生配色，不走系统壁纸动态取色（`platformDynamicColors` 路径不可达）。宿主引入 EGUI 后优先调用 `EgTheme`（或使用 `rememberEgThemeController`）。
- **默认底部悬浮玻璃导航栏**：`EgNavigationBar(items, selectedIndex, onSelect, modifier, backdrop)` + `EgNavItem`，基于 Miuix 液态玻璃材质（`glassPanel` / `GlassMaterials` / `GlassMotion`）绘制底部悬浮胶囊导航；`backdrop = null` 时回退主题实底。只需要默认导航时用 `EgNavigationBar`，不需要再用 Miuix 原生导航组件。
- **牌堆**：`EgPopupDeck` / `EgPopupDeckHost` / `EgPopupDeckState` 等，按 Miuix 组件与风格拼造的 EGUI 自有组件；宿主页面只放一个「新加卡片」按钮调 `push(...)`，不要放「关闭最上 / 全部关闭」等关闭按钮（`dismissTop` / `dismissCard` / `clear` / `clearImmediately` 为 internal）；关闭（卡片内 Cancel·Confirm / 上滑 / 返回键）即永久移出，横滑只在当前活跃牌堆内循环，不恢复已关闭卡；全部销毁后整副重置，`nextId=1` 重新编号。
- **展开 / 拉回动画**：顶部横条轻触 / 短拉 / 拉出阈值再拉回（松手时当前向上行程 < `CommitDrag = 72dp`）→ 不展开：**整卡跟手**上移并轻微放大（`FollowDrag = 128dp`、`DragScaleBoost = 0.022`，`dragScale` 与 lift 同源；横条固定在卡片顶部随整卡移动，无顶部流体拉伸变形）；轻触托起 `TapBounceLift = 12dp` 后走 `BounceDampingRatio = 0.46` / `BounceStiffness = 330` 弹簧 Q 弹回落；短拉 / 拉出再拉回走 `CancelDampingRatio = 0.60` / `CancelStiffness = 280`（与左右滑取消一致）整卡 Q 弹归位；按住上拉，松手瞬间当前向上行程 ≥ 72dp 才提交，展开层通过 `startLiftPx` / `startScale` 从拖动最后一帧姿态（p=0）丝滑接力，420ms `CubicBezierEasing(0.4, 0, 0.2, 1)` 等比放大到铺满，旧内容 0.02→0.16 快速淡出、全屏内容 `expandPageAlpha` 0.02→0.42 在卡片窗口内交叉渐显（`drawWithContent + clipPath` 按 `pose` 裁剪），无空白卡面停留（`scale = 1 + (coverScale − 1) × p + (startScale − 1) × (1 − p)`，`EgExpandPose.scaleX` 与 `scaleY` 恒相等），圆角更圆润柔和（`CornerShrinkStart = 0.82`、`CornerRoundnessBoost = 0.30`、`cornerRoundness` / `cornerShrink`，`p=1` 圆角精确为 0 铺满宿主）；不看甩速；右滑 = 当前顶卡跟手推出（`STACK_PREVIOUS`）；左滑（`HISTORY_RESTORE`）= **覆盖式拉回**（左滑提交弹簧放慢变柔：`HistoryCommitDampingRatio = 0.92` / `HistoryCommitStiffness = 300` / max vel 1.2×屏宽，`historySpringEase` c1=1.22）：当前顶卡原地完全冻结（`isHistoryEdge` / `topFollowFactor(HISTORY_RESTORE) == 0`，不位移不旋转不缩放），底部活跃卡作为预览层（`LayerEdgePreview = 140`）从屏幕右侧屏外滑入覆盖顶卡，`historyX / historyScale(0.92→1) / historyRotation / historyY / historyAlpha` 走 `historySpringEase`（back-out，轻度过冲 Q 弹），`p=0` 全在屏外、`p=1` 精确居中重合，提交 `goNext` 后无缝接管、取消滑回屏外。
- **Tab 切页转场（整页级）**：`EgTabContent(selectedIndex, modifier, content)`（公开签名不变）；外层与每页 `MiuixTheme.colorScheme.background` 双层不透明底 + `zIndex`（新页 1 盖旧页）；`AnimatedContent` 转场（约 300ms，`CubicBezierEasing(0.2, 0, 0, 1)`）：新页 `slideInHorizontally` **整页宽度**从方向侧滑入 + `scaleIn` 0.98→1；旧页 `slideOutHorizontally` 反向 **1/4 屏宽视差**滑出 + `scaleOut` 1→0.96；纯函数 `egTabSlideDirection` / `egTabEnterOffsetPx` / `egTabExitOffsetPx`。全程无透明度淡变（无 `fadeIn`/`fadeOut`/alpha）、无 `delayMillis`、无 `SizeTransform`、无 `ExitTransition.None` → 过渡明显，且无黑闪、无重影、无尺寸抖动。底部 `EgNavigationBar` 选页变化时页面内容用 `EgTabContent(selectedIndex = selectedTab) { when (it) { ... } }` 包裹，禁止裸 `when(selectedTab)` 瞬切。
- **纯 UI 面板**：`EgEglcPanel` 与 `EgEgmPanel` 的状态、回调与文案全部由宿主注入，不包含任何 IO / 网络 / 进程调用。
- **公开 API 命名**：`:egui` 全部顶层公开类型 / 函数统一 `Eg*` 前缀（`EgEdgeTargetKind`、`EgPopupDeck`、`EgTheme`、`rememberEgThemeController` 等）。上游 Miuix 原生组件保持原命名不变。
- **仓库只保留 SDK**：Demo / 示例 App / APK 已彻底移除；仓库只包含 10 个完整上游 `miuix-*` 模块 + `:egui` 插件层，无任何历史 View 模块。

## 4. 版本与重新发布（维护者）

EGUI 版本来自 `build-logic/src/main/kotlin/BuildConfig.kt` 的 `EGUI_SDK_VERSION`；Miuix 基线版本来自 `LIBRARY_VERSION`（当前 `@@MIUIX_VERSION@@`，与上游一致）。

```bash
# 1) 发布 7 个完整上游 Miuix 模块 + :egui 到本地仓库（各模块 build/repository/local 与 root build/repository/local）
./gradlew -Prelease \
  :miuix-core:publishAllPublicationsToLocalRepository \
  :miuix-squircle:publishAllPublicationsToLocalRepository \
  :miuix-material:publishAllPublicationsToLocalRepository \
  :miuix-icons-symbol:publishAllPublicationsToLocalRepository \
  :miuix-ui:publishAllPublicationsToLocalRepository \
  :miuix-blur:publishAllPublicationsToLocalRepository \
  :miuix-glass:publishAllPublicationsToLocalRepository \
  :egui:publishAllPublicationsToLocalRepository \
  --no-daemon --console=plain

# 2) 合并打包为 EGUI-<ver>-maven.zip（同时含 com/elegantgeek/egui 与 top/yukonga/miuix/kmp 的 0.9.5 Android 必要产物）
python3 tools/package_egui_maven.py
```

输出默认位于 `/home/user/egui-build/dist/EGUI-@@EGUI_VERSION@@-maven.zip`（可用 `--out-dir` 指定输出目录）。本包含有 `.md5` / `.sha1` / `.sha256` / `.sha512` 校验文件，便于宿主校验。

POM 元数据为 EGUI（Apache-2.0，https://github.com/ElegantGeek/egui）；随包 Miuix 产物的许可证为 Apache-2.0（https://github.com/compose-miuix-ui/miuix）。

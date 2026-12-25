# EGUI × Miuix 0.9.5 精简方案包（EGUI 0.8.0）

本目录是 EGUI 相对上游 Miuix `0.9.5` 的**全部精简 / 改动方案**，可一键应用到一份干净的上游快照，得到可构建的 EGUI SDK 仓库（仅保留 Miuix 基线 + `:egui` Compose SDK + `:egui-native` View SDK，**不含 Demo / 示例 app**）。

- 包内保留可读源文件：`overlay/`（所有新增 / 修改文件的完整内容）、`manifest.json`（基线信息、删除清单、overlay 校验和）、`apply_egui_simplification.py`（独立一键脚本）。
- 同时提供可直接分发的压缩包：`EGUI-SIMPLIFY-0.8.0.zip`（内容 = `README.md` + `manifest.json` + `apply_egui_simplification.py` + `overlay/**`）。
- EGUI 仓库内 `tools/check_egui_simplification.py` 会把本包与当前仓库互相校验（manifest 校验和、overlay 与仓库文件逐字节一致、删除项不存在、zip 完整）。

## 1. 上游基线

| 项 | 值 |
| --- | --- |
| 上游仓库 | https://github.com/compose-miuix-ui/miuix |
| 上游 tag | `v0.9.5-rc06` |
| 上游 commit | `5c732e1181e5d7d1d19b36fcd1c93fdc6cc5014e` |
| 上游 `LIBRARY_VERSION` | `0.9.5`（Maven group `top.yukonga.miuix.kmp`） |
| 对应 EGUI 版本 | `0.8.0`（`com.elegantgeek.egui:egui:0.8.0`） |
| overlay 文件数 | 95 |
| 删除文件数 | 20 |

上游 Miuix 只发布到 `v0.9.5-rc06`（`LIBRARY_VERSION` 已为 `0.9.5`），本包以此为固定基线。若上游后续修改了基线文件，脚本会按 `baselineSha256` 报告冲突，需先同步 overlay 再重建本包（见第 5 节）。

## 2. 精简 / 改动内容

### 2.1 导航栏：只保留唯一 `EgNavigationBar`（`:egui`）

删除上游全部导航变体（文件 + 对应测试）：

- `miuix-ui/src/commonMain/.../basic/NavigationBar.kt`（`NavigationBar` / `FloatingNavigationBar` / `NavigationBarItem` / `NavigationBarDisplayMode` 等）
- `miuix-ui/src/commonMain/.../basic/NavigationRail.kt`
- `miuix-ui/src/commonTest/.../NavigationBarItemColorsTest.kt`
- `miuix-glass/src/commonMain/...`: `GlassNavigationBar.kt`、`GlassNavigationBarLayout.kt`、`GlassNavigationIndicator.kt`、`GlassNavigationRail.kt`、`NavigationRailInteraction.kt`
- `miuix-glass/src/commonTest/.../GlassNavigationDragTest.kt`
- `miuix-glass/src/desktopTest/...`: `GlassNavigationActionTest.kt`、`GlassNavigationBarInteractionTest.kt`、`GlassNavigationBlurTest.kt`、`GlassNavigationColorTest.kt`、`GlassNavigationRailBadgeTest.kt`、`GlassNavigationRailInteractionTest.kt`、`GlassNavigationRailTest.kt`

保留 / 新增：

- 唯一对外导航 API：`:egui` 的 `EgNavigationBar(items, selectedIndex, onSelect, modifier, backdrop)` + `EgNavItem`（`egui/.../ext/EgNavigationBar.kt`），底部悬浮玻璃导航栏，参数白名单固定为 5 个；任何宽度都不切换到 Rail / 侧栏。
- 必要基础设施：`miuix-ui` 的 `internal/NavigationBarInsets.kt`（`navigationBarBottomPadding`）；`miuix-glass` 的 `NavigationDragTarget.kt`（拖拽几何）；`miuix-material` 的玻璃材质 / 描边 / 阴影；`GlassTabRow.kt`、`GlassSearchOverlay.kt` 等移除导航变体引用后保留。
- `GlassRecompositionTest.kt` 等保留测试去掉导航用例与无用 import。

### 2.2 固定主题色：默认绿色 `#36D167` + 7 套预设（`:egui`）

- 新增 `egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgTheme.kt`：
  - `enum class EgThemeColor`（`Green #36D167`、`Blue #3482FF`、`Purple #7C4DFF`、`Yellow #FFB21D`、`Orange #FF5722`、`Pink #E91E63`、`Teal #00BCD4`，`Default = Green`、`All = entries`）
  - `enum class EgColorMode { System, Light, Dark }`
  - `fun egThemeColorAt(index: Int): Color`（越界回退默认绿色）
  - `@Composable fun rememberEgThemeController(colorMode, themeColor, isDark)`：始终把 `keyColor = themeColor.color` 作为非空种子传给 `ThemeController`，**不读取系统壁纸动态取色**（`platformDynamicColors` 路径不可达）。
  - `@Composable fun EgTheme(colorMode, themeColor, isDark, textStyles, content)`：固定主题色主题壳，等价 `MiuixTheme(controller = rememberEgThemeController(...))`。
- 原 0.7.x 位于 Demo `egui-app/shared/.../ui/Theme.kt` 的 `KeyColors` / `keyColorFor` / `fixedKeyColorController` / `AppTheme` 已整体删除；固定主题色能力完整迁入 `:egui` 并以 `Eg*` 命名。
- 上游 `ThemeController` 的 `keyColor = null` 动态取色分支不再被 EGUI 使用；Miuix 原源码保持 `top.yukonga.miuix.*` 命名不变。

### 2.3 其他随包携带的 fork 差异（保证应用后可直接构建）

- `:egui` 模块全部源码（`EgPopupDeck`、`EgNavigationBar`、`EgTheme`、`EgEglcPanel`、`EgEgmPanel`、`EgTokens`、手势/几何工具等）与 `module.egui-publication.gradle.kts`。
- `miuix-ui` / `miuix-preference` / `miuix-blur` / `miuix-glass` / `miuix-window` 的 fork 修复（颜色选择器/数字选择器/滑块/Snackbar/BottomSheet/弹窗布局/窗口装饰等）。
- `miuix-squircle` 平铺文件重构（删除 `squircle/internal/AlphaImageBitmap.*`，改用 `SquircleInnerStroke.*` / `SquircleUniforms.*` 等平铺实现，并移除上游 Base64 SDF 烘焙任务）。
- `miuix-icons-symbol` 新增 `InfoFill.kt` 与符号生成工具调整。
- 根构建配置：`settings.gradle.kts`（仅 Miuix 模块 + `:egui` + `:egui-native`，移除 `:example:*` / `:baselineprofile` / `:docs:demo` / `:docs:iconGen`）、`build.gradle.kts`、`gradle.properties`、`gradle/libs.versions.toml`、wrapper 版本、`build-logic`（`BuildConfig.kt` 版本 `0.8.0`、移除 `APPLICATION_*` 与 `GenerateVersionInfoTask.kt`、Spotless ktlint 配置）、`.gitignore`。
- `egui-native`（View 层 UI SDK，独立保留，不依赖 Demo）。

## 3. 一键应用

要求：Python 3（仅标准库），无需安装其他依赖。

```bash
# 0) 取一份干净的上游 0.9.5 快照（已有可跳过）
git clone --branch v0.9.5-rc06 --depth 1 https://github.com/compose-miuix-ui/miuix.git /tmp/miuix-0.9.5

# 1) 解压精简包（或直接使用仓库里的 simplify/ 目录）
unzip EGUI-SIMPLIFY-0.8.0.zip -d /tmp/egui-simplify
cd /tmp/egui-simplify

# 2) 预演（不改文件）：查看将写入/删除/保持不变的文件、冲突
python3 apply_egui_simplification.py /tmp/miuix-0.9.5 --dry-run

# 3) 应用（结束自动校验，任何校验失败均非零退出）
python3 apply_egui_simplification.py /tmp/miuix-0.9.5

# 4) 单独校验（不修改文件）
python3 apply_egui_simplification.py /tmp/miuix-0.9.5 --verify

# 5) 幂等复跑：再次执行应为 write=0 / delete=0，校验仍 PASS
python3 apply_egui_simplification.py /tmp/miuix-0.9.5
```

选项：

| 选项 | 说明 |
| --- | --- |
| `--dry-run` | 只打印计划与冲突，不写任何文件；有冲突时退出码 1 |
| `--verify` | 只校验目标树（overlay 校验和、删除项不存在、唯一导航 API、固定主题色、面板纯 UI、版本/settings 一致、无 Demo），不修改文件 |
| `--force` | 当上游文件内容已变化（既不等于 `baselineSha256` 也不等于 overlay `sha256`）时强制覆盖 / 删除；`egui-app/` 仍拒绝 |
| `--no-verify` | 应用后跳过校验（不推荐） |
| `--quiet` | 减少输出 |

安全与幂等规则：

- 应用前校验包自身完整性（`overlay/**` 必须与 `manifest.json` 的 `sha256` 一致），包被篡改直接退出 2。
- 应用前校验目标是 Miuix `0.9.5` 基线（`BuildConfig.LIBRARY_VERSION=0.9.5`，或已应用 EGUI overlay）。
- 每个 overlay 文件：目标 hash 等于 overlay 视为已应用跳过；等于 `baselineSha256`（新增文件则不存在）则写入；其他情况记为冲突并中止（除非 `--force`）。
- 每个删除项：不存在跳过（幂等）；hash 等于 `baselineSha256` 才删除；其他情况冲突并中止（除非 `--force`）。
- 目标树中若存在 `egui-app/`、`tools/check_i18n.py` 或 `settings.gradle.kts` 仍 include Demo，校验失败。

脚本结束后打印 `PASS: simplification applied and verified`。

## 4. 应用后得到什么

把应用后的目录当作新的 EGUI 仓库内容（覆盖/替换原仓库源码目录后）：

- 模块：10 个 `miuix-*`（`top.yukonga.miuix.*`，Miuix 原名）+ `:egui`（`com.elegantgeek.egui.*` / `Eg*`）+ `:egui-native`（View 层 SDK）。
- 无 `egui-app` / `egui-app:shared` / Demo APK / i18n 工具 / Demo 发布配置。
- 可直接构建 `:egui:assemble`、`:egui:testAndroidHostTest`、`:egui-native:testDebugUnitTest` 与各 `miuix-*` 模块。

## 5. 上游同步 SOP

1. 拉取新的上游 tag；确认 `build-logic/src/main/kotlin/BuildConfig.kt` 的 `LIBRARY_VERSION`。本包锁定 `0.9.5`；升级基线需先改仓库并重建包。
2. 在 EGUI 仓库完成新上游移植后，执行：
   ```bash
   python3 tools/build_egui_simplify.py --upstream /path/to/clean-upstream-miuix
   ```
   它会重新计算 overlay / deletions、写入 `simplify/manifest.json`、刷新 `simplify/overlay/` 并重新生成 `simplify/EGUI-SIMPLIFY-<版本>.zip`（`README.md` 与 `apply_egui_simplification.py` 为手写文件，原样打包）。
3. 在干净上游副本上实测：
   ```bash
   cp -r /path/to/clean-upstream-miuix /tmp/upstream-verify
   python3 simplify/apply_egui_simplification.py /tmp/upstream-verify --dry-run
   python3 simplify/apply_egui_simplification.py /tmp/upstream-verify
   python3 simplify/apply_egui_simplification.py /tmp/upstream-verify   # 幂等复跑
   ```
4. 在 EGUI 仓库运行 `python3 tools/check_egui_simplification.py`（同时校验仓库本身、精简包与仓库互相一致、zip 完整性）。
5. 发布时把 `simplify/EGUI-SIMPLIFY-<版本>.zip` 作为 Release 资产（见根 `README.md` / 发布说明）。

## 6. 与仓库门禁的互相校验

`tools/check_egui_simplification.py` 会检查：

- `simplify/manifest.json`、`overlay/**`、`EGUI-SIMPLIFY-<版本>.zip` 均存在，zip 内每个条目与包内文件逐字节一致；
- `simplify/overlay/<path>` 与仓库对应文件逐字节一致（仓库是精简包的超集，缺一个都不行）；
- 删除清单中的路径在仓库中都不存在；
- 导航变体 token 在 `miuix-ui` / `miuix-glass` / `:egui` 源码中清零；
- `EgNavigationBar` 参数白名单、`EgTheme` 固定主题色、`EgEglcPanel` / `EgEgmPanel` 纯 UI、版本与文档四副本一致；
- 仓库无 Demo 残留（无 `egui-app/`、`settings.gradle.kts` 不含 Demo、无 `tools/check_i18n.py`）。

> 本文件由 EGUI 维护；精简包的权威数据是 `manifest.json` 与 `overlay/`，请勿手工改动这两者，使用 `tools/build_egui_simplify.py` 重新生成。
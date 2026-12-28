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

`miuix-core`、`miuix-material`、`miuix-squircle`、`miuix-icons-symbol`、`miuix-ui`、`miuix-blur`、`miuix-glass`。

## 2. 依赖坐标

`egui-android` 的 POM / module 声明：

- `top.yukonga.miuix.kmp:miuix-ui:@@MIUIX_VERSION@@`（api）
- `top.yukonga.miuix.kmp:miuix-blur:@@MIUIX_VERSION@@`（api）
- `top.yukonga.miuix.kmp:miuix-glass:@@MIUIX_VERSION@@`（api）
- `top.yukonga.miuix.kmp:miuix-icons-symbol:@@MIUIX_VERSION@@`（runtime，egui 内部关闭按钮使用 Miuix Close1 图标）
- `org.jetbrains.compose.foundation:foundation:1.13.0`
- `org.jetbrains.kotlin:kotlin-stdlib:2.5.0`

`miuix-*-android` 之间的传递依赖（`miuix-core-android`、`miuix-squircle-android`、`miuix-material-android`、`miuix-icons-symbol-android` 等）全部在包内 `@@MIUIX_VERSION@@` 目录中，因此宿主只需一个本地仓库即可解析。

其余第三方依赖（AndroidX、Jetpack Compose、Material Color Utilities、NavigationEvent 等）由宿主的 `google()` / `mavenCentral()` 解析。

## 3. 0.18.0 SDK 要点

- **牌堆：上滑只滚卡片内容**：卡身上滑绝不移动整卡、绝不切换队列、绝不关闭；纵向事件全部放行给卡内正文 `verticalScroll`，rows 多时可上下滚动，底部 Cancel / Confirm 固定卡底。
- **牌堆：竖版卡牌比例**：`EgTokens.PopupCardAspectRatio = 0.70f`（宽/高，扑克牌比例），卡片做长；背景堆叠卡同尺寸缩放。
- **牌堆：关闭按钮**：顶卡右上角 `GlassIconButton`（30dp、半透明红 `0x66FF5A52`、macOS 窗口关闭语义）+ Miuix `MiuixIcons.Symbol.Close1` 白色 X，点击执行 `card.onCancel()` + 永久关闭；横条纯装饰且 `HANDLE` 区域 PASSIVE 放行按钮；关闭 API 为 internal，宿主只保留 `push` / 左右横滑循环 / 返回键。
- **牌堆：左右切卡**：右滑顶卡推出、栈内上张抬升；左滑顶卡冻结、底部活跃卡从右侧屏外 Q 弹覆盖拉回；循环队列 `[A,B,C] → [C,A,B]`；关闭永久移出；全部销毁后 `nextId=1` 重新编号。
- **完整上游 Miuix + EGUI 插件层**：同一仓库内 Miuix 10 个模块与上游 0.9.5 逐文件一致；`:egui` 只依赖 / 封装 Miuix，做加法，不改 Miuix 源码。
- **内置中英文**：`EgLanguage` / `LocalEgLanguage` / `EgLanguageProvider` / `EgStrings`；`EgTheme(language = ...)` 切换，面板 `texts` 可省略默认取内置中英文，弹窗默认取消/确认自动本地化。
- **所有弹窗只走 EgPopupDeck**：SDK 自身仅 `EgPopupDeck` 提供弹窗 UI（无 GlassDialog / AlertDialog）。
- **固定主题色（默认绿色 `#36D167`）**：`EgTheme` / `rememberEgThemeController` / `EgThemeColor` / `EgColorMode`；7 套预设，不走系统壁纸动态取色。
- **默认底部悬浮玻璃导航栏**：`EgNavigationBar(items, selectedIndex, onSelect, modifier, backdrop)` + `EgNavItem`。
- **Tab 切页转场**：`EgTabContent(selectedIndex, modifier, content)`，不透明整页平移 + 旧页 1/4 视差 + 缩放退后约 300ms，无淡变 / 黑闪 / 重影。
- **程序化展开**：`expandTop()` / `collapseExpanded()` / 返回键；横条上滑展开已移除。
- **纯 UI 面板**：`EgEglcPanel` 与 `EgEgmPanel` 的状态、回调与文案全部由宿主注入，不包含任何 IO / 网络 / 进程调用。

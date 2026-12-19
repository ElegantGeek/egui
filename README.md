# EGUI — Elegant Geek UI

EGUI 是以 [Miuix](https://github.com/compose-miuix-ui/miuix)（Apache-2.0）为基线的**独立硬分叉**项目。
本仓库为独立 git 仓库（不再跟踪 upstream），保留 Miuix 库源码（包名 `top.yukonga.miuix.*` 不变，遵守 Apache-2.0 版权与许可声明），
并在其上叠加 EGUI 自己的应用与扩展层。

## 模块结构

| 模块 | 说明 |
| --- | --- |
| `miuix-core` / `miuix-ui` / `miuix-preference` / `miuix-material` / `miuix-blur` / `miuix-glass` / `miuix-squircle` / `miuix-icons-symbol` / `miuix-nav` / `miuix-window` | Miuix 源码（硬分叉基线，基本保持原样；内部包名 `top.yukonga.miuix.*`） |
| `build-logic` | Gradle 约定插件（版本：AGP 9.5.3 / Kotlin 2.5.0 / Compose 1.13 / compileSdk·targetSdk 37 / minSdk 26 / JDK 21 toolchain） |
| `egui-app` | 主 App（源 Miuix example:android）。`applicationId = namespace = com.elegantgeek.egui.app`，应用名 **EGUI**，版本 0.2.1 (3)，原全部组件 demo 保留，并自然融入 EGUI 扩展组件与弹出式卡片演示；全界面支持简体中文 / English 双语切换 |
| `egui-app:shared` | 主 App 的共享 UI 源码（源 example:shared，仅保留 Android 目标） |
| `egui-native` | Elegant Geek UI 原生 View 框架（`com.elegantgeek.egui`，类前缀 `Eg*`，纯 Kotlin + 原生 View），完整保留源码、单元测试、docs 与 NOTICE |
| `egui-ext` | EGUI 自有 Compose + Miuix 扩展（`com.elegantgeek.egui.ext`，KMP 库）：设计 token 映射、EgPalette/EguiTheme、EGUI 风格组件（分组卡 / 设置行 / 开关行 / 操作栏等）与 `EgPopupDeck` 弹出式卡片牌堆系统 |
| `docs/` | 上游文档（参考用；`docs/demo`、`docs/iconGen` 等非 Android 模块已移除） |

已移除用不到的桌面 / Web / macOS / iOS 示例模块与 baselineprofile 模块。

## EGUI 扩展能力（0.2.1）

不再单独开「EGUI」分页——EGUI 风格组件直接融入 Home / Button / Switch 等现有 demo 页面：

- **弹出式卡片牌堆（`egui-ext` 的 `EgPopupDeck`）**：Compose + Miuix 实现。点击触发按钮卡片弹出（spring 缩放 + 上移 + 淡入，背景模糊遮罩），28dp 大圆角，顶部拖拽把手、标题/副标题与右上角关闭按钮，可滚动正文行，底部悬浮 Cancel / Confirm 药丸按钮条。支持多张叠成牌堆（后层逐层缩放）、左滑关闭、右滑切换到牌堆底部、点遮罩收起、关闭最上 / 全部关闭。
- **EGUI 风格组件**：`EgSectionCard` / `EgGroupCard` / `EgSettingRow` / `EgSwitchRow` / `EgActionBar` / `EgInfoCard` / `EgStatusDot` 等，已接入 Home（弹出卡片演示）、Button（药丸按钮条）、Switch（EGUI 风格行）等页面。
- **中英双语**：`i18n/I18n.kt` 内置 `tr(en, zh)` 与完整中英词典/模板规则；`App(...)` 组合最前通过 `applyAppLanguage(appState.language)` 写入 `EgLocale.isChinese`，设置页提供「跟随系统 / 简体中文 / English」切换，立即生效并持久化（SharedPreferences）。`Follow System` 读取 `Resources.getSystem().configuration.locales[0]`，系统 locale 变化时重建解析。
- **自动化校验**：`python3 tools/check_i18n.py` 审计全部 `tr(...)` 词典覆盖（0 缺失 / 0 空 zh / 0 残留硬编码中文）；`egui-app` 含 JVM 单测 `I18nTest` 验证 `tr` 中英输出、`applyAppLanguage` 赋值链路与 SYSTEM 解析。
- **已移除**：星芒玻璃球（`EgStarBall`、`EgNativeInterop` 星芒球封装及所有 UI 展示）。`egui-native` 原生 View 框架源码与单元测试保留（含与 Dock 耦合的绘制），但不在 app UI 中暴露。

## 构建

```bash
export JAVA_HOME=/home/user/egui-build/jdk21
export GRADLE_USER_HOME=/home/user/egui-build/gradle-home
export ANDROID_HOME=/home/user/android-sdk
./gradlew :egui-app:assembleRelease --no-daemon --console=plain
```

`local.properties` 中配置 `sdk.dir` 与签名（`KEYSTORE_PATH`/`KEYSTORE_PASS`/`KEY_ALIAS`/`KEY_PASSWORD`，keystore 别名 `egui`）。
签名密钥与构建缓存放在仓库外 `/home/user/egui-build/`，不入库。

## 许可证与来源

- 根 `LICENSE`：Apache License 2.0（Miuix 上游及本分叉）；各源文件保留原版权/SPDX 头。
- `egui-native/NOTICE.md` 与 `egui-native/docs/`：Elegant Geek UI 来源说明与设计文档。
- 关于页「License / Third Party Licenses」保留第三方开源许可声明。

# EGUI — Elegant Geek UI

EGUI 是以 [Miuix](https://github.com/compose-miuix-ui/miuix)（Apache-2.0）为基线的**独立硬分叉**项目。
本仓库为独立 git 仓库（不再跟踪 upstream），保留 Miuix 库源码（包名 `top.yukonga.miuix.*` 不变，遵守 Apache-2.0 版权与许可声明），
并在其上叠加 EGUI 自己的应用与扩展层。

## 模块结构

| 模块 | 说明 |
| --- | --- |
| `miuix-core` / `miuix-ui` / `miuix-preference` / `miuix-material` / `miuix-blur` / `miuix-glass` / `miuix-squircle` / `miuix-icons-symbol` / `miuix-nav` / `miuix-window` | Miuix 源码（硬分叉基线，基本保持原样；内部包名 `top.yukonga.miuix.*`） |
| `build-logic` | Gradle 约定插件（版本：AGP 9.5.3 / Kotlin 2.5.0 / Compose 1.13 / compileSdk·targetSdk 37 / minSdk 26 / JDK 21 toolchain） |
| `egui-app` | 主 App（源 Miuix example:android）。`applicationId = namespace = com.elegantgeek.egui.app`，应用名 **EGUI**，版本 0.4.3 (9)，原全部组件 demo 保留，并自然融入 EGUI 扩展组件与弹出式卡片演示；全界面支持简体中文 / English 双语切换 |
| `egui-app:shared` | 主 App 的共享 UI 源码（源 example:shared，仅保留 Android 目标） |
| `egui-native` | Elegant Geek UI 原生 View 框架（`com.elegantgeek.egui`，类前缀 `Eg*`，纯 Kotlin + 原生 View），完整保留源码、单元测试、docs 与 NOTICE |
| `egui-ext` | EGUI 自有 Compose + Miuix 扩展（`com.elegantgeek.egui.ext`，KMP 库）：设计 token 映射、EgPalette/EguiTheme、EGUI 风格组件（分组卡 / 设置行 / 开关行 / 操作栏等）与 `EgPopupDeck` 弹出式卡片牌堆系统 |
| `docs/` | 上游文档（参考用；`docs/demo`、`docs/iconGen` 等非 Android 模块已移除） |

已移除用不到的桌面 / Web / macOS / iOS 示例模块与 baselineprofile 模块。

## EGUI 扩展能力

不再单独开「EGUI」分页——EGUI 风格组件直接融入 Home / Button / Switch 等现有 demo 页面：

- **弹出式卡片牌堆（`egui-ext` 的 `EgPopupDeck`）**：Compose + Miuix 实现。点击触发按钮卡片弹出（spring 缩放 + 上移 + 淡入，背景模糊遮罩），28dp 大圆角，顶部拖拽小横条、标题/副标题、序号徽标；已彻底移除右上角圆形清除/关闭按钮，可滚动正文行，底部悬浮 Cancel / Confirm 药丸按钮条。
  - 多张叠放：顶部浮层工具条显示「牌堆 N 张 · 顶卡 #k」，提供「再叠一张 / 关闭最上 / 全部关闭」；新卡 push 时旧卡 spring 沉到后台（每层缩放 −6.5%、下移 +24dp、左右交错 ±5dp、压暗 12%、旋转 ±1.7°/层、阴影递减），关闭顶卡后下一张逆向 spring 浮回前景。
  - 顶部横条上拉：0.4.3 起改为**同一张卡片连续等比放大铺满屏幕**：以顶卡实际 host-local 几何为起点，`scale = 1 + (coverScale-1)*progress`（`coverScale=max(屏宽/卡宽, 屏高/卡高)`，`scaleX==scaleY` 无任何非等比拉伸），卡片中心线性移到宿主中心、圆角随进度收到 0；展开层由同一 `EgPopupCardContent` 构成、不透明 `alpha=1`，不再另起上推层、整卡淡入、也不再把底层牌堆上移缩小淡出；拖动中 `handProgress` 直接驱动放大，松手 ≥30% 或上拉 >900dp/s 平滑放大到满屏，未达阈值 spring 缩回；进度 ≥0.92 启用正文滚动与按钮，「收起」按钮在屏幕空间顶部淡入，返回键/收起按钮收起，展开态调度器 PASSIVE。44dp 触控区、190dp 满进度与单一宿主 Initial-pass 调度器/HANDLE 路由保留。
  - 关闭手势：返回键只关闭最上层一张（`dismissTop`），无卡片时交还系统；在卡片除顶部横条外的区域上滑关闭当前卡（位移 + 淡出 + 下一张浮回）；Cancel / Confirm / 工具条保持关闭顶卡语义。
  - 点空白：永远收起整副堆叠（隐藏，不销毁数据）；再次点空白按原内容与顺序恢复，可反复切换。
  - 顶卡任意位置横滑切卡：在当前顶卡（Card）范围内任意位置左右滑动即可切换——左滑 = 下一张（forward），右滑 = 上一张并恢复历史卡片（closed）；维护 cards / closed / forward 严格单一归属历史，`leaving` 仅作退场动画旁路且每条记录带单调递增代次 token，旧退场计时器晚到不会误删/误改已恢复卡；渲染按 id 去重、预览层排除仍在退场的同卡、深度压暗改用卡面颜色而非整卡 layer alpha，横滑拖动/切卡期间牌堆与 active 卡始终不透明，避免半透明闪烁、叠影与重复 key 闪退。与卡身上滑关闭在同一宿主级单调度器里按主轴仲裁：down 不消费（卡内按钮可点），越过 touchSlop 后 `|dx|>=|dy|` 横向优先认领切卡，纵向向上则走卡身上滑关闭，轻点/按钮不影响；顶部横条默认纵向向上展开，若首次明显位移为横向则复位横条转横滑。两端无卡时走阻尼 overscroll（34dp）+ 弹性回弹；`EgPopupDeckDebug` 在 down 分类、横滑认领 `claim-swipe s=… d=…`、release 输出 `egui-popup-deck` 日志便于 logcat 验证。
- **EGUI 风格组件**：`EgSectionCard` / `EgGroupCard` / `EgSettingRow` / `EgSwitchRow` / `EgActionBar` / `EgInfoCard` / `EgStatusDot` 等，已接入 Home（弹出卡片演示）、Button（药丸按钮条）、Switch（EGUI 风格行）等页面。
- **中英双语**：`i18n/I18n.kt` 内置 `tr(en, zh)` 与完整中英词典/模板规则；`App(...)` 组合最前通过 `applyAppLanguage(appState.language)` 写入 `EgLocale.isChinese`，设置页提供「跟随系统 / 简体中文 / English」切换，立即生效并持久化（SharedPreferences）。`Follow System` 读取 `Resources.getSystem().configuration.locales[0]`，系统 locale 变化时重建解析。
- **自动化校验**：`python3 tools/check_i18n.py` 审计全部 `tr(...)` 词典覆盖（892 调用 / 576 词条 + 23 模板规则；0 缺失 / 0 空 zh / 0 残留硬编码中文 / 0 裸英文 UI 字面量）；`egui-app` 含 JVM 单测 72 测：`I18nTest` 7 测，`PopupDeckTest` 9 测，`PopupExpandGestureTest` 8 测，`PopupEdgeGestureTest` 6 测，`PopupDeckTouchRouterTest` 12 测，`PopupDeckEdgeRouterTest` 15 测，`PopupDeckStressTest` 9 测（快速往返回归、旧 token 晚到、重复恢复、800 步随机序列归属守恒），`PopupExpandScaleTest` 6 测（p=0 与卡重合、p=1 宽高同时覆盖且等比、单调、不同屏比例与越界裁剪）；`egui-native` 保留 55 测。
- **应用图标**：不打包自定义 launcher 图标，改用 Android 系统默认图标；About 页仅保留标题与版本信息。
- **已移除**：原悬浮球/星形装饰组件已从 `egui-native`、`egui-ext`、demo UI 与文档中彻底删除；`egui-native` 的 Dock 改为无球胶囊、CardDeck 改为舞台居中展开，剩余单元测试（55 测）保留并通过。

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

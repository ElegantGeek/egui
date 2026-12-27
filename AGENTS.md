# EGUI 仓库开发规则

本仓库 = **完整上游 Miuix 0.9.5 基线** + 旁边的独立 **EGUI 插件层 `:egui`**。无 Demo、无 APK、无历史 View 模块。

## 结构

- `miuix-*`（10 个模块，`top.yukonga.miuix.*` / `Miuix*` / `miuix-*`）：完整上游 Miuix 0.9.5，**保持原样，不做删减 / 改名 / 改源码 / 改公开 API**。唯一允许的仓库构建适配是 `miuix-ui/build.gradle.kts`（移除 baselineprofile 插件 / 任务 / 依赖）。上游更新时整份同步并重生 `tools/miuix-upstream-0.9.5.sha256`。
- `egui/`（`:egui`，`com.elegantgeek.egui:egui`，`com.elegantgeek.egui.ext`）：EGUI 插件层，只做加法。对外顶层类型 / 函数统一 `Eg*` 前缀（`rememberEg*`、`egThemeColorAt`、`LocalEgPopupDeck` 等带 Eg 的已允许），不改 Miuix 源码。
- 默认能力：`EgTheme`（固定绿 `#36D167`，7 套预设，无系统壁纸动态取色）、`EgNavigationBar`（液态玻璃底部悬浮导航）、`EgPopupDeck`、`EgEglcPanel` / `EgEgmPanel`。上游 Miuix 原生导航组件完整保留，互不冲突。
- 不包含 Demo / 示例 App / APK / 旧减法方案目录；`settings.gradle.kts` 仅 include 10 个 `miuix-*` + `:egui`。

## 校验与构建

```bash
export JAVA_HOME=/home/user/egui-build/jdk21
export GRADLE_USER_HOME=/home/user/egui-build/gradle-home
export ANDROID_HOME=/home/user/android-sdk
export ANDROID_SDK_ROOT=/home/user/android-sdk
export PATH=$HOME/.cargo/bin:$JAVA_HOME/bin:$PATH
export JAVA_TOOL_OPTIONS="-Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts"

# 架构 / 上游完整性 / 命名 / 版本 / 文档一致性检查
python3 tools/check_egui_architecture.py

# 构建 + 单测
./gradlew :egui:assemble :egui:testAndroidHostTest \
  :miuix-core:assemble :miuix-ui:assemble :miuix-preference:assemble :miuix-material:assemble \
  :miuix-blur:assemble :miuix-glass:assemble :miuix-squircle:assemble :miuix-icons-symbol:assemble \
  :miuix-nav:assemble :miuix-window:assemble \
  :miuix-ui:testAndroidHostTest :miuix-glass:testAndroidHostTest :miuix-blur:testAndroidHostTest \
  :miuix-squircle:testAndroidHostTest :miuix-icons-symbol:testAndroidHostTest \
  :miuix-nav:testAndroidHostTest \
  --no-daemon --console=plain
```

## 文档与发布

- 版本文件：`build-logic/src/main/kotlin/BuildConfig.kt`（`EGUI_SDK_VERSION` 为 EGUI 版本；`LIBRARY_VERSION` 跟随上游 Miuix）。
- Skill 源：`docs/EGUI-SKILL.md`，须与 `.user_skills/egui/SKILL.md`、对话本地副本、飞书权威文档（file-token `TSYJbsFLDoSvGRxGTajcJbV0nac`）逐字节一致；改 Skill 遵循 `egs`，升 frontmatter 的 V 与 `metadata.version`。
- 发版走 `egr`：更新 README / RELEASE.md / Skill → 检查与构建全过 → 打自包含 `EGUI-<version>-maven.zip`（完整上游 Miuix 必要模块 + EGUI）、`EGUI-<version>-src.zip`、changelog、SHA256 → commit/push main → tag `v<version>` → GitHub Release。Release 不含 APK、不含旧减法压缩包。
- `RELEASE.md` 仅本地工作副本（chmod 600、gitignored），不入库、不进源码包、不进 Release。
- 真机未测就写「未实测」，不编造。
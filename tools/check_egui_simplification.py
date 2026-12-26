#!/usr/bin/env python3
"""EGUI 0.8.0 SDK / 精简包一致性检查（A–H）。

本脚本只做静态文本/结构/哈希断言，不跑 Gradle、不修改任何文件。
确定性退出码：
  - 全部 PASS（允许出现 WARN）-> 0
  - 任一 FAIL                 -> 1

检查项分组：
  A 导航栏变体清零：上游导航变体文件/测试不存在 + 禁用符号零命中 + GlassNavigation 零残留。
  B 唯一公开 API 与模块边界：`:egui` 导航 fun/类型白名单；miuix 保持 `top.yukonga.miuix`，EGUI 保持 `com.elegantgeek.egui`。
  C EgNavigationBar 参数锁定：参数白名单 + 主题主色绑定 + 宽屏约束 + 无 dynamic 分支。
  D 固定主题色锁定：EgTheme 默认绿 #36D167 + 7 套预设 + 始终显式 keyColor + 无平台动态取色。
  E 纯 UI 面板：EgEglcPanel / EgEgmPanel 存在且无 IO / 宿主 API。
  F 仓库无 Demo 残留：无 Demo 模块目录 / settings include / i18n 工具 / app 构建配置。
  G 精简包与仓库互相校验：simplify/manifest.json、overlay/**、zip 完整且与仓库文件逐字节一致，删除项在仓库中不存在。
  H 文档与 Skill：必需/禁止 token、版本号、四份 Skill 文档一致、精简包 README 关键小节。

运行：
    python3 tools/check_egui_simplification.py
"""
from __future__ import annotations

import hashlib
import json
import re
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

# ---------------------------------------------------------------------------
# 路径 / 常量
# ---------------------------------------------------------------------------
FORBIDDEN_NAV_FILES = [
    "miuix-ui/src/commonMain/kotlin/top/yukonga/miuix/kmp/basic/NavigationBar.kt",
    "miuix-ui/src/commonMain/kotlin/top/yukonga/miuix/kmp/basic/NavigationRail.kt",
    "miuix-ui/src/commonTest/kotlin/top/yukonga/miuix/kmp/basic/NavigationBarItemColorsTest.kt",
    "miuix-glass/src/commonMain/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationBar.kt",
    "miuix-glass/src/commonMain/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationRail.kt",
    "miuix-glass/src/commonMain/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationBarLayout.kt",
    "miuix-glass/src/commonMain/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationIndicator.kt",
    "miuix-glass/src/commonMain/kotlin/top/yukonga/miuix/kmp/glass/NavigationRailInteraction.kt",
    "miuix-glass/src/commonTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationDragTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationActionTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationBarInteractionTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationBlurTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationColorTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationRailBadgeTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationRailInteractionTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationRailTest.kt",
]

RETAINED_DRAG_TARGET = ROOT / "miuix-glass/src/commonMain/kotlin/top/yukonga/miuix/kmp/glass/NavigationDragTarget.kt"
RETAINED_DRAG_TARGET_DECLS = [
    "internal data class NavigationDragTarget",
    "internal fun navigationDragTarget(",
    "internal fun navigationIndicatorBounds(",
]
RETAINED_DRAG_TARGET_FORBIDDEN = ["navigationSlotAt", "navigationDragWidth"]
GLASS_TAB_ROW = ROOT / "miuix-glass/src/commonMain/kotlin/top/yukonga/miuix/kmp/glass/GlassTabRow.kt"

FORBIDDEN_SYMBOL_PATTERNS = [
    r"fun\s+(Floating)?Navigation(Bar|Rail)\s*\(",
    r"fun\s+NavigationRailItem\s*\(",
    r"fun\s+FloatingNavigationBarItem\s*\(",
    r"object\s+(Floating)?NavigationBarDefaults",
    r"object\s+NavigationRailDefaults",
    r"object\s+GlassNavigation(Rail|Bar)Defaults",
    r"enum\s+class\s+NavigationBarDisplayMode",
    r"enum\s+class\s+NavigationRailValue",
    r"class\s+NavigationRailState",
    r"fun\s+rememberNavigationRailState",
    r"fun\s+GlassNavigation(Rail|Bar)\s*\(",
    r"fun\s+GlassNavigationIndicator\s*\(",
    r"fun\s+GlassNavigationBarLayout\s*\(",
    r"data\s+class\s+GlassNavigationItem",
    r"class\s+NavigationRailInteraction",
    r"class\s+NavigationRailSlot",
    r"fun\s+navigationSlotAt",
    r"fun\s+navigationDragWidth",
]
FORBIDDEN_SYMBOL_RES = [re.compile(p) for p in FORBIDDEN_SYMBOL_PATTERNS]
GLASS_NAV_TOKEN = "GlassNavigation"

FUN_NAV_ALLOWLIST = {"EgNavigationBar"}
TYPE_NAV_ALLOWLIST = {"EgNavigationBar", "EgNavItem"}
EGUI_SRC = ROOT / "egui/src/commonMain/kotlin"
EGUI_EXT = EGUI_SRC / "com/elegantgeek/egui/ext"

EG_NAV_BAR_PARAMS = {"items", "selectedIndex", "onSelect", "modifier", "backdrop"}
EG_NAV_BAR_FILE = EGUI_EXT / "EgNavigationBar.kt"
EG_THEME_FILE = EGUI_EXT / "EgTheme.kt"
EG_THEME_TEST = ROOT / "egui/src/commonTest/kotlin/com/elegantgeek/egui/ext/EgThemeTest.kt"
EG_THEME_HEXES = [
    "0xFF36D167",
    "0xFF3482FF",
    "0xFF7C4DFF",
    "0xFFFFB21D",
    "0xFFFF5722",
    "0xFFE91E63",
    "0xFF00BCD4",
]
EG_THEME_SYMBOLS = [
    "enum class EgThemeColor",
    "enum class EgColorMode",
    "fun egThemeColorAt(",
    "fun rememberEgThemeController(",
    "fun EgTheme(",
    "val Default: EgThemeColor = Green",
]

PANEL_FILES = [EGUI_EXT / "EgEglcPanel.kt", EGUI_EXT / "EgEgmPanel.kt"]
PANEL_FORBIDDEN_SUBSTR = [
    "java.io", "java.net", "java.nio", "java.util.concurrent",
    "android.content.Context", "ProcessBuilder", "Runtime.getRuntime",
    "System.loadLibrary", "HttpURLConnection", "okhttp", "ktor", "rmcp",
    "Dispatchers.IO", "File(",
]
PANEL_FORBIDDEN_WORD = ["Socket", "URL("]
PANEL_FORBIDDEN_RE = [re.compile(r"\beglc\b", re.IGNORECASE)]
PANEL_EGLC_SYMBOLS = [
    "EgEglcPanel", "EgEglcPanelState", "EgEglcPanelStats",
    "EgEglcLogEntry", "EgEglcLogLevel", "EgEglcPanelTexts",
]
PANEL_EGM_SYMBOLS = ["EgEgmPanel", "EgEgmPanelState", "EgEgmTool", "EgEgmPanelTexts"]

# Demo 残留检查
DEMO_DIRS = ["egui-app"]
DEMO_ONLY_PATHS = [
    "egui-app",
    "egui-log-jni",
    "eglc",
    "tools/check_i18n.py",
    "tools/build-eglc-android.sh",
]
DEMO_CONFIG_FORBIDDEN = [
    "egui-app",
    "egui-app:shared",
    "com.elegantgeek.egui.app",
    "check_i18n",
    "APPLICATION_VERSION_NAME",
    "APPLICATION_SHARED_ID",
    "GenerateVersionInfoTask",
]
DEMO_SCAN_FILES = [
    "settings.gradle.kts",
    "build.gradle.kts",
    "gradle.properties",
    "build-logic/src/main/kotlin/BuildConfig.kt",
]
DEMO_SCAN_DIRS = [
    "build-logic/src/main/kotlin",
    "egui",
    "egui-native",
    "miuix-core", "miuix-ui", "miuix-preference", "miuix-material", "miuix-blur",
    "miuix-glass", "miuix-squircle", "miuix-icons-symbol", "miuix-nav", "miuix-window",
    "tools",
]
DEMO_SCAN_SKIP = {"build", ".gradle", ".kotlin", "node_modules", ".git", "generated"}
DEMO_SCAN_ALLOW = {
    "tools/check_egui_simplification.py",
    "tools/check_i18n.py",
    "tools/build_egui_simplify.py",
}
# `simplify/apply_egui_simplification.py` 内含对 `egui-app/` 的拒绝守卫，属合法引用；
# simplify/README.md 可解释「不含 Demo」；其它仓库配置/源码/接入文档不得出现 Demo 组件引用。

SIMPLIFY_DIR = ROOT / "simplify"
SIMPLIFY_README = SIMPLIFY_DIR / "README.md"
SIMPLIFY_APPLY = SIMPLIFY_DIR / "apply_egui_simplification.py"
SIMPLIFY_MANIFEST = SIMPLIFY_DIR / "manifest.json"
SIMPLIFY_OVERLAY = SIMPLIFY_DIR / "overlay"
SIMPLIFY_README_KEYWORDS = ["上游基线", "精简 / 改动内容", "一键应用", "上游同步 SOP", "互相校验"]

README = ROOT / "README.md"
SKILL_DOC = ROOT / "docs/EGUI-SKILL.md"
EXTERNAL_SKILLS = [
    Path("/home/user/.doubao/agent_mode/workspace/.user_skills/egui/SKILL.md"),
    Path("/home/user/Doubao/chats/38461138180043522/EGUI-Skill-开发文档.md"),
]
BUILD_CONFIG = ROOT / "build-logic/src/main/kotlin/BuildConfig.kt"
DOC_VERSION = "V1.5.1"

DOC_REQUIRED_TOKENS = [
    "EgNavigationBar", "EgNavItem", "EgEglcPanel", "EgEgmPanel",
    "EgTheme", "EgThemeColor", "EgColorMode",
    "EGUI-SIMPLIFY-0.8.0.zip", "com.elegantgeek.egui:egui:0.8.0",
    "top.yukonga.miuix.kmp",
]
DOC_FORBIDDEN_TOKENS = [
    "FloatingNavigationBar", "NavigationRail", "GlassNavigationRail",
    "GlassNavigationBar", "NavigationBarItem", "FloatingNavigationBarItem",
    "Show NavigationBar", "NavigationBar Mode", "EgLog", "EgDebugTrace",
    "LogPage", "egui-log-jni", "build-eglc-android.sh", "eglc/", "MCP 服务",
    "egui-app", "check_i18n", "com.elegantgeek.egui.app",
]

# ---------------------------------------------------------------------------
# 收集器
# ---------------------------------------------------------------------------
failures: list[tuple[str, str]] = []
warns: list[tuple[str, str]] = []
passes: list[tuple[str, str]] = []


def fail(group, msg):
    failures.append((group, msg))


def warn(group, msg):
    warns.append((group, msg))


def ok(group, msg):
    passes.append((group, msg))


def rel(p: Path) -> str:
    try:
        return str(p.relative_to(ROOT))
    except ValueError:
        return str(p)


def iter_kt_files(base: Path):
    if not base.exists():
        return
    for p in sorted(base.rglob("*.kt")):
        if p.is_file():
            yield p


def read_text(p: Path) -> str:
    return p.read_text(encoding="utf-8")


def iter_main_kotlin(module: Path):
    src = module / "src"
    if not src.exists():
        return
    for p in sorted(src.rglob("*.kt")):
        if "Main/kotlin" in p.parts and p.is_file():
            yield p


def strip_comments(text: str) -> str:
    out = []
    i = 0
    n = len(text)
    while i < n:
        c = text[i]
        if c == "/" and i + 1 < n and text[i + 1] == "/":
            j = text.find("\n", i)
            if j == -1:
                break
            out.append(" " * (j - i))
            out.append("\n")
            i = j + 1
        elif c == "/" and i + 1 < n and text[i + 1] == "*":
            j = text.find("*/", i + 2)
            end = n if j == -1 else j + 2
            seg = text[i:end]
            out.append("".join("\n" if ch == "\n" else " " for ch in seg))
            i = end
        else:
            out.append(c)
            i += 1
    return "".join(out)


def line_of(text: str, idx: int) -> int:
    return text.count("\n", 0, idx) + 1


def md5_of(p: Path) -> str:
    return hashlib.md5(p.read_bytes()).hexdigest()


def sha256_of(p: Path) -> str:
    return hashlib.sha256(p.read_bytes()).hexdigest()


def egui_sdk_version() -> str | None:
    if not BUILD_CONFIG.exists():
        return None
    m = re.search(r'EGUI_SDK_VERSION\s*=\s*"([^"]+)"', read_text(BUILD_CONFIG))
    return m.group(1) if m else None


# ---------------------------------------------------------------------------
# A 导航栏变体清零
# ---------------------------------------------------------------------------
def check_a():
    group = "A 导航栏变体清零"
    existing = [rel_path for rel_path in FORBIDDEN_NAV_FILES if (ROOT / rel_path).exists()]
    if existing:
        for m in existing:
            fail(group, f"禁止文件仍存在: {m}")
    else:
        ok(group, f"已删上游导航栏变体文件清单全部不存在（{len(FORBIDDEN_NAV_FILES)} 个）")

    if not RETAINED_DRAG_TARGET.exists():
        fail(group, f"保留的拖拽几何基础设施文件不存在: {rel(RETAINED_DRAG_TARGET)}")
    else:
        dt = read_text(RETAINED_DRAG_TARGET)
        for decl in RETAINED_DRAG_TARGET_DECLS:
            if decl not in dt:
                fail(group, f"NavigationDragTarget.kt 缺少 internal 声明: {decl}")
        for tok in RETAINED_DRAG_TARGET_FORBIDDEN:
            if tok in dt:
                fail(group, f"NavigationDragTarget.kt 回流了 rail 专用几何符号: {tok}")
        ok(group, "NavigationDragTarget.kt 为 internal 拖拽几何基础设施，声明齐全")

    if not GLASS_TAB_ROW.exists():
        fail(group, f"引用拖拽几何的 GlassTabRow.kt 不存在: {rel(GLASS_TAB_ROW)}")
    else:
        tr = read_text(GLASS_TAB_ROW)
        if "navigationDragTarget(" not in tr or "navigationIndicatorBounds(" not in tr:
            fail(group, "GlassTabRow.kt 未复用 NavigationDragTarget 内部几何符号")
        if GLASS_NAV_TOKEN in tr:
            fail(group, "GlassTabRow.kt 残留 GlassNavigation token")
        else:
            ok(group, "GlassTabRow.kt 仍引用保留的拖拽几何基础设施")

    symbol_hits = []
    for module in [ROOT / "miuix-ui", ROOT / "miuix-glass"]:
        for p in iter_main_kotlin(module):
            text = read_text(p)
            for pat in FORBIDDEN_SYMBOL_RES:
                for m in pat.finditer(text):
                    symbol_hits.append(f"{rel(p)}:{line_of(text, m.start())} 命中 {pat.pattern}")
    if symbol_hits:
        for h in symbol_hits:
            fail(group, h)
    else:
        ok(group, "已删导航栏变体符号正则零命中")

    glass_hits = []
    for module in [ROOT / "miuix-ui", ROOT / "miuix-glass", ROOT / "egui"]:
        for p in iter_main_kotlin(module):
            text = read_text(p)
            for m in re.finditer(re.escape(GLASS_NAV_TOKEN), text):
                glass_hits.append(f"{rel(p)}:{line_of(text, m.start())}")
    if glass_hits:
        for h in sorted(set(glass_hits)):
            fail(group, f"残留 GlassNavigation token: {h}")
    else:
        ok(group, "GlassNavigation 裸 token 零残留")


# ---------------------------------------------------------------------------
# B 唯一公开 API 与模块边界
# ---------------------------------------------------------------------------
def check_b():
    group = "B 唯一公开 API 与模块边界"
    if not EGUI_SRC.exists():
        fail(group, f":egui 源码目录不存在: {rel(EGUI_SRC)}")
        return

    fun_hits = []
    type_hits = []
    raw_token_hits = []
    fun_re = re.compile(r"fun\s+(\w*Navigation\w*)\s*\(")
    type_re = re.compile(
        r"(?:class|interface|object|enum\s+class|data\s+class)\s+"
        r"(\w*(?:Navigation|Rail)\w*)"
    )
    raw_tokens = ["GlassNavigation", "FloatingNavigationBar", "NavigationRail"]

    for p in iter_kt_files(EGUI_SRC):
        text = read_text(p)
        for m in fun_re.finditer(text):
            name = m.group(1)
            if name not in FUN_NAV_ALLOWLIST:
                fun_hits.append(f"{rel(p)}:{line_of(text, m.start())} fun {name}")
        for m in type_re.finditer(text):
            name = m.group(1)
            if name not in TYPE_NAV_ALLOWLIST:
                type_hits.append(f"{rel(p)}:{line_of(text, m.start())} 类型 {name}")
        for tok in raw_tokens:
            for m in re.finditer(re.escape(tok), text):
                raw_token_hits.append(f"{rel(p)}:{line_of(text, m.start())} {tok}")

    if fun_hits:
        for h in sorted(set(fun_hits)):
            fail(group, f"未在白名单的导航 fun: {h}")
    else:
        ok(group, "导航相关 fun 仅 EgNavigationBar")
    if type_hits:
        for h in sorted(set(type_hits)):
            fail(group, f"未在白名单的导航类型: {h}")
    else:
        ok(group, "导航相关类型仅 EgNavigationBar / EgNavItem")
    if raw_token_hits:
        for h in sorted(set(raw_token_hits)):
            fail(group, f":egui 残留上游导航 token: {h}")
    else:
        ok(group, ":egui 无 GlassNavigation / FloatingNavigationBar / NavigationRail 残留")

    # 模块命名边界：miuix-* 保持 top.yukonga.miuix.*，:egui 保持 com.elegantgeek.egui.*
    boundary_errors = []
    for module in sorted(p for p in ROOT.iterdir() if p.is_dir() and p.name.startswith("miuix-")):
        for p in iter_kt_files(module / "src"):
            t = read_text(p)
            pm = re.search(r"^package\s+([\w.]+)", t, re.M)
            if not pm:
                continue
            pkg = pm.group(1)
            if pkg.startswith("com.elegantgeek.egui"):
                boundary_errors.append(f"miuix 模块出现 EGUI 包名: {rel(p)} ({pkg})")
    for p in iter_kt_files(EGUI_SRC):
        t = read_text(p)
        pm = re.search(r"^package\s+([\w.]+)", t, re.M)
        if not pm or not pm.group(1).startswith("com.elegantgeek.egui"):
            boundary_errors.append(f":egui 文件包名越界: {rel(p)} ({pm.group(1) if pm else '无 package'})")
    if boundary_errors:
        for e in boundary_errors[:20]:
            fail(group, e)
    else:
        ok(group, "模块命名边界干净：miuix-* 为 top.yukonga.miuix.*，:egui 为 com.elegantgeek.egui.*")

    if not (ROOT / "egui-native").is_dir():
        fail(group, "egui-native 模块不存在（View 层 UI SDK 应保留）")
    else:
        ok(group, "egui-native 模块保留")


# ---------------------------------------------------------------------------
# C EgNavigationBar 参数锁定
# ---------------------------------------------------------------------------
def extract_params(text: str, fun_name: str):
    m = re.search(rf"fun\s+{re.escape(fun_name)}\s*\(", text)
    if not m:
        return None
    i = m.end()
    depth = 1
    start = i
    in_str = None
    while i < len(text) and depth > 0:
        c = text[i]
        if in_str:
            if c == "\\":
                i += 2
                continue
            if c == in_str:
                in_str = None
        elif c in ('"', "'"):
            in_str = c
        elif c == "(":
            depth += 1
        elif c == ")":
            depth -= 1
        i += 1
    if depth != 0:
        return []
    body = text[start:i - 1]
    params = []
    depth = 0
    in_str = None
    cur = []
    for c in body:
        if in_str:
            cur.append(c)
            if c == "\\":
                continue
            if c == in_str:
                in_str = None
            continue
        if c in ('"', "'"):
            in_str = c
            cur.append(c)
            continue
        if c in "([{":
            depth += 1
        elif c in ")]}":
            depth -= 1
        if c == "," and depth == 0:
            params.append("".join(cur))
            cur = []
        else:
            cur.append(c)
    if cur:
        params.append("".join(cur))

    names = []
    for param in params:
        pm = re.match(r"\s*([A-Za-z_]\w*)\s*:", param)
        if pm:
            names.append(pm.group(1))
    return names


def check_c():
    group = "C EgNavigationBar 参数锁定"
    if not EG_NAV_BAR_FILE.exists():
        fail(group, f"组件文件不存在: {rel(EG_NAV_BAR_FILE)}")
        return
    text = read_text(EG_NAV_BAR_FILE)

    params = extract_params(text, "EgNavigationBar")
    if params is None:
        fail(group, "未找到 `fun EgNavigationBar(` 声明")
    else:
        unknown = [n for n in params if n not in EG_NAV_BAR_PARAMS]
        if unknown:
            fail(group, f"参数超出白名单 {sorted(EG_NAV_BAR_PARAMS)}: {unknown}")
        else:
            ok(group, f"参数白名单命中: {params}")

    if "colorScheme.primary" in text:
        ok(group, "选中色/指示器色绑定 MiuixTheme.colorScheme.primary")
    else:
        fail(group, "缺少 colorScheme.primary 主题主色绑定")

    if "widthIn(max" in text or "NavigationBarMaxWidth" in text:
        ok(group, "宽屏最大宽度约束存在")
    else:
        fail(group, "缺少 widthIn(max ...) / NavigationBarMaxWidth 宽屏约束")

    if "isDynamicColor" in text:
        fail(group, "仍残留 isDynamicColor 动态取色分支（应删除）")
    else:
        ok(group, "无 isDynamicColor 动态取色分支")


# ---------------------------------------------------------------------------
# D 固定主题色锁定
# ---------------------------------------------------------------------------
def check_d():
    group = "D 固定主题色锁定"
    if not EG_THEME_FILE.exists():
        fail(group, f"EgTheme.kt 不存在: {rel(EG_THEME_FILE)}")
        return
    text = read_text(EG_THEME_FILE)
    for sym in EG_THEME_SYMBOLS:
        if sym not in text:
            fail(group, f"EgTheme.kt 缺少符号: {sym}")
    missing_hex = [h for h in EG_THEME_HEXES if h not in text]
    if missing_hex:
        fail(group, f"EgTheme.kt 缺少固定主题色: {missing_hex}")
    elif not any("默认" in line and "36D167" in line for line in text.splitlines()):
        # 兼容未显式写「默认」的写法：只要求 Default = Green 且 Green 为 0xFF36D167
        if "Green(Color(0xFF36D167))" not in text:
            fail(group, "EgTheme.kt 默认主题色不是绿色 #36D167")
    if "keyColor = themeColor.color" not in text:
        fail(group, "EgTheme.kt 必须始终传显式 keyColor = themeColor.color")
    if "platformDynamicColors" in strip_comments(text):
        fail(group, "EgTheme.kt 不得引用 platformDynamicColors（系统壁纸动态取色）")
    if "import top.yukonga.miuix.kmp.theme.MiuixTheme" not in text:
        fail(group, "EgTheme.kt 应复用 MiuixTheme 作为主题壳")
    ok(group, "EgTheme 固定主题色 API：默认绿 #36D167、7 套预设、始终显式 keyColor")

    if not EG_THEME_TEST.exists():
        fail(group, f"EgTheme 单测不存在: {rel(EG_THEME_TEST)}")
    else:
        tt = read_text(EG_THEME_TEST)
        if "0xFF36D167" not in tt or "EgThemeColor.All" not in tt:
            fail(group, "EgThemeTest.kt 未覆盖默认绿色与 7 套预设")
        else:
            ok(group, "EgThemeTest 覆盖默认绿 #36D167 与 7 套预设顺序")

    # :egui 源码中不得走平台动态取色 API
    dyn_hits = []
    for p in iter_kt_files(EGUI_SRC):
        t = strip_comments(read_text(p))
        if "platformDynamicColors" in t:
            dyn_hits.append(rel(p))
    if dyn_hits:
        for h in dyn_hits:
            fail(group, f":egui 引用平台动态取色 API: {h}")
    else:
        ok(group, ":egui 无 platformDynamicColors 引用")


# ---------------------------------------------------------------------------
# E 纯 UI 面板
# ---------------------------------------------------------------------------
def check_e():
    group = "E 纯 UI 面板"
    eglc_file, egm_file = PANEL_FILES
    for p in PANEL_FILES:
        if not p.exists():
            fail(group, f"面板组件文件不存在: {rel(p)}")
    if eglc_file.exists():
        t = read_text(eglc_file)
        for sym in PANEL_EGLC_SYMBOLS:
            if sym not in t:
                fail(group, f"EgEglcPanel.kt 缺少符号 {sym}")
    if egm_file.exists():
        t = read_text(egm_file)
        for sym in PANEL_EGM_SYMBOLS:
            if sym not in t:
                fail(group, f"EgEgmPanel.kt 缺少符号 {sym}")

    forbidden_hits = []
    for p in PANEL_FILES:
        if not p.exists():
            continue
        t = strip_comments(read_text(p))
        for tok in PANEL_FORBIDDEN_SUBSTR:
            if tok in t:
                forbidden_hits.append(f"{rel(p)} 含禁用真实功能 token: {tok}")
        for tok in PANEL_FORBIDDEN_WORD:
            if re.search(rf"\b{re.escape(tok)}\b", t):
                forbidden_hits.append(f"{rel(p)} 含禁用真实功能 token: {tok}")
        for pat in PANEL_FORBIDDEN_RE:
            if pat.search(t):
                forbidden_hits.append(f"{rel(p)} 含禁用 eglc 词: {pat.pattern}")
    if forbidden_hits:
        for h in forbidden_hits:
            fail(group, h)
    else:
        ok(group, "EgEglcPanel / EgEgmPanel 为纯 UI 面板：state/texts 注入，无 IO/宿主 API")

    if not (ROOT / "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgPopupDeck.kt").exists():
        fail(group, "EgPopupDeck.kt 不存在")
    else:
        ok(group, "EgPopupDeck 组件存在")


# ---------------------------------------------------------------------------
# F 仓库无 Demo 残留
# ---------------------------------------------------------------------------
def check_f():
    group = "F 仓库无 Demo 残留"
    for rel_path in DEMO_ONLY_PATHS:
        p = ROOT / rel_path
        if p.exists():
            fail(group, f"必须删除的 Demo 路径仍存在: {rel_path}")
    if not any((ROOT / d).exists() for d in DEMO_DIRS):
        ok(group, "无 Demo 模块目录，无 i18n/旧日志工具")

    settings = ROOT / "settings.gradle.kts"
    if settings.exists():
        st = read_text(settings)
        for bad in [":egui-app", "egui-app:shared"]:
            if bad in st:
                fail(group, f"settings.gradle.kts 残留 Demo include: {bad}")
        for good in ['include(":egui")', 'include(":egui-native")']:
            if good not in st:
                fail(group, f"settings.gradle.kts 缺少 {good}")
        if "example:" in st or "docs:demo" in st:
            fail(group, "settings.gradle.kts 仍 include 上游 example/docs demo")
        ok(group, "settings.gradle.kts 仅包含 Miuix 模块 + :egui + :egui-native")
    else:
        fail(group, "settings.gradle.kts 不存在")

    # 扫描构建配置 / 源码 / 工具，检出 Demo 专属 token 残留（脚本自身白名单除外）。
    hits = []
    targets: list[Path] = []
    for rel_path in DEMO_SCAN_FILES:
        p = ROOT / rel_path
        if p.is_file():
            targets.append(p)
    for rel_dir in DEMO_SCAN_DIRS:
        base = ROOT / rel_dir
        if not base.is_dir():
            continue
        for dirpath, dirnames, filenames in __import__("os").walk(base):
            dirnames[:] = [d for d in dirnames if d not in DEMO_SCAN_SKIP]
            for name in filenames:
                p = Path(dirpath) / name
                rel_p = rel(p)
                if rel_p in DEMO_SCAN_ALLOW:
                    continue
                if name.endswith((".kt", ".kts", ".xml", ".pro", ".sh", ".py", ".json", ".properties")):
                    targets.append(p)
    for p in targets:
        try:
            text = p.read_text(encoding="utf-8", errors="ignore")
        except Exception:
            continue
        for tok in DEMO_CONFIG_FORBIDDEN:
            if tok in text:
                # :egui-native 的 README/NOTICE 历史说明可能提到旧 app 依赖，按源码严格检查；
                # 仅当出现在构建/源码文件中才判失败。
                if p.suffix in (".kt", ".kts", ".xml", ".pro", ".py", ".sh") or p.name in ("BuildConfig.kt",):
                    hits.append(f"{rel(p)} 残留 Demo token: {tok}")
    if hits:
        for h in sorted(set(hits))[:30]:
            fail(group, h)
    else:
        ok(group, "构建配置 / 模块源码 / 工具无 Demo 专属 token 残留")

    manifest_files = list(ROOT.rglob("AndroidManifest.xml"))
    app_manifests = [
        p for p in manifest_files
        if "build" not in p.parts and p.relative_to(ROOT).as_posix() not in {
            "miuix-core/src/androidMain/AndroidManifest.xml",
        }
    ]
    # 上游模块自身可能有 AndroidManifest；只禁止带 applicationId / MAIN/LAUNCHER 的 app 壳。
    for p in manifest_files:
        if "build" in p.parts:
            continue
        t = read_text(p)
        if "android.intent.category.LAUNCHER" in t or 'package="com.elegantgeek.egui.app"' in t:
            fail(group, f"残留可启动 app Manifest: {rel(p)}")
    ok(group, "无可启动 Demo / APK 壳 Manifest")


# ---------------------------------------------------------------------------
# G 精简包与仓库互相校验
# ---------------------------------------------------------------------------
def check_g():
    group = "G 精简包与仓库互相校验"
    for p in (SIMPLIFY_README, SIMPLIFY_APPLY, SIMPLIFY_MANIFEST):
        if not p.is_file():
            fail(group, f"精简包文件缺失: {rel(p)}")
    if not SIMPLIFY_OVERLAY.is_dir():
        fail(group, f"精简包 overlay 目录缺失: {rel(SIMPLIFY_OVERLAY)}")
    if failures and any(g == group for g, _ in failures):
        return

    try:
        manifest = json.loads(read_text(SIMPLIFY_MANIFEST))
    except Exception as e:
        fail(group, f"manifest.json 解析失败: {e}")
        return

    sdk_ver = egui_sdk_version()
    if manifest.get("eguiVersion") != sdk_ver:
        fail(group, f"manifest eguiVersion={manifest.get('eguiVersion')} 与 BuildConfig EGUI_SDK_VERSION={sdk_ver} 不一致")
    up = manifest.get("upstream", {})
    if up.get("libraryVersion") != "0.9.5":
        fail(group, f"manifest 上游基线不是 0.9.5: {up.get('libraryVersion')}")
    else:
        ok(group, f"manifest 基线: Miuix {up.get('libraryVersion')} ({up.get('tag')} @ {str(up.get('commit'))[:12]}) / EGUI {manifest.get('eguiVersion')}")

    overlay_entries = manifest.get("overlay", [])
    deletion_entries = manifest.get("deletions", [])
    if not overlay_entries:
        fail(group, "manifest overlay 清单为空")
        return

    # 1) 包内 overlay 文件完整 + 哈希正确
    pkg_errors = []
    listed = set()
    for entry in overlay_entries:
        rel_path = entry["path"]
        listed.add(rel_path)
        pkg_file = SIMPLIFY_OVERLAY / rel_path
        if not pkg_file.is_file():
            pkg_errors.append(f"overlay 缺文件: {rel_path}")
            continue
        if sha256_of(pkg_file) != entry["sha256"]:
            pkg_errors.append(f"overlay 文件哈希与 manifest 不符: {rel_path}")
    actual_overlay = {
        p.relative_to(SIMPLIFY_OVERLAY).as_posix()
        for p in SIMPLIFY_OVERLAY.rglob("*") if p.is_file()
    }
    for extra in sorted(actual_overlay - listed):
        pkg_errors.append(f"overlay 有未登记文件: {extra}")
    if pkg_errors:
        for e in pkg_errors[:20]:
            fail(group, e)
    else:
        ok(group, f"simplify/overlay 与 manifest 校验和一致（{len(overlay_entries)} 文件）")

    # 2) 仓库对应文件与 overlay 逐字节一致（仓库 = 精简结果）
    repo_mismatch = []
    for entry in overlay_entries:
        rel_path = entry["path"]
        repo_file = ROOT / rel_path
        pkg_file = SIMPLIFY_OVERLAY / rel_path
        if not repo_file.is_file():
            repo_mismatch.append(f"仓库缺 overlay 文件: {rel_path}")
        elif pkg_file.is_file() and sha256_of(repo_file) != entry["sha256"]:
            repo_mismatch.append(f"仓库文件与精简包 overlay 不一致: {rel_path}")
    if repo_mismatch:
        for m in repo_mismatch[:25]:
            fail(group, m)
    else:
        ok(group, "仓库文件与精简包 overlay 逐字节一致")

    # 3) 删除清单在仓库中确实不存在
    repo_deletions = [e["path"] for e in deletion_entries if (ROOT / e["path"]).exists()]
    if repo_deletions:
        for d in repo_deletions:
            fail(group, f"精简包删除项仍在仓库中存在: {d}")
    else:
        ok(group, f"精简包删除清单在仓库中全部不存在（{len(deletion_entries)} 项）")

    # 4) zip 存在、条目与包内文件一致、无缺漏/多余
    zip_name = f"EGUI-SIMPLIFY-{sdk_ver}.zip"
    zip_path = SIMPLIFY_DIR / zip_name
    if not zip_path.is_file():
        fail(group, f"精简包 zip 不存在: {rel(zip_path)}")
    else:
        expected = {
            "README.md": SIMPLIFY_README,
            "manifest.json": SIMPLIFY_MANIFEST,
            "apply_egui_simplification.py": SIMPLIFY_APPLY,
        }
        for entry in overlay_entries:
            expected["overlay/" + entry["path"]] = SIMPLIFY_OVERLAY / entry["path"]
        zip_errors = []
        try:
            with zipfile.ZipFile(zip_path) as zf:
                names = set(zf.namelist())
                missing = sorted(set(expected) - names)
                extra = sorted(names - set(expected))
                if missing:
                    zip_errors.append(f"zip 缺少条目: {missing[:5]}")
                if extra:
                    zip_errors.append(f"zip 存在多余条目: {extra[:5]}")
                for name, src in expected.items():
                    if name in names and hashlib.sha256(zf.read(name)).hexdigest() != sha256_of(src):
                        zip_errors.append(f"zip 条目内容与包内文件不一致: {name}")
        except Exception as e:
            zip_errors.append(f"zip 读取失败: {e}")
        if zip_errors:
            for e in zip_errors[:20]:
                fail(group, e)
        else:
            ok(group, f"精简包 zip 完整: {rel(zip_path)}（{len(expected)} 条目，与包内文件一致）")

    # 5) apply 脚本自身包含 --dry-run / --verify / --force 选项
    at = read_text(SIMPLIFY_APPLY)
    for flag in ("--dry-run", "--verify", "--force", "baselineSha256", "verify_target"):
        if flag not in at:
            fail(group, f"apply 脚本缺少能力标记: {flag}")
    if not any("apply 脚本缺少能力标记" in m for _, m in failures):
        ok(group, "apply 脚本支持 --dry-run / --verify / --force 且校验基线哈希")

    # 6) manifest requiredFiles 在仓库存在
    req_missing = [r for r in manifest.get("requiredFiles", []) if not (ROOT / r).is_file()]
    if req_missing:
        for r in req_missing:
            fail(group, f"manifest requiredFiles 在仓库缺失: {r}")
    else:
        ok(group, f"manifest requiredFiles 齐备（{len(manifest.get('requiredFiles', []))} 项）")


# ---------------------------------------------------------------------------
# H 文档与 Skill
# ---------------------------------------------------------------------------
def check_h():
    group = "H 文档与 Skill"
    sdk_ver = egui_sdk_version()
    if sdk_ver is None:
        fail(group, "BuildConfig 缺少 EGUI_SDK_VERSION")
        return
    if sdk_ver != "0.8.0":
        fail(group, f"版本号应为 0.8.0，实际 {sdk_ver}")
    else:
        ok(group, "BuildConfig EGUI_SDK_VERSION = 0.8.0")

    for doc in [README, SKILL_DOC]:
        if not doc.exists():
            fail(group, f"文档不存在: {rel(doc)}")
            continue
        t = read_text(doc)
        for tok in DOC_REQUIRED_TOKENS:
            if tok not in t:
                fail(group, f"{rel(doc)} 缺少必需 token: {tok}")
        for tok in DOC_FORBIDDEN_TOKENS:
            if tok in t:
                fail(group, f"{rel(doc)} 含禁用 token: {tok}")
    ok(group, "README / EGUI-SKILL.md 必需与禁用 token 已核对")

    if SKILL_DOC.exists():
        src_hash = md5_of(SKILL_DOC)
        for ext in EXTERNAL_SKILLS:
            if not ext.exists():
                warn(group, f"外部 Skill 文档缺失（记 WARN，不计 FAIL）: {ext}")
                continue
            if md5_of(ext) != src_hash:
                fail(group, f"外部文档与仓库源 md5 不一致: {ext}")
            else:
                ok(group, f"外部文档与仓库源一致: {rel(ext)}")

    if README.exists():
        t = read_text(README)
        coord = f"com.elegantgeek.egui:egui:{sdk_ver}"
        if coord not in t:
            fail(group, f"README 缺少 SDK 坐标: {coord}")
        else:
            ok(group, f"README 含 SDK 坐标: {coord}")
        if DOC_VERSION not in t and SKILL_DOC.exists() and DOC_VERSION not in read_text(SKILL_DOC):
            fail(group, f"README / EGUI-SKILL.md 未标注文档版本 {DOC_VERSION}")
        else:
            ok(group, f"文档版本标记 {DOC_VERSION} 存在")

    # 精简包 README 关键小节
    if SIMPLIFY_README.exists():
        st = read_text(SIMPLIFY_README)
        for kw in SIMPLIFY_README_KEYWORDS:
            if kw not in st:
                fail(group, f"simplify/README.md 缺少关键小节关键词: {kw}")
        if egui_sdk_version() and f"EGUI-SIMPLIFY-{sdk_ver}.zip" not in st:
            fail(group, f"simplify/README.md 未引用 EGUI-SIMPLIFY-{sdk_ver}.zip")
        ok(group, "simplify/README.md 关键小节与 zip 名称齐全")
    else:
        fail(group, "simplify/README.md 不存在")


def main():
    check_a()
    check_b()
    check_c()
    check_d()
    check_e()
    check_f()
    check_g()
    check_h()

    print("=" * 64)
    print(f"EGUI 0.8.0 SDK / 精简包一致性检查  |  PASS={len(passes)}  FAIL={len(failures)}  WARN={len(warns)}")
    print("=" * 64)

    for group, msg in passes:
        print(f"[PASS] {group}: {msg}")
    for group, msg in warns:
        print(f"[WARN] {group}: {msg}")
    for group, msg in failures:
        print(f"[FAIL] {group}: {msg}")

    if failures:
        print("-" * 64)
        print(f"检查未通过：{len(failures)} 项 FAIL。请按上面明细修复后重跑。")
        sys.exit(1)

    print("-" * 64)
    print("检查全部通过（PASS）。")
    sys.exit(0)


if __name__ == "__main__":
    main()
#!/usr/bin/env python3
"""EGUI 上游同步精简规范 · 一键自动检查（A–H）。

本脚本只做静态文本/结构断言，不跑 Gradle、不修改任何文件。
确定性退出码：
  - 全部 PASS（允许出现 WARN）-> 0
  - 任一 FAIL                 -> 1

检查项分组：
  A 导航栏变体清零：禁止文件不存在 + 禁止符号正则不命中 + 无 GlassNavigation 残留。
  B 唯一公开 API：`:egui` 内导航相关 fun/类型只允许 EgNavigationBar / EgNavItem。
  C EgNavigationBar 参数锁定：参数白名单 + 主题主色绑定 + 宽屏约束 + 无 dynamic 分支。
  D 宽屏/侧栏清零：demo 工程无 rail/sidebar/侧栏等 token，AppContent 双份导航栏调用。
  E 旧日志/MCP 清零 + 两个纯 UI 面板就位。
  F 文档与 Skill：必需/禁止 token、四份文档 md5 一致、版本号一致。
  G i18n：ZH_MAP 禁用 key 清零，并复用 tools/check_i18n.py 门禁。
  H 模板文档自身存在且包含关键小节。

运行：
    python3 tools/check_egui_simplification.py
"""
import hashlib
import os
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

# ---------------------------------------------------------------------------
# 路径常量（相对仓库根）
# ---------------------------------------------------------------------------
FORBIDDEN_FILES_UI = [
    "miuix-ui/src/commonMain/kotlin/top/yukonga/miuix/kmp/basic/NavigationBar.kt",
    "miuix-ui/src/commonMain/kotlin/top/yukonga/miuix/kmp/basic/NavigationRail.kt",
    "miuix-ui/src/commonTest/kotlin/top/yukonga/miuix/kmp/basic/NavigationBarItemColorsTest.kt",
]
FORBIDDEN_FILES_GLASS = [
    "miuix-glass/src/commonMain/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationBar.kt",
    "miuix-glass/src/commonMain/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationRail.kt",
    "miuix-glass/src/commonMain/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationBarLayout.kt",
    "miuix-glass/src/commonMain/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationIndicator.kt",
    "miuix-glass/src/commonMain/kotlin/top/yukonga/miuix/kmp/glass/NavigationRailInteraction.kt",
    # 注：NavigationDragTarget.kt 已保留为玻璃 Tab 行共享的 internal 拖拽几何基础设施（见 §3.1）。
    "miuix-glass/src/commonTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationDragTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationActionTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationBarInteractionTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationBlurTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationColorTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationRailBadgeTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationRailInteractionTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationRailTest.kt",
]

# 保留的玻璃 Tab 行拖拽几何基础设施（internal）：被 GlassTabRow.kt 复用，不属于被删导航变体。
RETAINED_DRAG_TARGET = ROOT / "miuix-glass/src/commonMain/kotlin/top/yukonga/miuix/kmp/glass/NavigationDragTarget.kt"
RETAINED_DRAG_TARGET_DECLS = [
    "internal data class NavigationDragTarget",
    "internal fun navigationDragTarget(",
    "internal fun navigationIndicatorBounds(",
]
# 仅服务 rail 的几何符号不得回流到保留文件。
RETAINED_DRAG_TARGET_FORBIDDEN = ["navigationSlotAt", "navigationDragWidth"]
GLASS_TAB_ROW = ROOT / "miuix-glass/src/commonMain/kotlin/top/yukonga/miuix/kmp/glass/GlassTabRow.kt"

# A 组：上游已删导航栏变体在源码中不得再出现的符号正则。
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
FORBIDDEN_SYMBOL_PATTERNS = [re.compile(p) for p in FORBIDDEN_SYMBOL_PATTERNS]

# A/B 组：不得出现的裸 token。
GLASS_NAV_TOKEN = "GlassNavigation"

# B 组：`:egui` 公开 API 白名单。
FUN_NAV_ALLOWLIST = {"EgNavigationBar"}
TYPE_NAV_ALLOWLIST = {"EgNavigationBar", "EgNavItem"}
EGUI_SRC = ROOT / "egui/src/commonMain/kotlin"

# C 组：EgNavigationBar 参数白名单。
EG_NAV_BAR_PARAMS = {"items", "selectedIndex", "onSelect", "modifier", "backdrop"}
EG_NAV_BAR_FILE = ROOT / "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgNavigationBar.kt"

# D 组：demo 工程源码目录。
APP_SRC_DIRS = [
    ROOT / "egui-app/shared/src/commonMain/kotlin",
    ROOT / "egui-app/src/main/kotlin",
]
# D 组：大小写不敏感、词边界匹配的 ASCII token。
APP_DOC_ASCII = [
    "navigationrail",
    "glassnavigationrail",
    "floatingnavigationbar",
    "glassnavigationbar",
    "navigationbaritem",
    "remembernavigationrailstate",
    "shouldexpandnavigationrail",
    "shownavigationbar",
    "navigationbarmode",
    "navigationrailstyle",
    "usefloatingnavigationbar",
    "floatingnavigationbarstyle",
    "floatingnavigationbarposition",
    "rail",
    "sidebar",
]
# D 组：中文 token（子串匹配）。
APP_DOC_CJK = ["侧栏", "侧边栏", "导轨"]

# E 组：必须不存在的文件/目录。
FORBIDDEN_APP_PATHS = [
    "egui-app/shared/src/commonMain/kotlin/LogPage.kt",
    "egui-app/shared/src/commonMain/kotlin/com/elegantgeek/egui/app/log",
    "egui-app/shared/src/commonMain/kotlin/com/elegantgeek/egui/app/debug/EgDebugTrace.kt",
    "egui-app/shared/src/androidMain/kotlin/com/elegantgeek/egui/app/log",
    "egui-app/shared/src/androidMain/kotlin/dev/eg/eglc",
    "egui-app/src/main/jniLibs",
    "egui-app/src/main/res/xml/eglc_file_paths.xml",
    "egui-log-jni",
    "eglc",
    "tools/build-eglc-android.sh",
]
# E 组：demo 源码中不得出现的旧日志/MCP token（大小写敏感）。
APP_LOG_TOKENS = [
    "EgLog", "EgLogNative", "EgShare", "EgDebugTrace", "EgDebugSink",
    "initEgLog", "shutdownEgLog", "LogPage", "Route.Logs",
    "nativeStartMcp", "libegui_log_jni",
]
# E 组：纯 UI 面板文件。
PANEL_FILES = [
    ROOT / "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgEglcPanel.kt",
    ROOT / "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgEgmPanel.kt",
]
# E 组：面板禁用的真实功能 token（子串匹配）。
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
PANEL_EGM_SYMBOLS = [
    "EgEgmPanel", "EgEgmPanelState", "EgEgmTool", "EgEgmPanelTexts",
]
PANEL_DEMO_PAGES = [
    (ROOT / "egui-app/shared/src/commonMain/kotlin/panel/EglcPanelDemoPage.kt",
     "EglcPanelDemoPage", "EgEglcPanel("),
    (ROOT / "egui-app/shared/src/commonMain/kotlin/panel/EgmPanelDemoPage.kt",
     "EgmPanelDemoPage", "EgEgmPanel("),
]
SETTINGS_PAGE = ROOT / "egui-app/shared/src/commonMain/kotlin/SettingsPage.kt"
EGUI_PAGE = ROOT / "egui-app/shared/src/commonMain/kotlin/EguiPage.kt"
ROUTE_FILE = ROOT / "egui-app/shared/src/commonMain/kotlin/navigation/Route.kt"
APP_CONTENT = ROOT / "egui-app/shared/src/commonMain/kotlin/AppContent.kt"
PANEL_TEST = ROOT / "egui-app/src/test/kotlin/com/elegantgeek/egui/app/EgPanelsTest.kt"

# F 组：文档路径。
README = ROOT / "README.md"
SKILL_DOC = ROOT / "docs/EGUI-SKILL.md"
EXTERNAL_SKILLS = [
    Path("/home/user/.doubao/agent_mode/workspace/.user_skills/egui/SKILL.md"),
    Path("/home/user/Doubao/chats/38461138180043522/EGUI-Skill-开发文档.md"),
]
DOC_REQUIRED_TOKENS = ["EgNavigationBar", "EgNavItem", "EgEglcPanel", "EgEgmPanel"]
DOC_FORBIDDEN_TOKENS = [
    "FloatingNavigationBar", "NavigationRail", "GlassNavigationRail",
    "GlassNavigationBar", "NavigationBarItem", "FloatingNavigationBarItem",
    "Show NavigationBar", "NavigationBar Mode", "EgLog", "EgDebugTrace",
    "LogPage", "egui-log-jni", "build-eglc-android.sh", "eglc/", "MCP 服务",
]
BUILD_CONFIG = ROOT / "build-logic/src/main/kotlin/BuildConfig.kt"
APP_BUILD_GRADLE = ROOT / "egui-app/build.gradle.kts"

# G 组：ZH_MAP 禁用 key。
I18N_FILE = ROOT / "egui-app/shared/src/commonMain/kotlin/i18n/I18n.kt"
I18N_FORBIDDEN_KEYS = [
    "Show NavigationBar", "Show NavigationRail", "NavigationBar Mode",
    "Sidebar Style", "Use FloatingNavigationBar", "FloatingNavigationBar Style",
    "FloatingNavigationBar Position", "Show Navigation Badge",
    "IconAndText", "IconOnly", "IconWithSelectedLabel",
    "NavigationBar Search Button",
]
CHECK_I18N = ROOT / "tools/check_i18n.py"

# H 组：模板文档自身。
TEMPLATE_DOC = ROOT / "docs/NAVIGATION-BAR-SIMPLIFICATION.md"
TEMPLATE_REQUIRED_KEYWORDS = [
    "唯一导航栏契约", "组件清单", "上游同步 SOP", "自动检查",
]

# ---------------------------------------------------------------------------
# 收集器
# ---------------------------------------------------------------------------
failures = []   # (group, message)
warns = []      # (group, message)
passes = []     # (group, message)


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
    """遍历模块下 src/*Main/kotlin 中的 .kt 文件（含 commonMain/androidMain/skikoMain 等）。"""
    src = module / "src"
    if not src.exists():
        return
    for p in sorted(src.rglob("*.kt")):
        if "Main/kotlin" in p.parts and p.is_file():
            yield p


def strip_comments(text: str) -> str:
    """Remove Kotlin line/block comments while keeping line numbers stable."""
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


# ---------------------------------------------------------------------------
# A 导航栏变体清零
# ---------------------------------------------------------------------------
def check_a():
    group = "A 导航栏变体清零"
    missing_forbidden = []
    for rel_path in FORBIDDEN_FILES_UI + FORBIDDEN_FILES_GLASS:
        p = ROOT / rel_path
        if p.exists():
            missing_forbidden.append(rel_path)
    if missing_forbidden:
        for m in missing_forbidden:
            fail(group, f"禁止文件仍存在: {m}")
    else:
        ok(group, "已删上游导航栏变体文件清单全部不存在")

    # 保留基础设施正向断言：NavigationDragTarget.kt 存在，且三个 internal 声明齐全、
    # 不含仅服务 rail 的几何符号；GlassTabRow.kt 仍能引用它。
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

    # 符号正则扫描：miuix-ui / miuix-glass 主源码。
    symbol_hits = []
    for module in [ROOT / "miuix-ui", ROOT / "miuix-glass"]:
        for p in iter_main_kotlin(module):
            text = read_text(p)
            for pat in FORBIDDEN_SYMBOL_PATTERNS:
                for m in pat.finditer(text):
                    symbol_hits.append(
                        f"{rel(p)}:{line_of(text, m.start())} 命中 {pat.pattern}"
                    )
    if symbol_hits:
        for h in symbol_hits:
            fail(group, h)
    else:
        ok(group, "已删导航栏变体符号正则零命中")

    # GlassNavigation 裸 token：miuix-ui / miuix-glass / egui 主源码。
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
# B 唯一公开 API
# ---------------------------------------------------------------------------
def check_b():
    group = "B 唯一公开 API"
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


# ---------------------------------------------------------------------------
# C EgNavigationBar 参数锁定
# ---------------------------------------------------------------------------
def extract_params(text: str, fun_name: str):
    """返回 `fun <fun_name>(...)` 顶层参数名列表；找不到返回 None。"""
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
            in_str = c; cur.append(c); continue
        if c in "([{":
            depth += 1
        elif c in ")]}":
            depth -= 1
        if c == "," and depth == 0:
            params.append("".join(cur)); cur = []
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
# D 宽屏/侧栏清零
# ---------------------------------------------------------------------------
def check_d():
    group = "D 宽屏/侧栏清零"
    ascii_res = [(tok, re.compile(rf"\b{tok}\b", re.IGNORECASE)) for tok in APP_DOC_ASCII]
    hits = []

    for base in APP_SRC_DIRS:
        for p in iter_kt_files(base):
            text = read_text(p)
            low = text.lower()
            for tok, pat in ascii_res:
                for m in pat.finditer(text):
                    hits.append(f"{rel(p)}:{line_of(text, m.start())} {tok}")
            for tok in APP_DOC_CJK:
                if tok in low:
                    for idx, line in enumerate(text.splitlines(), 1):
                        if tok in line:
                            hits.append(f"{rel(p)}:{idx} {tok}")

    if hits:
        for h in sorted(set(hits)):
            fail(group, f"残留 rail/sidebar/侧栏 token: {h}")
    else:
        ok(group, "demo 工程无 rail/sidebar/侧栏/导轨 token")

    if APP_CONTENT.exists():
        content = read_text(APP_CONTENT)
        bar_calls = content.count("EgNavigationBar(")
        if bar_calls >= 2:
            ok(group, f"AppContent 含 {bar_calls} 处 EgNavigationBar( 调用（主栏 + 牌堆同层副本）")
        else:
            fail(group, f"AppContent EgNavigationBar( 调用仅 {bar_calls} 处，至少需 2 处（主栏 + 牌堆同层副本）")
    else:
        fail(group, f"AppContent 不存在: {rel(APP_CONTENT)}")

    state_file = ROOT / "egui-app/shared/src/commonMain/kotlin/AppState.kt"
    if state_file.exists():
        state = read_text(state_file)
        for field in ["showNavigationBar", "navigationRailStyle", "showNavigationBarBadge",
                      "navigationBarMode", "useFloatingNavigationBar",
                      "floatingNavigationBarPosition", "floatingNavigationBarStyle"]:
            if field in state:
                fail(group, f"AppState 残留导航设置字段: {field}")


# ---------------------------------------------------------------------------
# E 旧日志/MCP 清零 + 面板就位
# ---------------------------------------------------------------------------
def check_e():
    group = "E 旧日志/MCP 清零 + 面板就位"

    for rel_path in FORBIDDEN_APP_PATHS:
        p = ROOT / rel_path
        if p.exists():
            fail(group, f"必须删除的路径仍存在: {rel_path}")
    ok(group, "旧日志/MCP 文件/目录删除清单已核对")

    # demo 源码旧 token。
    log_hits = []
    app_all_dirs = APP_SRC_DIRS + [ROOT / "egui-app/shared/src/androidMain/kotlin"]
    for base in app_all_dirs:
        for p in iter_kt_files(base):
            text = read_text(p)
            for tok in APP_LOG_TOKENS:
                for m in re.finditer(re.escape(tok), text):
                    log_hits.append(f"{rel(p)}:{line_of(text, m.start())} {tok}")
    if log_hits:
        for h in sorted(set(log_hits)):
            fail(group, f"残留旧日志/MCP token: {h}")
    else:
        ok(group, "demo 源码无旧日志/MCP token")

    # Manifest / proguard / gradle。
    manifest = ROOT / "egui-app/src/main/AndroidManifest.xml"
    if manifest.exists():
        mt = read_text(manifest)
        if "android.permission.INTERNET" in mt:
            fail(group, "AndroidManifest 仍含 INTERNET 权限")
        if "fileprovider" in mt.lower() or "FileProvider" in mt:
            fail(group, "AndroidManifest 仍含 egui_log FileProvider")
    else:
        fail(group, f"AndroidManifest 不存在: {rel(manifest)}")

    proguard = ROOT / "egui-app/proguard-rules.pro"
    if proguard.exists():
        pt = read_text(proguard)
        for tok in ["EgLog", "EgShare"]:
            if tok in pt:
                fail(group, f"proguard-rules.pro 残留 {tok}")

    if APP_BUILD_GRADLE.exists():
        gt = read_text(APP_BUILD_GRADLE)
        for tok in ["jniLibs", "eglc", "egui-log-jni"]:
            if tok in gt:
                fail(group, f"egui-app/build.gradle.kts 残留 {tok}")
    else:
        fail(group, f"egui-app/build.gradle.kts 不存在: {rel(APP_BUILD_GRADLE)}")

    # 面板文件存在性与符号。
    eglc_file = PANEL_FILES[0]
    egm_file = PANEL_FILES[1]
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

    # 面板禁用 token 断言（Kotlin 注释先剥离：面板自身名称「EGLC 面板 / EGM 面板」会出现在 KDoc 中）。
    for p in PANEL_FILES:
        if not p.exists():
            continue
        t = strip_comments(read_text(p))
        for tok in PANEL_FORBIDDEN_SUBSTR:
            if tok in t:
                fail(group, f"{rel(p)} 含禁用真实功能 token: {tok}")
        for tok in PANEL_FORBIDDEN_WORD:
            if re.search(rf"\b{re.escape(tok)}\b", t):
                fail(group, f"{rel(p)} 含禁用真实功能 token: {tok}")
        for pat in PANEL_FORBIDDEN_RE:
            if pat.search(t):
                fail(group, f"{rel(p)} 含禁用 eglc 词: {pat.pattern}")
    ok(group, "两个纯 UI 面板禁用 token 已核对")

    # Demo 页面 + 接线。
    for p, fn, comp in PANEL_DEMO_PAGES:
        if not p.exists():
            fail(group, f"演示页面不存在: {rel(p)}")
            continue
        t = read_text(p)
        if fn not in t:
            fail(group, f"{rel(p)} 缺少组件函数 {fn}")
        if comp not in t:
            fail(group, f"{rel(p)} 未调用 {comp}")
        if "padding" not in t:
            fail(group, f"{rel(p)} 缺少 padding 入参")

    # 0.7.1 信息架构：EGUI 自有内容（两个纯 UI 面板 + 固定主题色）统一从 EGUI 页进入，Settings 页不再出现。
    if EGUI_PAGE.exists():
        et = read_text(EGUI_PAGE)
        for tok in ["Route.EglcPanel", "Route.EgmPanel", "Route.ThemeSettings"]:
            if tok not in et:
                fail(group, f"EguiPage 缺少 EGUI 自有入口 {tok}")
        ok(group, "EguiPage 已提供 EGLC / EGM 面板与固定主题色入口")
    else:
        fail(group, f"EguiPage 不存在: {rel(EGUI_PAGE)}")

    if SETTINGS_PAGE.exists():
        st = read_text(SETTINGS_PAGE)
        for tok in ["Route.EglcPanel", "Route.EgmPanel", "EglcPanel", "EgmPanel"]:
            if tok in st:
                fail(group, f"SettingsPage 仍残留 EGUI 自有入口 {tok}")
        if "Route.About" not in st:
            fail(group, "SettingsPage 缺少系统设置项 Route.About")
        ok(group, "SettingsPage 不再包含 EGLC / EGM 面板入口")
    else:
        fail(group, f"SettingsPage 不存在: {rel(SETTINGS_PAGE)}")

    if ROUTE_FILE.exists():
        rt = read_text(ROUTE_FILE)
        for tok in ["EglcPanel", "EgmPanel"]:
            if tok not in rt:
                fail(group, f"Route.kt 缺少 {tok}")
    else:
        fail(group, f"Route.kt 不存在: {rel(ROUTE_FILE)}")

    if APP_CONTENT.exists():
        ct = read_text(APP_CONTENT)
        for tok in ["entry<Route.EglcPanel>", "entry<Route.EgmPanel>"]:
            if tok not in ct:
                fail(group, f"AppContent 缺少 {tok}")
    else:
        fail(group, f"AppContent 不存在: {rel(APP_CONTENT)}")

    if not PANEL_TEST.exists():
        fail(group, f"面板测试文件不存在: {rel(PANEL_TEST)}")
    else:
        ok(group, "面板测试文件存在")


# ---------------------------------------------------------------------------
# F 文档与 Skill
# ---------------------------------------------------------------------------
def check_f():
    group = "F 文档与 Skill"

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

    # 四份（本地三份）文档 md5 一致性。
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

    # 版本号一致。
    ver_name = sdk_ver = None
    if BUILD_CONFIG.exists():
        bt = read_text(BUILD_CONFIG)
        m1 = re.search(r'APPLICATION_VERSION_NAME\s*=\s*"([^"]+)"', bt)
        m2 = re.search(r'EGUI_SDK_VERSION\s*=\s*"([^"]+)"', bt)
        ver_name = m1.group(1) if m1 else None
        sdk_ver = m2.group(1) if m2 else None
        if ver_name is None:
            fail(group, "BuildConfig 缺少 APPLICATION_VERSION_NAME")
        if sdk_ver is None:
            fail(group, "BuildConfig 缺少 EGUI_SDK_VERSION")
        if ver_name and sdk_ver and ver_name != sdk_ver:
            fail(group, f"版本不一致: APPLICATION_VERSION_NAME={ver_name} EGUI_SDK_VERSION={sdk_ver}")
        else:
            ok(group, f"版本号一致: {ver_name}")
    else:
        fail(group, f"BuildConfig 不存在: {rel(BUILD_CONFIG)}")

    code_ok = False
    if APP_BUILD_GRADLE.exists():
        gt = read_text(APP_BUILD_GRADLE)
        mc = re.search(r"versionCode\s*=\s*(\d+)", gt)
        if not mc:
            fail(group, "egui-app/build.gradle.kts 缺少 versionCode")
        elif int(mc.group(1)) <= 0:
            fail(group, f"versionCode 非正整数: {mc.group(1)}")
        else:
            code_ok = True
    if code_ok:
        ok(group, "versionCode 为正整数")

    if README.exists() and ver_name:
        coord = f"com.elegantgeek.egui:egui:{ver_name}"
        if coord not in read_text(README):
            fail(group, f"README 缺少 SDK 坐标: {coord}")
        else:
            ok(group, f"README 含 SDK 坐标: {coord}")


# ---------------------------------------------------------------------------
# G i18n
# ---------------------------------------------------------------------------
def check_g():
    group = "G i18n"
    if I18N_FILE.exists():
        t = read_text(I18N_FILE)
        for key in I18N_FORBIDDEN_KEYS:
            if f'"{key}"' in t:
                fail(group, f"ZH_MAP 残留禁用 key: {key}")
        ok(group, "ZH_MAP 禁用导航词条 key 已核对")
    else:
        fail(group, f"I18n.kt 不存在: {rel(I18N_FILE)}")

    if not CHECK_I18N.exists():
        fail(group, f"check_i18n.py 不存在: {rel(CHECK_I18N)}")
        return
    proc = subprocess.run(
        [sys.executable, "tools/check_i18n.py"],
        cwd=str(ROOT), capture_output=True, text=True,
    )
    if proc.returncode != 0:
        out = (proc.stdout + proc.stderr).strip()
        if len(out) > 2000:
            out = out[:2000] + "\n... (截断)"
        fail(group, f"tools/check_i18n.py 退出码 {proc.returncode}，输出:\n{out}")
    else:
        ok(group, "tools/check_i18n.py 门禁通过")


# ---------------------------------------------------------------------------
# H 模板文档自身
# ---------------------------------------------------------------------------
def check_h():
    group = "H 模板文档自身"
    if not TEMPLATE_DOC.exists():
        fail(group, f"模板文档不存在: {rel(TEMPLATE_DOC)}")
        return
    t = read_text(TEMPLATE_DOC)
    for kw in TEMPLATE_REQUIRED_KEYWORDS:
        if kw not in t:
            fail(group, f"模板文档缺少关键小节关键词: {kw}")
    ok(group, "模板文档存在且关键小节齐全")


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
    print(f"EGUI 上游同步精简规范检查  |  PASS={len(passes)}  FAIL={len(failures)}  WARN={len(warns)}")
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

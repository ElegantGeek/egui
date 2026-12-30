#!/usr/bin/env python3
"""EGUI 0.25.1 架构一致性检查（A–H）。

架构：同一仓库内保留**完整上游 Miuix 0.9.5**（仅做加法，不删改 Miuix 源码/组件/测试/公开 API），
EGUI 只是旁边的 `:egui` 插件层（`com.elegantgeek.egui.*` / `Eg*`），依赖 Miuix 引入；
仓库无任何历史 View 模块 / Demo / APK / 旧减法方案残留。

本脚本只做静态文本 / 结构 / 哈希断言，不跑 Gradle、不修改任何文件。
确定性退出码：
  - 全部 PASS（允许 WARN）-> 0
  - 任一 FAIL             -> 1

检查项分组：
  A 上游 Miuix 完整性：10 个 miuix-* 模块逐文件对照 tools/miuix-upstream-0.9.5.sha256（1052 文件），
    仅允许 miuix-ui/build.gradle.kts 为仓库构建适配；无多余文件；导航组件与测试完整存在。
  B 模块与命名边界：settings 只含 10 个 miuix-* + :egui；miuix 源码无 EGUI 包名；
    :egui 仅 com.elegantgeek.egui.*、依赖 Miuix，且所有公开顶层类型/函数带 Eg 前缀（EgEdgeTargetKind）。
  C EGUI 默认导航栏：EgNavigationBar 5 参数白名单、直接薄封装上游 GlassNavigationBar（不复制实现）、
    主题主色绑定、底部悬浮宽度约束。
  D 固定主题色：EgTheme 默认绿 #36D167、7 套预设、显式 keyColor、无平台动态取色、单测存在。
  E 牌堆、Tab 转场与纯 UI 面板：EgPopupDeck 公共 API 存在；左滑覆盖式拉回（顶卡冻结 + LayerEdgePreview 预览层）；
    公开 EgTabContent Tab 内容转场（常驻页面缓存 + graphicsLayer 平移/缩放，约 300ms，语义隔离，不透明无淡变）；EgEglcPanel / EgEgmPanel 纯 UI 无 IO。
  F 仓库纯度：无历史 View 模块 / Demo / APK / simplify 残留 / 旧工具与旧命名引用。
  G 版本与 Maven 打包：BuildConfig 0.25.1 / Miuix 0.9.5；打包脚本含 7 个完整 Miuix 模块 + EGUI；
    说明模板描述完整上游 Miuix。
  H 文档与 Skill：README / docs/EGUI-SKILL.md / 三份外部副本一致（V1.24.1），必需 token 齐全、无旧残留。

运行：
    python3 tools/check_egui_architecture.py
"""
from __future__ import annotations

import hashlib
import os
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

PASS = 0
FAIL = 0
WARN = 0
GROUP = ""
RESULTS: list[tuple[str, str, str]] = []


def group(name: str) -> None:
    global GROUP
    GROUP = name
    print("\n" + "=" * 64)
    print(f"EGUI {EGUI_VERSION} 架构检查  |  {name}")
    print("=" * 64)


def _emit(level: str, msg: str) -> None:
    global PASS, FAIL, WARN
    if level == "PASS":
        PASS += 1
    elif level == "FAIL":
        FAIL += 1
    else:
        WARN += 1
    RESULTS.append((GROUP, level, msg))
    print(f"[{level}] {GROUP}: {msg}")


def ok(msg: str) -> None:
    _emit("PASS", msg)


def fail(msg: str) -> None:
    _emit("FAIL", msg)


def warn(msg: str) -> None:
    _emit("WARN", msg)


def check(cond: bool, okay_msg: str, bad_msg: str) -> None:
    if cond:
        ok(okay_msg)
    else:
        fail(bad_msg)


def sha256_file(p: Path) -> str:
    h = hashlib.sha256()
    with p.open("rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def md5_file(p: Path) -> str:
    return hashlib.md5(p.read_bytes()).hexdigest()


def read(p: Path) -> str:
    return p.read_text(encoding="utf-8", errors="ignore")


# ---------------------------------------------------------------------------
# 常量
# ---------------------------------------------------------------------------
MIUIX_MODULES = [
    "miuix-core",
    "miuix-ui",
    "miuix-preference",
    "miuix-material",
    "miuix-blur",
    "miuix-glass",
    "miuix-squircle",
    "miuix-icons-symbol",
    "miuix-nav",
    "miuix-window",
]
MANIFEST = ROOT / "tools/miuix-upstream-0.9.5.sha256"
ALLOWED_BUILD_ADAPTATIONS = {"miuix-ui/build.gradle.kts"}
SKIP_DIR_PARTS = {".git", "build", ".gradle", ".kotlin", "node_modules", ".idea", "__pycache__"}

EGUI_EXT = ROOT / "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext"
EGUI_DIR = ROOT / "egui"
EG_NAV_BAR = EGUI_EXT / "EgNavigationBar.kt"
EG_THEME = EGUI_EXT / "EgTheme.kt"
EG_THEME_TEST = ROOT / "egui/src/commonTest/kotlin/com/elegantgeek/egui/ext/EgThemeTest.kt"
PANEL_FILES = [EGUI_EXT / "EgEglcPanel.kt", EGUI_EXT / "EgEgmPanel.kt"]
POPUP_DECK = EGUI_EXT / "EgPopupDeck.kt"
EXPAND_SCALE = EGUI_EXT / "EgPopupExpandScale.kt"

UPSTREAM_NAV_FILES = {
    "miuix-ui/src/commonMain/kotlin/top/yukonga/miuix/kmp/basic/NavigationBar.kt": "fun NavigationBar(",
    "miuix-ui/src/commonMain/kotlin/top/yukonga/miuix/kmp/basic/NavigationRail.kt": "fun NavigationRail(",
    "miuix-glass/src/commonMain/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationBar.kt": "fun GlassNavigationBar(",
    "miuix-glass/src/commonMain/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationRail.kt": "fun GlassNavigationRail(",
}
UPSTREAM_NAV_TESTS = [
    "miuix-ui/src/commonTest/kotlin/top/yukonga/miuix/kmp/basic/NavigationBarItemColorsTest.kt",
    "miuix-glass/src/commonTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationDragTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationActionTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationBarInteractionTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationBlurTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationColorTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationRailBadgeTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationRailInteractionTest.kt",
    "miuix-glass/src/desktopTest/kotlin/top/yukonga/miuix/kmp/glass/GlassNavigationRailTest.kt",
]

REQUIRED_EGUI_SYMBOLS = [
    "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgNavigationBar.kt",
    "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgTheme.kt",
    "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgPopupDeck.kt",
    "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgPopupDeckChrome.kt",
    "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgPopupEdgeGesture.kt",
    "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgTabContent.kt",
    "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgPopupExpandScale.kt",
    "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgDeckTouchRouter.kt",
    "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgTokens.kt",
    "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgEglcPanel.kt",
    "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgEgmPanel.kt",
]

EGUI_VERSION = "0.25.1"
SKILL_VERSION = "1.24.1"
SKILL_VERSION_TAG = f"V{SKILL_VERSION}"
EGUI_NATIVE_LEGACY = "egui-" + "native"  # 历史 View 模块名（守门时拼接，避免脚本自身残留）
OLD_CHECK_BASENAME = "check_egui_" + "simplification"
OLD_CHECK_SCRIPT = "tools/" + OLD_CHECK_BASENAME + ".py"
OLD_BUILD_SCRIPT = "tools/build_egui_" + "simplify.py"
DOCS_INTERNAL = ROOT / "docs/EGUI-SKILL.md"
DOCS_EXT = [
    Path("/home/user/.doubao/agent_mode/workspace/.user_skills/egui/SKILL.md"),
    Path("/home/user/Doubao/chats/38461138180043522/EGUI-Skill-开发文档.md"),
    Path("/home/user/Doubao/chats/38461392656094210/EGUI-Skill-开发文档.md"),
]
DOCS = [ROOT / "README.md", DOCS_INTERNAL]
DOC_REQUIRED = [
    EGUI_VERSION,
    SKILL_VERSION_TAG,
    f"com.elegantgeek.egui:egui:{EGUI_VERSION}",
    "top.yukonga.miuix.kmp",
    "EgNavigationBar",
    "EgPopupDeck",
    "EgEdgeTargetKind",
    "EgTheme",
    "PopupWindowBarHeight = 42.dp",
    "PopupTrafficLightSize = 16.dp",
    "PopupTrafficLightHitSize = 28.dp",
    "ExpandSpringDamping = 0.74f",
    "CollapseSpringDamping = 0.92f",
    "contentBlendAlpha",
    "POPUP_EXIT_MS = 240",
    "PopupCardAspectRatio = 0.70f",
    "aspectRatio",
    "verticalScroll",
    "整卡上滑",
    "关闭卡片",
    "最小化",
    "放大",
    "macOS 交通灯",
    "牌堆打开时整屏只有牌堆",
    "clipPath",
    "Q 弹",
    "拉回",
    "EgThemeColor",
    "EgColorMode",
    "EgEglcPanel",
    "EgEgmPanel",
    "#36D167",
    "完整上游",
    "插件",
    "miuix-icons-symbol",
    "overrideLibrary",
    "Skipping backdrop self-sampling",
    "insideMargin",
    "scaleX",
    "scaleY",
    "新加卡片",
    "nextId=1",
    "EgTabContent",
    "historySpringEase",
    "LayerEdgePreview",
    "historyX",
    "graphicsLayer",
    "hideFromAccessibility",
    "GlassNavigationBar",
    "MiuixTheme.colorScheme.background",
    "不透明",
]
# 旧 0.8.0 减法 / 历史 View 模块 / 旧检查脚本命名不得再出现在仓库
_FORBIDDEN_TOKENS = [
    "EGUI-SIMPLIFY",
    "apply_egui_simplification",
    "build_egui_simplify",
    "egui-app",
    "check_i18n",
    OLD_CHECK_BASENAME,
    EGUI_NATIVE_LEGACY,
    "simplify/",
]
DOC_FORBIDDEN_RE = re.compile(
    "|".join(re.escape(t) for t in _FORBIDDEN_TOKENS)
    + r"|精简方案|精简包|精简基线|导航变体.*删除|已删除.*导航变体",
    re.IGNORECASE,
)
REPO_FORBIDDEN_REF_RE = re.compile("|".join(re.escape(t) for t in _FORBIDDEN_TOKENS))
OLD_EDGE_TYPE_RE = re.compile(r"(?<!Eg)\bEdgeTargetKind\b")


def skip_path(p: Path) -> bool:
    return any(part in SKIP_DIR_PARTS for part in p.parts)


def iter_paths(base: Path):
    """遍历 base 下文件并剪枝跳过构建 / VCS / 缓存目录。"""
    for dirpath, dirnames, filenames in os.walk(base):
        dirnames[:] = sorted(d for d in dirnames if d not in SKIP_DIR_PARTS)
        for fn in sorted(filenames):
            yield Path(dirpath) / fn


def iter_repo_paths():
    """遍历仓库文件并剪枝跳过构建 / VCS / 缓存目录。"""
    yield from iter_paths(ROOT)


# ---------------------------------------------------------------------------
# A 上游 Miuix 完整性
# ---------------------------------------------------------------------------
def group_a() -> None:
    group("A 上游 Miuix 完整性")
    check(MANIFEST.is_file(), f"上游清单存在: {MANIFEST.relative_to(ROOT)}", "缺少上游清单 tools/miuix-upstream-0.9.5.sha256")
    if not MANIFEST.is_file():
        return
    rows = []
    for line in read(MANIFEST).splitlines():
        line = line.strip()
        if not line:
            continue
        h, rel = line.split("  ", 1)
        rows.append((h, rel))
    check(len(rows) == 1052, f"清单包含完整上游 10 个 Miuix 模块的 1052 个文件", f"清单文件数异常: {len(rows)}（期望 1052）")

    mismatches = []
    missing = []
    adapted = []
    for h, rel in rows:
        p = ROOT / rel
        if not p.is_file():
            missing.append(rel)
            continue
        actual = sha256_file(p)
        if actual != h:
            if rel in ALLOWED_BUILD_ADAPTATIONS:
                adapted.append(rel)
            else:
                mismatches.append(rel)

    check(not missing, "上游 1052 个文件全部存在", f"缺少上游文件 {len(missing)} 个: {missing[:5]}")
    check(not mismatches, "Miuix 源码 / 测试 / 资源 / 模块文件逐字节与上游一致", f"Miuix 文件被改动 {len(mismatches)} 个: {mismatches[:8]}")
    check(
        adapted == sorted(ALLOWED_BUILD_ADAPTATIONS),
        "唯一允许的构建适配为 miuix-ui/build.gradle.kts（仅移除 baselineprofile 依赖，源码/测试/资源/公开 API 原样）",
        f"构建适配文件集合异常: {adapted}",
    )

    # 无多余文件（含旧精简产物 / 改名残留）
    manifest_paths = {rel for _, rel in rows}
    extras = []
    for m in MIUIX_MODULES:
        mdir = ROOT / m
        if not mdir.is_dir():
            continue
        for p in iter_paths(mdir):
            rel = p.relative_to(ROOT).as_posix()
            if rel not in manifest_paths:
                extras.append(rel)
    check(not extras, "miuix-* 模块目录无多余文件（无 EGUI 侧写入 / 残留）", f"miuix-* 出现多余文件 {len(extras)} 个: {extras[:8]}")

    # 上游导航组件与测试完整存在 + 公开符号未删
    nav_missing = [rel for rel in list(UPSTREAM_NAV_FILES) + UPSTREAM_NAV_TESTS if not (ROOT / rel).is_file()]
    check(not nav_missing, f"上游导航组件与对应测试完整存在（{len(UPSTREAM_NAV_FILES)} 源 + {len(UPSTREAM_NAV_TESTS)} 测试）", f"上游导航文件缺失: {nav_missing[:5]}")
    nav_sym_missing = [rel for rel, sym in UPSTREAM_NAV_FILES.items() if not (ROOT / rel).is_file() or sym not in read(ROOT / rel)]
    check(not nav_sym_missing, "NavigationBar / NavigationRail / GlassNavigationBar / GlassNavigationRail 公开 API 完整保留", f"上游导航公开符号缺失: {nav_sym_missing}")

    # miuix-ui build 适配仍保持上游 Miuix 发布与 KMP 结构
    adapt = read(ROOT / "miuix-ui/build.gradle.kts")
    check(
        "miuixPublication" in adapt and "composeMultiplatform" in adapt and "baselineprofile" not in adapt and "baselineProfile" not in adapt,
        "miuix-ui/build.gradle.kts 为最小仓库适配（无 baselineprofile 依赖，保留 Miuix 发布与 Compose 配置）",
        "miuix-ui/build.gradle.kts 适配异常",
    )


# ---------------------------------------------------------------------------
# B 模块与命名边界
# ---------------------------------------------------------------------------
def group_b() -> None:
    group("B 模块与命名边界")
    settings = read(ROOT / "settings.gradle.kts")
    includes = re.findall(r'include\("(:[^"]+)"\)', settings)
    expected_inc = sorted([f":{m}" for m in MIUIX_MODULES] + [":egui"])
    check(sorted(includes) == expected_inc, "settings 仅 include 10 个 miuix-* + :egui", f"settings include 集合异常: {sorted(includes)}")
    bad_inc = [tok for tok in [":example", ":baselineprofile", ":docs:demo", "egui-app", ":" + EGUI_NATIVE_LEGACY] if tok in settings]
    check(not bad_inc, "settings 无 example / baselineprofile / docs demo / Demo / 历史 View 模块", f"settings 存在额外模块: {bad_inc}")
    check(len(MIUIX_MODULES) == 10 and not (ROOT / EGUI_NATIVE_LEGACY).exists(), "miuix 模块集合固定为上游 10 个，且无历史 View 模块目录", "模块集合异常")

    # miuix 源码无 EGUI 命名空间 / Eg* 组件写入
    miuix_egui_refs = []
    for m in MIUIX_MODULES:
        for p in iter_paths(ROOT / m):
            if p.suffix not in {".kt", ".java"}:
                continue
            txt = read(p)
            if "com.elegantgeek" in txt or "package com.elegantgeek" in txt:
                miuix_egui_refs.append(p.relative_to(ROOT).as_posix())
    check(not miuix_egui_refs, "miuix-* 源码无 com.elegantgeek 命名空间（EGUI 只做加法不改上游）", f"miuix-* 混入 EGUI 代码: {miuix_egui_refs[:5]}")

    # :egui 源码只允许 com.elegantgeek.egui.*
    pkg_bad = []
    pkg_count = 0
    egui_src = ROOT / "egui/src"
    if egui_src.is_dir():
        for p in egui_src.rglob("*.kt"):
            for m in re.finditer(r"^package\s+([\w.]+)", read(p), re.M):
                pkg_count += 1
                if not m.group(1).startswith("com.elegantgeek.egui"):
                    pkg_bad.append(f"{p.relative_to(ROOT)}:{m.group(1)}")
    check(not pkg_bad and pkg_count > 0, f":egui 源码包名全部为 com.elegantgeek.egui.*（{pkg_count} 个文件）", f":egui 存在非 EGUI 包名: {pkg_bad[:5]}")

    egui_build = read(ROOT / "egui/build.gradle.kts")
    check(
        "api(projects.miuixUi)" in egui_build
        and "api(projects.miuixBlur)" in egui_build
        and "api(projects.miuixGlass)" in egui_build,
        ":egui 通过 Miuix 模块依赖引入（api miuix-ui / miuix-blur / miuix-glass，完整暴露 Miuix 公开类型）",
        ":egui 未正确声明对 Miuix 模块的依赖",
    )
    check("maven-publish" in read(ROOT / "build-logic/src/main/kotlin/module.egui-publication.gradle.kts"), "EGUI 使用独立发布约定（com.elegantgeek.egui）", "EGUI 发布约定异常")
    present = all((ROOT / rel).is_file() for rel in REQUIRED_EGUI_SYMBOLS)
    check(present, "全部 10 个 EGUI 公开组件源文件存在", "存在缺失的 EGUI 组件源文件")

    # 所有 :egui 公开顶层类型 / 函数 / 属性都必须带 Eg 前缀（rememberEg* / egThemeColorAt / LocalEgPopupDeck 等带 Eg 的允许）
    top_pat = re.compile(
        r"^(?:public\s+)?(?:(?:expect|actual|sealed|data|value|enum|annotation|abstract|open|inline|operator|infix|suspend|const|lateinit)\s+)*"
        r"(class|interface|object|fun|val|var|typealias)\s+([A-Za-z_]\w*)"
    )
    non_eg = []
    top_count = 0
    for p in iter_paths(ROOT / "egui/src/commonMain/kotlin"):
        if p.suffix != ".kt":
            continue
        for i, line in enumerate(read(p).splitlines(), 1):
            if not line or line[0].isspace():
                continue
            s = line.strip()
            if s.startswith(("internal ", "private ", "@", "package ", "import ")):
                continue
            m = top_pat.match(s)
            if not m:
                continue
            top_count += 1
            name = m.group(2)
            if "Eg" not in name and "eg" not in name:
                non_eg.append(f"{p.name}:{i}:{name}")
    check(not non_eg and top_count >= 40, f"所有公开顶层声明均带 Eg 前缀（{top_count} 个，含 EgEdgeTargetKind）", f"存在非 Eg 前缀公开顶层声明: {non_eg[:8]}")

    edge_txt = read(EGUI_EXT / "EgPopupEdgeGesture.kt")
    check("enum class EgEdgeTargetKind" in edge_txt, "公开类型已命名 EgEdgeTargetKind", "缺少 enum class EgEdgeTargetKind")
    old_edge_refs = []
    for p in iter_paths(ROOT / "egui"):
        if p.suffix == ".kt" and OLD_EDGE_TYPE_RE.search(read(p)):
            old_edge_refs.append(p.relative_to(ROOT).as_posix())
    check(not old_edge_refs, "源码 / 测试无旧名 EdgeTargetKind 引用", f"残留旧类型名: {old_edge_refs[:5]}")
    check("EgEdgeTargetKind" in read(POPUP_DECK), "EgPopupDeck 已同步使用 EgEdgeTargetKind", "EgPopupDeck 未同步 EgEdgeTargetKind")
    check("Demo" not in read(POPUP_DECK), "EgPopupDeck 无 Demo 依赖的过时注释", "EgPopupDeck 仍含 Demo 注释")


# ---------------------------------------------------------------------------
# C EGUI 默认导航栏
# ---------------------------------------------------------------------------
def group_c() -> None:
    group("C EGUI 默认导航栏")
    check(EG_NAV_BAR.is_file(), "EgNavigationBar.kt 存在", "缺少 EgNavigationBar.kt")
    if not EG_NAV_BAR.is_file():
        return
    txt = read(EG_NAV_BAR)
    m = re.search(r"fun\s+EgNavigationBar\s*\((.*?)\)\s*\{", txt, re.S)
    check(m is not None, "EgNavigationBar 函数定义存在", "未找到 EgNavigationBar 函数定义")
    if m:
        sig = m.group(1)
        params = []
        stack: list[str] = []
        pairs = {")": "(", "]": "[", ">": "<", "}": "{"}
        cur = ""
        for ch in sig:
            if ch in "(<[{":
                stack.append(ch)
            elif ch in ")]>}" and stack and stack[-1] == pairs[ch]:
                stack.pop()
            if ch == "," and not stack:
                params.append(cur.strip())
                cur = ""
            else:
                cur += ch
        if cur.strip():
            params.append(cur.strip())
        names = [re.match(r"(\w+)\s*:", p).group(1) for p in params if re.match(r"(\w+)\s*:", p)]
        ok_set = {"items", "selectedIndex", "onSelect", "modifier", "backdrop"}
        check(set(names) == ok_set and len(names) == 5, f"EgNavigationBar 参数白名单: {names}", f"EgNavigationBar 参数异常: {names}")
        check("backdrop: Backdrop? = null" in sig, "backdrop 默认 null（实底回退），传入 Backdrop 使用液态玻璃采样", "backdrop 默认值异常")
        check("modifier: Modifier = Modifier" in sig, "modifier 默认 Modifier（仅宿主布局接入）", "modifier 默认值异常")

    thin_tokens = ["GlassNavigationBar(", "GlassNavigationItem(", "icon = item.icon", "label = item.label", "contentDescription = item.contentDescription"]
    miss_thin = [t for t in thin_tokens if t not in txt]
    check(not miss_thin, "EgNavigationBar 直接调用上游 GlassNavigationBar（薄封装，无复制实现）", f"缺少上游薄封装接线: {miss_thin}")
    copied = ["glassPanel(", "GlassMaterials", "GlassMotion", "Animatable(", "egDragTarget", "egIndicatorBounds", "pointerInput(", "onSizeChanged", "simulate"]
    hit_copied = [t for t in copied if t in txt]
    check(not hit_copied, "EgNavigationBar 不再复制上游指标/拖拽/玻璃实现，无自定材质颜色", f"仍残留复制实现: {hit_copied}")
    check("widthIn(max = " in txt and "NavigationBarMaxWidth" in txt and "NavigationBarHorizontalMargin" in txt, "底部悬浮导航栏仅做最大宽度与水平边距适配", "底部悬浮布局约束缺失")
    check("data class EgNavItem(" in txt, "EgNavItem 数据模型存在", "缺少 EgNavItem")
    check("Alignment.BottomCenter" in txt and "fillMaxWidth" in txt, "EgNavigationBar 渲染为底部居中的悬浮栏", "未检测到底部悬浮布局")
    nav_kdoc_req = ["overlay", "禁止放进", "Scaffold(bottomBar", "Modifier.align(Alignment.BottomCenter)", "NavClearance", "navigationBars"]
    miss_kdoc = [t for t in nav_kdoc_req if t not in txt]
    check(not miss_kdoc, "EgNavigationBar KDoc 明确 overlay 贴底、禁止放入 Scaffold bottomBar 与单份底部余量", f"EgNavigationBar KDoc 缺少 overlay 规范: {miss_kdoc}")


# ---------------------------------------------------------------------------
# D 固定主题色
# ---------------------------------------------------------------------------
def group_d() -> None:
    group("D 固定主题色")
    check(EG_THEME.is_file(), "EgTheme.kt 存在", "缺少 EgTheme.kt")
    if EG_THEME.is_file():
        txt = read(EG_THEME)
        hexes = ["0xFF36D167", "0xFF3482FF", "0xFF7C4DFF", "0xFFFFB21D", "0xFFFF5722", "0xFFE91E63", "0xFF00BCD4"]
        miss = [h for h in hexes if h not in txt]
        check(not miss, "EgThemeColor 7 套固定预设齐全（含默认绿 #36D167）", f"缺少预设色: {miss}")
        syms = [
            "enum class EgThemeColor",
            "enum class EgColorMode",
            "fun egThemeColorAt(",
            "fun rememberEgThemeController(",
            "fun EgTheme(",
            "val Default: EgThemeColor = Green",
            "themeColor == EgThemeColor.System",
            "ColorSchemeMode.MonetSystem",
            "ColorSchemeMode.MonetLight",
            "ColorSchemeMode.MonetDark",
        ]
        miss_sym = [s for s in syms if s not in txt]
        check(not miss_sym, "EgTheme / rememberEgThemeController / EgThemeColor / EgColorMode / egThemeColorAt 完整", f"缺少主题色符号: {miss_sym}")
        check("themeColor == EgThemeColor.System" in txt and "val WithSystem: List<EgThemeColor>" in txt, "EgThemeColor 支持 7 固定预设 + System 跟随系统主题色；EgColorMode 支持 System/Light/Dark 日夜切换", "缺少跟随系统主题色支持")
        check("MiuixTheme(" in txt, "EgTheme 通过 MiuixTheme(controller=...) 插件式覆盖 Miuix 主题（不改 Miuix 源码）", "EgTheme 未通过 MiuixTheme 包装")
    else:
        txt = ""
    check(EG_THEME_TEST.is_file(), "EgThemeTest 存在", "缺少 EgThemeTest")
    if EG_THEME_TEST.is_file():
        t = read(EG_THEME_TEST)
        check("36D167" in t and "EgThemeColor" in t, "EgThemeTest 覆盖默认绿与 7 套预设", "EgThemeTest 覆盖不足")
    egui_kt = ""
    for p in EGUI_EXT.glob("*.kt"):
        egui_kt += read(p)
    check("platformDynamicColors" not in egui_kt, ":egui 全模块无 platformDynamicColors 动态取色引用", ":egui 存在平台动态取色引用")


# ---------------------------------------------------------------------------
# E 牌堆与纯 UI 面板
# ---------------------------------------------------------------------------
def group_e() -> None:
    group("E 牌堆与纯 UI 面板")
    deck_chrome = EGUI_EXT / "EgPopupDeckChrome.kt"
    check(POPUP_DECK.is_file() and deck_chrome.is_file(), "EgPopupDeck.kt / EgPopupDeckChrome.kt 存在", "缺少 EgPopupDeck / Chrome 文件")
    if POPUP_DECK.is_file() and deck_chrome.is_file():
        txt = read(POPUP_DECK) + "\n" + read(deck_chrome)
        must = ["val LocalEgPopupDeck", "fun rememberEgPopupDeckState(", "fun EgPopupDeckHost(", "EgPopupCard", "EgCardRow"]
        miss = [s for s in must if s not in txt]
        check(not miss, "EgPopupDeck 公共 API 完整（Local / State / Host / Card / Row）", f"EgPopupDeck API 缺失: {miss}")
        internal_close = ["internal fun dismissTop(", "internal fun dismissCard(", "internal fun clear(", "internal fun clearImmediately("]
        miss_close = [t for t in internal_close if t not in txt]
        check(not miss_close, "关闭 API 收口为 internal（dismissTop / dismissCard / clear / clearImmediately）", f"关闭 API 未 internal: {miss_close}")
        pub_close = re.findall(r"(?m)^\s*fun\s+(dismissTop|dismissCard|clear|clearImmediately)\s*\(", txt)
        check(not pub_close, "关闭 API 不再以公开函数暴露", f"发现公开关闭 API: {pub_close}")
        check("nextId = 1L" in txt and "_closed.clear()" in txt and "_leaving.clear()" in txt,
              "全关 / clear 后整副重置 nextId=1、清空 _closed 与残留 _leaving", "缺少整副重置状态逻辑")
        check("isHistoryEdge" in txt and "val isHistoryEdge" in txt,
              "HISTORY_RESTORE 顶卡原地完全冻结（EgPopupCardItem 的 isHistoryEdge 冻结分支）",
              "缺少 isHistoryEdge 顶卡冻结分支")
        check(
            "LayerEdgePreview" in txt and "historyX(" in txt and "historyY(" in txt
            and "historyScale(" in txt and "historyRotation(" in txt and "historyAlpha(" in txt,
            "左滑拉回恢复覆盖式预览层（LayerEdgePreview / historyX / historyY / historyScale / historyRotation / historyAlpha）",
            "缺少覆盖式拉回预览层或 history* 姿态公式",
        )
        edge_path = EGUI_EXT / "EgPopupEdgeGesture.kt"
        edge_txt = read(edge_path) if edge_path.is_file() else ""
        restore_syms = [
            "restoreScale", "restoreY", "restoreRotation", "restoreX",
            "restoreDim", "restoreShadow", "restoreTintAlpha",
        ]
        hit_restore = [s for s in restore_syms if s in edge_txt or s in txt]
        check(not hit_restore, "旧左滑居中抬升 restore* 已清除（无 restoreScale/Y/Rotation/X/Dim/Shadow/TintAlpha）",
              f"仍残留旧 restore* 函数: {hit_restore}")
        edge_pose_syms = [
            "const val LayerEdgePreview: Float = 140f", "fun historyX(", "fun historyScale(", "fun historyRotation(",
            "fun historyY(", "fun historyAlpha(", "fun topFollowFactor(", "fun historySpringEase(",
        ]
        miss_h = [s for s in edge_pose_syms if s not in edge_txt]
        freeze_ok = re.search(r"fun\s+topFollowFactor\s*\([^)]*\)\s*:\s*Float\s*=\s*if\s*\([^)]*HISTORY_RESTORE\)\s*0f\s+else\s+1f", edge_txt) is not None
        check(not miss_h and freeze_ok, "EgEdgeDrawPose 含覆盖拉回姿态（LayerEdgePreview=140 / historyX/Y/Scale/Rotation/Alpha / topFollowFactor / historySpringEase）",
              f"EgEdgeDrawPose 覆盖拉回姿态缺失: {miss_h}")
        check("居中抬升" not in txt and "居中抬升" not in edge_txt, "源码 / 注释不再残留 0.11.2「居中抬升」表述", "源码仍含「居中抬升」")
        old_left_push = re.search(r"顶卡[^\n]{0,12}(跟手左移|镜像左移)", txt)
        check(old_left_push is None, "EgPopupDeck 不再描述顶卡跟手左移（左滑顶卡冻结，仅预览卡覆盖拉回）", "EgPopupDeck 仍含顶卡跟手左移描述")
    tab_path = EGUI_EXT / "EgTabContent.kt"
    check(tab_path.is_file(), "EgTabContent.kt 存在（公开 Tab 内容转场组件）", "缺少 EgTabContent.kt")
    if tab_path.is_file():
        tab_txt = read(tab_path)
        pub_tab = re.search(r"@Composable\s+(?:(?:internal|private)\s+)?fun\s+EgTabContent\s*\(", tab_txt)
        check(
            pub_tab is not None and "internal fun EgTabContent" not in tab_txt and "private fun EgTabContent" not in tab_txt
            and re.search(r"fun\s+EgTabContent\s*\(\s*selectedIndex:\s*Int", tab_txt) is not None
            and "Modifier = Modifier" in tab_txt and "content: @Composable (Int) -> Unit" in tab_txt,
            "EgTabContent 公开签名为 (selectedIndex: Int, modifier: Modifier = Modifier, content: @Composable (Int) -> Unit)",
            "EgTabContent 不存在 / 非公开 / 签名不符",
        )
        tab_must = [
            "graphicsLayer", "hideFromAccessibility", "mutableStateListOf", "key(pageIndex)",
            "LaunchedEffect(selectedIndex)", "progress.animateTo",
            "egTabEnterTranslationX(dir, width, p)", "egTabExitTranslationX(dir, width, p)",
            "egTabEnterScaleAt(p)", "egTabExitScaleAt(p)",
            "MiuixTheme.colorScheme.background", "CubicBezierEasing", "tween(", "zIndex(", "TransformOrigin.Center",
        ]
        miss_tab_api = [s for s in tab_must if s not in tab_txt]
        check(not miss_tab_api, "EgTabContent 为常驻页面缓存 + graphicsLayer 转场 + 稳定语义隐藏",
              f"EgTabContent 转场实现缺失: {miss_tab_api}")
        tab_banned = ["clearAndSetSemantics", "AnimatedContent", "slideInHorizontally", "slideOutHorizontally", "scaleIn(", "scaleOut(", "togetherWith",
                      "ExitTransition.None", "fadeIn", "fadeOut", "delayMillis", "SizeTransform", "AnimatedVisibility", ".alpha("]
        hit_tab_banned = [s for s in tab_banned if s in tab_txt]
        check(not hit_tab_banned, "EgTabContent 已移除布局型 AnimatedContent/slide/scale 与淡变路径",
              f"EgTabContent 残留旧转场/淡变路径: {hit_tab_banned}")
        check("alpha = 0f" in tab_txt and "translationX = if (pageIndex < host.current)" in tab_txt,
              "EgTabContent 非活跃缓存页移出屏外并隐藏（不参与命中与绘制）", "缓存页屏外/隐藏接线缺失")
        check(tab_txt.count("background(") >= 2, "EgTabContent 外层与每页均有不透明背景（background( ≥ 2）",
              f"EgTabContent 不透明背景层数不足: {tab_txt.count('background(')}")
        m_dur = re.search(r"const val EgTabTransitionDurationMs: Int = (\d+)", tab_txt)
        m_frac = re.search(r"const val EgTabExitParallaxFraction: Float = ([0-9.]+)f", tab_txt)
        m_exit = re.search(r"const val EgTabExitScale: Float = ([0-9.]+)f", tab_txt)
        m_enter = re.search(r"const val EgTabEnterStartScale: Float = ([0-9.]+)f", tab_txt)
        check(m_dur is not None and 280 <= int(m_dur.group(1)) <= 320
              and m_frac is not None and abs(float(m_frac.group(1)) - 0.25) < 1e-6
              and m_exit is not None and abs(float(m_exit.group(1)) - 0.96) < 1e-6
              and m_enter is not None and abs(float(m_enter.group(1)) - 0.98) < 1e-6,
              "EgTabContent 转场时长 280–320ms、旧页视差 0.25 屏宽、旧页缩放 0.96、新页起始缩放 0.98（常量断言）",
              f"EgTabContent 转场常量异常: dur={m_dur.group(1) if m_dur else None} frac={m_frac.group(1) if m_frac else None} exit={m_exit.group(1) if m_exit else None} enter={m_enter.group(1) if m_enter else None}")
        check("egTabSlideDirection(" in tab_txt and "egTabEnterOffsetPx(" in tab_txt and "egTabExitOffsetPx(" in tab_txt
              and "egTabEnterTranslationX(" in tab_txt and "egTabExitTranslationX(" in tab_txt
              and "egTabEnterScaleAt(" in tab_txt and "egTabExitScaleAt(" in tab_txt,
              "EgTabContent 方向 / 进入偏移 / 旧页视差 / graphicsLayer 平移与缩放纯函数齐备", "EgTabContent 缺少转场纯函数")
        old_uniform = re.search(r"scale[XY]\s*=\s*pose\.scale(?!X|Y)\b", txt)
        check("scaleX = pose.scaleX" in txt and "scaleY = pose.scaleY" in txt and not old_uniform,
              "EgPopupExpandLayer graphicsLayer 使用 pose.scaleX / pose.scaleY", "展开层仍用等比 pose.scale")
    if EXPAND_SCALE.is_file():
        ex = read(EXPAND_SCALE)
        ex_miss = [t for t in [
            "val scaleX: Float", "val scaleY: Float", "val coverScale",
            "1f + (coverScale - 1f) * p", "startLiftPx: Float = 0f", "startScale: Float = 1f",
            "(startS - 1f) * (1f - p)", "startCenterY = cardCenterY - lift",
            "scaleX = scale", "scaleY = scale",
            "CornerShrinkStart", "CornerRoundnessBoost", "cornerRoundness", "cornerShrink", "smoothstep",
            "FadeStart: Float = 0.02f", "ScaledFadeEnd: Float = 0.16f",
            "ExpandPageFadeStart: Float = 0.02f", "ExpandPageFadeEnd: Float = 0.42f",
            "BlendStart: Float = 0.52f", "BlendEnd: Float = 0.92f",
            "ExpandSpringDamping: Float = 0.74f", "ExpandSpringResponse: Float = 0.36f",
            "CollapseSpringDamping: Float = 0.92f", "CollapseSpringResponse: Float = 0.58f",
            "fun contentBlendAlpha(progress: Float): Float",
            "fun expandPageAlpha(progress: Float): Float",
        ] if t not in ex]
        check(not ex_miss, "EgPopupExpandScale 等比展开（含 startLiftPx/startScale 无缝起始姿态）+ 圆角圆润曲线（CornerShrinkStart / CornerRoundnessBoost）", f"展开姿态缺少: {ex_miss}")
        check(
            "easeOutCubic" not in ex and "sqrt(scaleX" not in ex and "scale = sqrt(" not in ex,
            "EgPopupExpandScale 不再非等比拉伸（无 easeOutCubic 高领先 / 几何平均缩放）",
            "仍残留非等比展开公式",
        )
        check("CornerShrinkStart: Float = 0.82f" in ex, "圆角收拢推迟到 CornerShrinkStart = 0.82", "CornerShrinkStart 不是 0.82")
    else:
        fail("缺少 EgPopupExpandScale.kt")
    # 0.19.0 新交互：删除小横条；顶部 macOS 交通灯（红 × 关闭 / 黄 − 最小化 / 绿 + 放大）1:1 复刻
    check(not (EGUI_EXT / "EgQueueSwipe.kt").exists(), "旧 EgQueueSwipe.kt 已删除（整卡上滑排队彻底移除）", "EgQueueSwipe.kt 仍存在")
    check(not (EGUI_EXT / "EgExpandGesture.kt").exists(), "旧 EgExpandGesture.kt 已删除（横条交互彻底移除）", "EgExpandGesture.kt 仍存在")
    router_path = EGUI_EXT / "EgDeckTouchRouter.kt"
    if router_path.is_file():
        rt = read(router_path)
        rt_must = ["abs(totalDx) >= abs(totalDy)", "startSwipe(totalDx)", "consumeDown = false",
                   "EgDeckSession.BODY -> EgDeckRelease(zone, blankToggle = false)"]
        miss_rt = [t for t in rt_must if t not in rt]
        check(not miss_rt, "EgDeckTouchRouter：卡身纵向不认领不消费（放行 internal scroll）；顶部按钮区属于 BODY 且 down 不消费；仅横向主轴切卡",
              f"EgDeckTouchRouter 新交互逻辑缺失: {miss_rt}")
        rt_banned = ["HANDLE", "handle-passive", "val handle:", "onQueueClaim", "onQueueDrag", "onQueueRelease",
                     "queueThresholdPx", "queueCommitted", "EgQueueSwipe", "(-totalDy)", "onHandleClaim",
                     "onHandleRelease", "onBodyClaim", "onBodyRelease", "handleCommitDragPx", "handleFollowDragPx",
                     "bodyThresholdPx", "EgExpandGesture"]
        hit_rt_banned = [t for t in rt_banned if t in rt]
        check(not hit_rt_banned, "EgDeckTouchRouter 已彻底移除小横条 HANDLE 区 / 整卡上滑队列 / 上滑关闭",
              f"EgDeckTouchRouter 仍残留旧交互: {hit_rt_banned}")
    else:
        fail("缺少 EgDeckTouchRouter.kt")
    deck_must = ["EgPopupTrafficLights", "PopupWindowBarHeight", "PopupTrafficLightSize", "PopupTrafficLightHitSize",
                 "Color(0xFFFF5F57)", "Color(0xFFFEBC2E)", "Color(0xFF28C840)", "Color(0xFFC8C8CC)",
                 "onClose", "onMinimize", "onExpand", "state.hide()", "state.expandTop()",
                 "folmeSpring", "ExpandSpringDamping", "CollapseSpringDamping",
                 "openCardAlpha", "openPageAlpha", "collapsePageAlpha", "collapseCardAlpha", "ExpandFrameComplete", "CollapseShrinkStart",
                 "FastOutSlowInEasing", "exitProgress", "EgPopupTrafficLights(\n",
                 "PopupCardAspectRatio", "aspectRatio(EgTokens.PopupCardAspectRatio)", "fillMaxHeight()",
                 "verticalScroll(rememberScrollState(), enabled = interactive)", "weight(1f)",
                 "drawWithContent", "clipPath(", "state.goPrevious()", "translationY = edgeY + enterTranslationY"]
    miss_deck_expand = [t for t in deck_must if t not in txt]
    check(not miss_deck_expand, "EgPopupDeckHost：macOS 交通灯三按钮（关闭/隐藏/放大）+ 卡牌竖版比例 + 正文纵向滚动 + 程序化展开裁剪",
          f"EgPopupDeckHost 新交互接线缺失: {miss_deck_expand}")
    deck_banned = [t for t in ["EgQueueSwipe", "onQueueClaim", "onQueueDrag", "onQueueRelease", "queueThresholdPx",
                               "queueCommitted", "queueSettle", "queueDragUpPx", "queueActive", "queueDragCardId",
                               "queueThreshold", "queueNextProgress", "queueTopScale", "queueJob",
                               "EgExpandGesture", "onHandleClaim", "onHandleRelease", "onBodyClaim", "onBodyRelease",
                               "bodyThresholdPx", "handleLiftPx", "expandStartLift", "elasticTopLiftAt",
                               "state.dismissCard(top.id)", "dragLift", "PopupHandleTouchHeight", "PopupHandleVisualWidth",
                               "PopupHandleVisualHeight", "PopupCloseButtonSize", "GlassIconButton",
                               "MiuixIcons.Symbol.Close1", "rememberSymbolPainter", "onHandleGeometry",
                               "handleRect", "handle-passive"] if t in txt]
    check(not deck_banned, "EgPopupDeckHost 已彻底移除小横条 / 旧玻璃关闭按钮 / 整卡上滑排队 / 上滑关闭", f"仍残留旧实现: {deck_banned}")
    check("POPUP_EXPAND_MS" not in txt and "CubicBezierEasing(0.4f" not in txt, "EgPopupDeckHost 已改用 Miuix folmeSpring + 互补融合（无固定 420ms 曲线）", "仍残留固定 420ms 展开动画")
    tokens_txt = read(EGUI_EXT / "EgTokens.kt") if (EGUI_EXT / "EgTokens.kt").is_file() else ""
    tokens_must = ["const val PopupCardAspectRatio: Float = 0.70f", "val PopupWindowBarHeight: Dp = 42.dp",
                   "val PopupTrafficLightSize: Dp = 16.dp", "val PopupTrafficLightHitSize: Dp = 28.dp",
                   "const val POPUP_EXIT_MS: Int = 240"]
    tokens_miss = [t for t in tokens_must if t not in tokens_txt]
    check(not tokens_miss, "EgTokens：竖版卡牌比例 0.70 + macOS 交通灯尺寸（窗口栏 42dp / 圆点 16dp / 触控 28dp）+ 关闭 240ms", f"EgTokens 缺失: {tokens_miss}")
    tokens_banned = [t for t in ["PopupHandleTouchHeight", "PopupHandleVisualWidth", "PopupHandleVisualHeight", "PopupCloseButtonSize"] if t in tokens_txt]
    check(not tokens_banned, "EgTokens 已移除小横条与旧关闭按钮尺寸 token", f"EgTokens 仍残留旧 token: {tokens_banned}")
    build_txt = read(ROOT / "egui/build.gradle.kts")
    check("miuixIconsSymbol" not in build_txt, ":egui 不再需要 miuixIconsSymbol 显式依赖（交通灯为自绘 macOS 1:1 三色圆）", "egui/build.gradle.kts 仍声明 miuixIconsSymbol")
    edge_txt2 = read(EGUI_EXT / "EgPopupEdgeGesture.kt") if (EGUI_EXT / "EgPopupEdgeGesture.kt").is_file() else ""
    check("HistoryCommitStiffness: Float = 300f" in edge_txt2 and "HistoryCommitDampingRatio: Float = 0.92f" in edge_txt2 and "val c1 = 1.22f" in edge_txt2,
          "左滑拉回弹簧已放慢变柔（HistoryCommitStiffness 300 / HistoryCommitDampingRatio 0.92 / c1 1.22）",
          "左滑拉回弹簧参数未更新")
    strings_path = EGUI_EXT / "EgStrings.kt"
    if strings_path.is_file():
        st = read(strings_path)
        st_must = ["enum class EgLanguage", "val LocalEgLanguage", "fun EgLanguageProvider(", "object EgStrings", "fun eglcPanelTexts(", "fun egmPanelTexts(", "fun cancel(", "fun confirm("]
        miss_st = [t for t in st_must if t not in st]
        check(not miss_st, "SDK 内置中英文系统（EgLanguage / LocalEgLanguage / EgLanguageProvider / EgStrings 中英双语面板与默认按钮文案）",
              f"EgStrings 缺失: {miss_st}")
        check("EgLanguage.Chinese" in st and "EgLanguage.English" in st, "EgStrings 同时提供中文与英文文案", "缺少中文或英文文案")
    else:
        fail("缺少 EgStrings.kt")
    theme_txt = read(EGUI_EXT / "EgTheme.kt") if (EGUI_EXT / "EgTheme.kt").is_file() else ""
    check("language: EgLanguage? = null" in theme_txt and "LocalEgLanguage provides resolvedLanguage" in theme_txt,
          "EgTheme 支持 language 参数并注入 LocalEgLanguage", "EgTheme 未接入语言参数")
    popup_src = (read(EGUI_EXT / "EgPopupDeck.kt") if (EGUI_EXT / "EgPopupDeck.kt").is_file() else "") + "\n" + (read(EGUI_EXT / "EgPopupDeckChrome.kt") if (EGUI_EXT / "EgPopupDeckChrome.kt").is_file() else "")
    check("EgStrings.cancel(language)" in popup_src and "EgStrings.confirm(language)" in popup_src,
          "排队卡片取消 / 确认空文案走 SDK 内置中英文默认值", "弹窗默认按钮未接入 EgStrings")
    banned_dialog_src = ["GlassDialog", "AlertDialog", "BasicAlertDialog"]
    hit_dialog = []
    for kt in EGUI_EXT.glob("*.kt"):
        t = read(kt)
        for b in banned_dialog_src:
            if b in t:
                hit_dialog.append(f"{kt.name}:{b}")
    check(not hit_dialog, "SDK 自身不再包含任何非排队弹窗（无 GlassDialog / AlertDialog / BasicAlertDialog；所有弹窗只走 EgPopupDeck）",
          f"SDK 源码仍含其它弹窗: {hit_dialog}")
    eglc_txt = read(EGUI_EXT / "EgEglcPanel.kt")
    eglc_lazy = all(t in eglc_txt for t in ["LazyColumn(", "items(", "key = { it.id }", "heightIn(max = EgEglcLogListMaxHeight)", "derivedStateOf { state.visibleEntries }", "EgEglcLogListMaxHeight = 420.dp"])
    check(eglc_lazy and "state.visibleEntries.forEach" not in eglc_txt, "EgEglcPanel 日志列表使用有界高度 LazyColumn 懒加载 + 稳定 key", "EgEglcPanel 日志列表仍非懒加载")
    check("resolvedTexts = texts ?: EgStrings.eglcPanelTexts" in read(EGUI_EXT / "EgEglcPanel.kt")
          and "resolvedTexts = texts ?: EgStrings.egmPanelTexts" in read(EGUI_EXT / "EgEgmPanel.kt"),
          "EgEglcPanel / EgEgmPanel 默认自动使用内置中英文文案（texts 可省略）", "面板未默认走 EgStrings 文案")
    panel_ok = True
    for p in PANEL_FILES:
        if not p.is_file():
            panel_ok = False
            fail(f"缺少面板文件: {p.name}")
            continue
        txt = read(p)
        bad = [
            s for s in [
                "java.io", "java.net", "java.nio", "android.content.Context",
                "ProcessBuilder", "Runtime.getRuntime", "System.loadLibrary",
                "HttpURLConnection", "okhttp", "ktor", "Dispatchers.IO", "File(",
            ] if s in txt
        ]
        if bad:
            fail(f"{p.name} 含非纯 UI 依赖: {bad}")
            panel_ok = False
        if "texts: Eg" not in txt or "state: Eg" not in txt:
            fail(f"{p.name} 未使用 state/texts 注入")
            panel_ok = False
    if panel_ok:
        ok("EgEglcPanel / EgEgmPanel 为纯 UI 面板（state/texts 注入，无 IO/网络/进程/文件调用）")


# ---------------------------------------------------------------------------
# F 无 Demo / 无 APK / 无精简包
# ---------------------------------------------------------------------------
def group_f() -> None:
    group("F 仓库纯度（无历史模块 / Demo / APK / 旧方案残留）")
    check(not (ROOT / EGUI_NATIVE_LEGACY).exists(), "无历史 View 模块目录", "存在历史 View 模块目录")
    check(not (ROOT / "egui-app").exists(), "无 egui-app / Demo 模块目录", "存在 egui-app 目录")
    check(not (ROOT / "simplify").exists(), "无旧减法方案目录", "存在旧方案目录")
    check((ROOT / "tools/check_egui_architecture.py").is_file(), "检查脚本为 tools/check_egui_architecture.py", "缺少新检查脚本")
    for bad_tool in ("tools/check_i18n.py", OLD_CHECK_SCRIPT, OLD_BUILD_SCRIPT):
        check(not (ROOT / bad_tool).exists(), f"无旧工具 {bad_tool}", f"存在旧工具 {bad_tool}")

    apk_files, simplify_files, app_plugins = [], [], []
    for p in iter_repo_paths():
        rel = p.relative_to(ROOT).as_posix()
        if p.suffix == ".apk":
            apk_files.append(rel)
        if "EGUI-SIMPLIFY" in p.name or p.name == "apply_egui_simplification.py":
            simplify_files.append(rel)
        if p.name.endswith(".gradle.kts"):
            if "com.android.application" in read(p):
                app_plugins.append(rel)
    check(not apk_files, "仓库内无 APK 文件", f"发现 APK 文件: {apk_files[:5]}")
    check(not simplify_files, "仓库内无旧方案 zip / 脚本残留", f"发现旧方案残留: {simplify_files[:5]}")
    check(not app_plugins, "无 Android application 模块（无 Demo / APK 壳）", f"发现 application 插件: {app_plugins[:5]}")

    # AndroidManifest 不得有 LAUNCHER Activity（SDK 库模块允许空/manifest）
    launcher = []
    for p in iter_repo_paths():
        if p.name != "AndroidManifest.xml":
            continue
        t = read(p)
        if "android.intent.category.LAUNCHER" in t or "android.intent.action.MAIN" in t:
            launcher.append(p.relative_to(ROOT).as_posix())
    check(not launcher, "仓库内无启动入口 Manifest（无 Demo 壳）", f"发现启动入口 Manifest: {launcher[:5]}")

    # 文本残留扫描（检查脚本自身允许出现守门 token）
    refs = []
    self_rel = "tools/check_egui_architecture.py"
    scan_exts = {".kt", ".kts", ".md", ".py", ".toml", ".properties", ".json", ".txt", ".sh", ".yml", ".yaml"}
    for p in iter_repo_paths():
        if p.suffix not in scan_exts:
            continue
        rel = p.relative_to(ROOT).as_posix()
        if rel in {self_rel, "tools/miuix-upstream-0.9.5.sha256"}:
            continue
        if REPO_FORBIDDEN_REF_RE.search(read(p)):
            refs.append(rel)
    check(not refs, "源码 / 构建 / 工具 / 文档无历史模块 / Demo / 旧方案残留引用", f"发现旧引用文件 {len(refs)} 个: {refs[:8]}")


# ---------------------------------------------------------------------------
# G 版本与 Maven 打包
# ---------------------------------------------------------------------------
def group_g() -> None:
    group("G 版本与 Maven 打包")
    bc = read(ROOT / "build-logic/src/main/kotlin/BuildConfig.kt")
    check(f'EGUI_SDK_VERSION = "{EGUI_VERSION}"' in bc, f"BuildConfig EGUI_SDK_VERSION = {EGUI_VERSION}", f"EGUI_SDK_VERSION 不是 {EGUI_VERSION}")
    check('LIBRARY_VERSION = "0.9.5"' in bc, "BuildConfig LIBRARY_VERSION = 0.9.5（上游基线）", "LIBRARY_VERSION 不是 0.9.5")
    check('MIN_SDK = 24' in bc and 'APPLICATION_ID = "top.yukonga.miuix.uitest"' in bc, "BuildConfig 保留上游常量（MIN_SDK / APPLICATION_* / getGitVersionCode）", "BuildConfig 未保留上游常量")
    egui_build = read(ROOT / "egui/build.gradle.kts")
    check(EGUI_VERSION in egui_build, f":egui 构建注释版本为 {EGUI_VERSION}", f":egui 构建注释版本不是 {EGUI_VERSION}")

    pkg = read(ROOT / "tools/package_egui_maven.py")
    modules = ["miuix-core", "miuix-squircle", "miuix-material", "miuix-icons-symbol", "miuix-ui", "miuix-blur", "miuix-glass"]
    miss_mod = [m for m in modules if f'"{m}"' not in pkg]
    check(not miss_mod, "Maven 打包脚本纳入 :egui 依赖闭包的 7 个完整 Miuix 模块", f"打包脚本缺少 Miuix 模块: {miss_mod}")
    check("com/elegantgeek/egui" in pkg and "EGUI-{egui_ver}-maven.zip" in pkg, "Maven 打包同时包含 EGUI 与 Miuix 坐标", "Maven 打包路径异常")
    check("simplified" not in pkg.lower() and "simplify" not in pkg.lower(), "打包脚本不再含精简 Miuix 表述", "打包脚本仍含精简表述")

    tpl = read(ROOT / "tools/SDK-MAVEN-README.md")
    tpl_bad = [t for t in ["精简", "simplify", "SIMPLIFY", EGUI_NATIVE_LEGACY, OLD_CHECK_BASENAME] if t in tpl]
    check(not tpl_bad, "Maven zip 说明模板描述完整上游 Miuix + EGUI 插件层", f"说明模板残留旧表述: {tpl_bad}")
    check("完整上游 Miuix" in tpl and "@@EGUI_VERSION@@" in tpl and "@@MIUIX_VERSION@@" in tpl, "Maven zip 说明模板含版本占位与完整上游说明", "说明模板内容不完整")
    check(EGUI_NATIVE_LEGACY not in pkg and OLD_CHECK_BASENAME not in pkg, "打包脚本无历史模块 / 旧脚本引用", "打包脚本残留旧引用")


# ---------------------------------------------------------------------------
# H 文档与 Skill
# ---------------------------------------------------------------------------
def group_h() -> None:
    group("H 文档与 Skill")
    # README 仍需完整架构 token；Skill 按 EGS V5 精简，只守关键边界，细节以源码 / CLI 为准。
    readme = ROOT / "README.md"
    doc_txt = read(DOCS_INTERNAL) if DOCS_INTERNAL.is_file() else ""
    if not readme.is_file():
        fail("缺少 README.md")
    else:
        txt = read(readme)
        miss = [t for t in DOC_REQUIRED if t not in txt]
        check(not miss, f"README 含完整 {EGUI_VERSION} 架构说明", f"README 缺少 token: {miss}")
        bad = DOC_FORBIDDEN_RE.findall(txt)
        check(not bad, "README 无旧架构残留", f"README 残留旧 token: {sorted(set(bad))}")
        check("Box(Modifier.fillMaxSize())" in txt and "Modifier.align(Alignment.BottomCenter)" in txt and "EgTabContent(selectedIndex = page)" in txt and "NavClearance(88.dp)" in txt,
              "README 宿主模板：EgNavigationBar 用根级 Box overlay + Alignment.BottomCenter 贴底，EgTabContent 只包内容，底部一份余量",
              "README 缺少 overlay 宿主模板")
        check("Scaffold(bottomBar = {" not in txt, "README 不再给出 Scaffold(bottomBar) 导航栏模板", "README 仍残留 Scaffold(bottomBar) 模板")
        check("禁止放进 `Scaffold(bottomBar" in txt and "内容可从导航栏下方滚过" in txt,
              "README 明确禁止 bottomBar 并说明真悬浮验收", "README 缺少导航栏禁 bottomBar / 真悬浮说明")
        check("desktopTest" in txt and "egui api --check" in txt and "ci.yml" in txt,
              "README 说明 Compose UI 测试 / API 快照 / CI", "README 缺少测试、API 快照或 CI 说明")

    if not DOCS_INTERNAL.is_file():
        fail("缺少 docs/EGUI-SKILL.md")
        return
    base = md5_file(DOCS_INTERNAL)
    for p in DOCS_EXT:
        if not p.is_file():
            fail(f"缺少外部 Skill 副本: {p}")
        elif md5_file(p) != base:
            fail(f"外部 Skill 副本与仓库 docs/EGUI-SKILL.md 不一致: {p}")
        else:
            ok(f"外部文档与仓库源一致: {p}")
    fm = doc_txt.split("---", 2)[1] if doc_txt.startswith("---") and doc_txt.count("---") >= 2 else doc_txt[:400]
    check(f'version: "{SKILL_VERSION}"' in fm and SKILL_VERSION_TAG in fm, f"docs/EGUI-SKILL.md frontmatter 版本 {SKILL_VERSION_TAG} / {SKILL_VERSION}", "EGUI-SKILL.md 版本标记异常")
    desc_line = next((l for l in fm.splitlines() if l.startswith("description:")), "")
    check(desc_line.startswith(f'description: "{SKILL_VERSION_TAG} · '), "Skill description 以 V<版本> · 一句话简介 开头（EGS V5）", f"Skill description 前缀不合规: {desc_line[:80]}")
    bad_expand = [t for t in [
        "scaleX==scaleY", "scaleX == scaleY", "严格等比", "非等比",
        "restoreScale", "restoreY", "restoreRotation", "restoreX", "restoreDim", "restoreShadow", "restoreTintAlpha",
        "居中抬升",
        "fadeIn", "fadeOut", "0.965f", "0.985f", "delayMillis", "SizeTransform(clip",
    ] if t in doc_txt]
    check(not bad_expand, "docs/EGUI-SKILL.md 无旧动画表述", f"文档残留旧动画表述: {bad_expand}")
    skill_req = [
        EGUI_VERSION, SKILL_VERSION_TAG, f"com.elegantgeek.egui:egui:{EGUI_VERSION}",
        "top.yukonga.miuix.kmp", "EgNavigationBar", "EgPopupDeck", "EgTabContent", "EgTheme",
        "EgEglcPanel", "EgEgmPanel", "EgLanguage", "EgLanguageProvider", "EgStrings",
        "牌堆打开时整屏只有牌堆", "不得在牌堆层 / `EgPopupDeckHost` 之后渲染任何 `EgNavigationBar` 副本",
        "新加卡片", "dismissTop()", "internal", "禁止包 Scaffold / EgNavigationBar", "导航栏固定",
        "禁止裸", "所有弹窗", "GlassDialog", "AlertDialog", "layerBackdrop", "GlassNavigationBar",
        "verticalScroll", "整卡上滑", "macOS 交通灯", "最小化", "放大", "clipPath", "historyX",
        "LazyColumn", "ADB", "miuix-icons-symbol", "overrideLibrary", "egui api --check",
        "desktopTest", "egui scaffold", "禁止放进 `Scaffold(bottomBar", "Alignment.BottomCenter",
        "NavClearance", "88.dp", "内容可从导航栏下方滚过", "WindowInsets.navigationBars",
    ]
    miss_skill = [t for t in skill_req if t not in doc_txt]
    check(not miss_skill, "docs/EGUI-SKILL.md 含关键接线边界、关闭 API internal、单底栏/牌堆层级与验收命令", f"Skill 缺少关键边界: {miss_skill}")
    check("牌堆同层副本" not in doc_txt and "在 `EgPopupDeckHost` 之后渲染同一条 `EgNavigationBar(backdrop = null)`" not in doc_txt,
          "docs/EGUI-SKILL.md 无牌堆同层导航副本旧规则", "Skill 仍残留牌堆同层导航副本规则")
    check(not re.search(r"\| 状态方法 \|[^\n]*`dismissTop\(\)`", doc_txt), "状态方法表不再把关闭 API 列为宿主公开方法", "状态方法表仍公开关闭 API")
    check("Scaffold(bottomBar = { EgNavigationBar" not in doc_txt and "只挂 `Scaffold` content 内层 Box" not in doc_txt,
          "docs/EGUI-SKILL.md 已移除 Scaffold bottomBar 旧导航栏接入规范", "Skill 仍残留 Scaffold bottomBar 旧规范")
    cli_txt = read(ROOT / "tools/egui_cli.py")
    sg_tmpl = cli_txt.split("SG_TEMPLATE = '''", 1)[1].split("'''", 1)[0] if "SG_TEMPLATE = '''" in cli_txt else ""
    check("Modifier.align(Alignment.BottomCenter)" in sg_tmpl and "NavClearance" in sg_tmpl and "WindowInsets.systemBars" in sg_tmpl,
          "egui scaffold 模板使用根级 Box + Alignment.BottomCenter overlay 与单份 NavClearance + systemBars",
          "egui scaffold 模板缺少 overlay 导航栏 / 单份余量")
    sg_imports = ["import top.yukonga.miuix.kmp.blur.layerBackdrop", "import top.yukonga.miuix.kmp.icon.symbol.HomeScreen", "import top.yukonga.miuix.kmp.icon.symbol.AppSettings"]
    miss_imp = [i for i in sg_imports if i not in sg_tmpl]
    check(not miss_imp and "import androidx.compose.foundation.layout.calculateBottomPadding" not in sg_tmpl,
          "egui scaffold 模板导入完整（layerBackdrop / HomeScreen / AppSettings，无无效 PaddingValues 扩展导入）",
          f"egui scaffold 模板导入缺失或无效: {miss_imp}")
    sg_code = "\n".join(l for l in sg_tmpl.splitlines() if not l.strip().startswith(("*", "/**", "//")))
    check("bottomBar =" not in sg_code and not re.search(r"(?<![A-Za-z0-9_])Scaffold\s*\(", sg_code) and "basic.Scaffold" not in sg_tmpl,
          "egui scaffold 模板不含 Scaffold(bottomBar) 占位布局", "egui scaffold 模板仍使用 Scaffold / bottomBar")
    check("禁止放进 Scaffold(bottomBar" in cli_txt and "必须以 overlay 贴底" in cli_txt and "未放在 Scaffold(bottomBar" not in cli_txt,
          "egui audit 要求 EgNavigationBar overlay 贴底并禁止 Scaffold bottomBar", "egui audit 导航栏规则仍是旧版")

    # 测试与 CI 门禁（把机械约束放进架构检查，避免 Skill 堆命令）
    desktop_tests = list((ROOT / "egui/src/desktopTest").rglob("*UiTest.kt")) if (ROOT / "egui/src/desktopTest").is_dir() else []
    check(len(desktop_tests) >= 3, f"存在真实 Compose UI 测试（desktopTest，{len(desktop_tests)} 个 *UiTest.kt）", "缺少 desktopTest Compose UI 测试")
    build_txt = read(ROOT / "egui/build.gradle.kts")
    check('jvm("desktop")' in build_txt and "desktopTest" in build_txt and "ui.test" in build_txt,
          "egui/build.gradle.kts 配置 desktop 测试目标与 Compose UI test 依赖", "desktop 测试目标配置不完整")
    pub_txt = read(ROOT / "build-logic/src/main/kotlin/module.egui-publication.gradle.kts")
    check("DesktopPublication" in pub_txt and "enabled = false" in pub_txt,
          "DesktopPublication 发布任务已禁用（desktop 目标不发布）", "未禁用 DesktopPublication 发布任务")
    ci = ROOT / ".github/workflows/ci.yml"
    rel = ROOT / ".github/workflows/release.yml"
    check(ci.is_file() and "desktopTest" in read(ci) and "check_egui_architecture.py" in read(ci) and "api --check" in read(ci),
          "CI workflow 覆盖架构检查 / API 快照 / Android + desktopTest", "CI workflow 缺失或未覆盖门禁")
    check(rel.is_file() and "publishAllPublicationsToLocalRepository" in read(rel) and "gh release" in read(rel),
          "release workflow 覆盖 tag 发版", "release workflow 缺失")
    api_snap = ROOT / "tools/egui-public-api.txt"
    check(api_snap.is_file() and len(api_snap.read_text().splitlines()) > 20, "公开 API 快照 tools/egui-public-api.txt 存在", "缺少公开 API 快照")
    cli_txt = read(ROOT / "tools/egui_cli.py")
    check("--check" in cli_txt and "--update" in cli_txt and "API snapshot mismatch" in cli_txt,
          "egui api 支持 --check / --update 快照校验", "egui api 缺少快照校验")


def main() -> int:
    print("=" * 64)
    print(f"EGUI {EGUI_VERSION} 架构检查（完整上游 Miuix + :egui 插件层）")
    print("=" * 64)
    group_a()
    group_b()
    group_c()
    group_d()
    group_e()
    group_f()
    group_g()
    group_h()
    print("\n" + "=" * 64)
    print(f"EGUI {EGUI_VERSION} 架构检查  |  PASS={PASS}  FAIL={FAIL}  WARN={WARN}")
    print("=" * 64)
    if FAIL:
        print("检查未通过（FAIL）。")
        return 1
    print("检查全部通过（PASS）。")
    return 0


if __name__ == "__main__":
    sys.exit(main())
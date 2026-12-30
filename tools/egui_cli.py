#!/usr/bin/env python3
"""EGUI 配套 CLI（零依赖）：版本 / 环境自检 / 宿主接线审计 / 宿主骨架生成 / 公开 API 概览。

退出码：0 通过（可有 WARN），1 FAIL 或 doctor 异常，2 用法 / 文件错误。
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import subprocess
import sys
from pathlib import Path

EGUI_REPO = Path(os.environ.get("EGUI_REPO", Path(__file__).resolve().parent.parent))
SKILL_LOCAL = [
    Path("/home/user/.doubao/agent_mode/workspace/.user_skills/egui/SKILL.md"),
    Path("/home/user/Doubao/chats/38461138180043522/EGUI-Skill-开发文档.md"),
    Path("/home/user/Doubao/chats/38461392656094210/EGUI-Skill-开发文档.md"),
]
NAV_ALLOWED = {"items", "selectedIndex", "onSelect", "modifier", "backdrop"}
OLD_TOKENS = [
    "EgQueueSwipe", "onQueueClaim", "EgExpandGesture", "PopupHandle",
    "PopupCloseButtonSize", "adbCommand", "connectionHint",
]


def sdk_version() -> str:
    cfg = EGUI_REPO / "build-logic/src/main/kotlin/BuildConfig.kt"
    m = re.search(r'EGUI_SDK_VERSION\s*=\s*"([^"]+)"', cfg.read_text()) if cfg.is_file() else None
    return m.group(1) if m else "unknown"


def skill_version() -> str:
    p = EGUI_REPO / "docs/EGUI-SKILL.md"
    m = re.search(r'V(\d+\.\d+\.\d+)', p.read_text(errors="ignore")) if p.is_file() else None
    return m.group(1) if m else "unknown"


def md5(p: Path) -> str:
    return hashlib.md5(p.read_bytes()).hexdigest() if p.is_file() else "-"


def cmd_version(args) -> int:
    print(f"EGUI SDK {sdk_version()} / Skill V{skill_version()}")
    print(f"repo: {EGUI_REPO}")
    return 0


def cmd_doctor(args) -> int:
    ok = True
    print(f"EGUI SDK {sdk_version()} / Skill V{skill_version()}")
    arch = EGUI_REPO / "tools/check_egui_architecture.py"
    if arch.is_file():
        r = subprocess.run([sys.executable, str(arch)], cwd=str(EGUI_REPO), capture_output=True, text=True)
        tail = [l for l in r.stdout.splitlines() if "PASS=" in l or "检查" in l][-2:]
        print("architecture:", " | ".join(tail) if tail else f"exit {r.returncode}")
        ok = ok and r.returncode == 0
    else:
        print("architecture: missing tools/check_egui_architecture.py")
        ok = False
    docs = EGUI_REPO / "docs/EGUI-SKILL.md"
    base = md5(docs)
    print(f"skill md5: {base} ({docs.stat().st_size if docs.is_file() else 0} B)" if docs.is_file() else "skill md5: -")
    for copy in SKILL_LOCAL:
        if copy.is_file():
            same = md5(copy) == base
            print(f"{'OK ' if same else 'BAD'} copy {copy}")
            ok = ok and same
        else:
            print(f"--  copy not present: {copy}")
    print("RESULT", "PASS" if ok else "FAIL")
    return 0 if ok else 1


def _scan_files(root: Path):
    exts = {".kt", ".kts", ".java", ".xml"}
    skip = {"build", ".gradle", ".git", ".kotlin", ".idea", "node_modules", ".deps", ".refs", ".notes"}
    for base, dirs, files in os.walk(root):
        dirs[:] = [d for d in dirs if d not in skip]
        for f in files:
            p = Path(base) / f
            if p.suffix in exts:
                yield p


def _strip_kotlin_comments_and_strings(text: str) -> str:
    """用空格替换 Kotlin/Java 注释与字符串/字符字面量，保留换行与代码结构，避免注释/文案触发 audit 误报。"""
    out = []
    i, n = 0, len(text)
    while i < n:
        c = text[i]
        nxt = text[i + 1] if i + 1 < n else ""
        if c == "/" and nxt == "/":
            j = text.find("\n", i)
            if j == -1:
                j = n
            out.append(" " * (j - i))
            i = j
        elif c == "/" and nxt == "*":
            depth = 1
            j = i + 2
            while j < n and depth > 0:
                if text.startswith("/*", j):
                    depth += 1
                    j += 2
                elif text.startswith("*/", j):
                    depth -= 1
                    j += 2
                else:
                    j += 1
            chunk = text[i:j]
            out.append("".join("\n" if ch == "\n" else " " for ch in chunk))
            i = j
        elif text.startswith('"""', i):
            j = i + 3
            while j < n and not text.startswith('"""', j):
                j += 1
            j = min(n, j + 3)
            chunk = text[i:j]
            out.append("".join("\n" if ch == "\n" else " " for ch in chunk))
            i = j
        elif c in ('"', "'"):
            quote = c
            j = i + 1
            while j < n:
                if text[j] == "\\":
                    j += 2
                    continue
                if text[j] == quote:
                    j += 1
                    break
                if text[j] == "\n":
                    break
                j += 1
            chunk = text[i:j]
            out.append("".join("\n" if ch == "\n" else " " for ch in chunk))
            i = j
        else:
            out.append(c)
            i += 1
    return "".join(out)

def _call_args(text: str, open_idx: int) -> tuple[str, int]:
    """从 '(' 后开始取顶层实参文本，返回 (args_text, close_idx)。"""
    depth = 1
    i = open_idx + 1
    while i < len(text) and depth:
        ch = text[i]
        if ch == "(":
            depth += 1
        elif ch == ")":
            depth -= 1
            if depth == 0:
                return text[open_idx + 1:i], i
        i += 1
    return text[open_idx + 1:i], i


def _named_args(args_text: str) -> list[str]:
    """提取顶层具名参数名（忽略嵌套括号）。"""
    out, depth, cur = [], 0, ""
    for ch in args_text:
        if ch in "([{<":
            depth += 1
        elif ch in ")]}>" and depth > 0:
            depth -= 1
        if ch == "," and depth == 0:
            m = re.match(r"\s*(\w+)\s*=", cur)
            if m:
                out.append(m.group(1))
            cur = ""
        else:
            cur += ch
    m = re.match(r"\s*(\w+)\s*=", cur)
    if m:
        out.append(m.group(1))
    return out


def cmd_audit(args) -> int:
    root = Path(args.project).resolve()
    if not root.is_dir():
        print(f"project not found: {root}", file=sys.stderr)
        return 2
    errors: list[str] = []
    warnings: list[str] = []
    files = list(_scan_files(root))
    raw_texts = {p: p.read_text(errors="ignore") for p in files}
    all_raw_text = "\n".join(raw_texts.values())
    texts = {p: (_strip_kotlin_comments_and_strings(t) if p.suffix in (".kt", ".kts") else t) for p, t in raw_texts.items()}
    all_text = "\n".join(texts.values())
    expected = sdk_version()

    # dependency version
    deps = re.findall(r"com\.elegantgeek\.egui:egui:([0-9][0-9A-Za-z.\-]*)", all_raw_text)
    if deps:
        if expected not in deps:
            warnings.append(f"宿主依赖 EGUI {sorted(set(deps))} 与当前 Skill/SDK {expected} 不一致")
    elif "com.elegantgeek.egui" in all_raw_text:
        warnings.append("发现 com.elegantgeek.egui 但未找到 egui:<version> 依赖坐标")
    uses_egui = "com.elegantgeek.egui" in all_raw_text or any("EgPopupDeck" in t or "EgNavigationBar" in t or "EgTabContent" in t for t in texts.values())
    if not uses_egui:
        warnings.append("未检测到 EGUI 接入（com.elegantgeek.egui / Eg* 组件）")

    if uses_egui:
        for p, text in texts.items():
            rel = p.relative_to(root)
            # navigation bar args / count
            for m in re.finditer(r"\bEgNavigationBar\s*\(", text):
                args_text, _ = _call_args(text, m.end() - 1)
                bad = [a for a in _named_args(args_text) if a not in NAV_ALLOWED]
                if bad:
                    errors.append(f"{rel}: EgNavigationBar 不允许参数 {bad}（白名单仅 {sorted(NAV_ALLOWED)}）")
            nav_calls = len(re.findall(r"\bEgNavigationBar\s*\(", text))
            if nav_calls > 1:
                warnings.append(f"{rel}: 同一文件出现 {nav_calls} 次 EgNavigationBar，确认是否重复渲染底栏")
            if nav_calls:
                if re.search(r"\bbottomBar\s*=", text):
                    errors.append(f"{rel}: EgNavigationBar 禁止放进 Scaffold(bottomBar = ...)；必须用全屏 Box overlay + Modifier.align(Alignment.BottomCenter)")
                if "Alignment.BottomCenter" not in text:
                    errors.append(f"{rel}: EgNavigationBar 必须以 overlay 贴底（Modifier.align(Alignment.BottomCenter)）")
                if re.search(r"(?<![A-Za-z0-9_])Scaffold\s*\(", text):
                    warnings.append(f"{rel}: 同时出现 Scaffold 与 EgNavigationBar；不得设置 bottomBar，也不要用 innerPadding/padding(inner) 压缩全屏内容层")
                if re.search(r"\.padding\(\s*inner\b", text) or "innerPadding" in text:
                    warnings.append(f"{rel}: 检测到 innerPadding 用法；导航栏 overlay 下页面底部只保留一份 NavClearance + navigationBars 余量，不要与 Scaffold 留白叠加")
            # banned legacy
            for tok in OLD_TOKENS:
                if tok in text:
                    errors.append(f"{rel}: 残留已删除/禁止的旧 API 或字段 `{tok}`")
            # host must not call internal close APIs on deck state
            if re.search(r"\.(?:dismissTop|clearImmediately)\s*\(", text):
                errors.append(f"{rel}: 宿主不应直接调用 internal 关闭 API（dismissTop/clearImmediately）")
            # EgTabContent must not wrap Scaffold/EgNavigationBar (check only the call's own lambda/args)
            for m in re.finditer(r"\bEgTabContent\s*\(", text):
                args_text, close = _call_args(text, m.end() - 1)
                call_text = text[m.start():close + 1]
                if re.search(r"(?<![A-Za-z0-9_])Scaffold\s*\(", call_text) or re.search(r"(?<![A-Za-z0-9_])EgNavigationBar\s*\(", call_text):
                    errors.append(f"{rel}: EgTabContent 只包页面主体，禁止包 Scaffold / EgNavigationBar")
            # old layout transition patterns in host
            for tok in ("AnimatedContent", "slideInHorizontally", "slideOutHorizontally"):
                if tok in text and "EgTabContent" in text:
                    warnings.append(f"{rel}: 宿主代码出现布局型转场 `{tok}`，确认不是自写 Tab 转场")

        if "EgNavigationBar(" in all_text:
            if "layerBackdrop" not in all_text:
                warnings.append("使用 EgNavigationBar 但未发现 rememberLayerBackdrop/layerBackdrop（玻璃将走实底回退）")
        if "EgTabContent(" not in all_text and "EgNavigationBar(" in all_text:
            warnings.append("使用 EgNavigationBar 但未发现 EgTabContent，Tab 页面可能裸 when 切换")
        if "EgPopupDeckHost(" not in all_text:
            warnings.append("未发现 EgPopupDeckHost，确认弹窗牌堆宿主已接线")
        if "EgTheme(" not in all_text and "rememberEgThemeController(" not in all_text:
            warnings.append("未发现 EgTheme / rememberEgThemeController，确认宿主主题走 EGUI 固定主题或自定义 controller")
        if re.search(r"\.alpha\s*\(|fadeIn\s*\(|fadeOut\s*\(", all_text):
            warnings.append("检测到透明度淡变写法；EGUI 切页 / 牌堆契约要求不透明转场，确认不是 EGUI 组件内部")

    result = {"project": str(root), "sdkVersion": expected, "skillVersion": skill_version(),
              "errors": errors, "warnings": warnings, "ok": not errors}
    if args.json:
        print(json.dumps(result, ensure_ascii=False, indent=2))
    else:
        print(f"EGUI audit: {root}")
        print(f"SDK {expected} / Skill V{skill_version()}")
        for w in warnings:
            print("WARN:", w)
        for e in errors:
            print("FAIL:", e)
        print("RESULT", "PASS" if not errors else "FAIL")
    return 0 if not errors else 1


SG_TEMPLATE = '''// 依赖坐标：com.elegantgeek.egui:egui:__VERSION__（自包含 Maven：EGUI-__VERSION__-maven.zip）
package __PKG__

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.elegantgeek.egui.ext.EgColorMode
import com.elegantgeek.egui.ext.EgLanguage
import com.elegantgeek.egui.ext.EgNavItem
import com.elegantgeek.egui.ext.EgNavigationBar
import com.elegantgeek.egui.ext.EgPopupDeckHost
import com.elegantgeek.egui.ext.EgTabContent
import com.elegantgeek.egui.ext.EgTheme
import com.elegantgeek.egui.ext.EgThemeColor
import com.elegantgeek.egui.ext.LocalEgPopupDeck
import com.elegantgeek.egui.ext.rememberEgPopupDeckState
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.symbol.toImageVector

/** 底部滚动余量：只留一份，避免内容被导航栏 capsule 遮住；不含系统 navigationBars inset。 */
private val NavClearance = 88.dp

/**
 * EGUI 标准宿主骨架（egui scaffold 生成）：
 * - EgNavigationBar 是 overlay：位于根级全屏 Box 的内容层之后，Modifier.align(Alignment.BottomCenter) 贴底；
 * - 禁止放进 Scaffold(bottomBar)；layerBackdrop 只挂全屏内容层，不包住导航栏 / 牌堆；
 * - 页面底部只保留一份 NavClearance + navigationBars 的滚动余量；
 * - EgTabContent 只包页面主体；
 * - EgPopupDeckHost 位于根 Box 最后铺满整屏；
 * - 宿主只保留一个「新加卡片」按钮调用 push。
 */
@Composable
fun EguiHostScaffold(
    colorMode: EgColorMode = EgColorMode.System,
    themeColor: EgThemeColor = EgThemeColor.Default,
) {
    val deck = rememberEgPopupDeckState()
    val dark = when (colorMode) {
        EgColorMode.Light -> false
        EgColorMode.Dark -> true
        EgColorMode.System -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    EgTheme(colorMode = colorMode, themeColor = themeColor, language = EgLanguage.Chinese) {
        CompositionLocalProvider(LocalEgPopupDeck provides deck) {
            val backdrop = if (isRuntimeShaderSupported()) rememberLayerBackdrop() else null
            var page by remember { mutableIntStateOf(0) }
            val navItems = remember {
                listOf(
                    EgNavItem(icon = MiuixIcons.Symbol.HomeScreen.toImageVector(), label = "首页"),
                    EgNavItem(icon = MiuixIcons.Symbol.AppSettings.toImageVector(), label = "设置"),
                )
            }
            val pagePadding = eguiPagePadding()
            Box(Modifier.fillMaxSize()) {
                // 全屏内容层：页面可滚动到导航栏背后，layerBackdrop 采样这部分内容。
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
                ) {
                    EgTabContent(selectedIndex = page) { tab ->
                        when (tab) {
                            0 -> FirstPage(pagePadding, onAddCard = {
                                deck.push(
                                    title = "示例卡片",
                                    subtitle = "由宿主按钮创建",
                                    rows = listOf(com.elegantgeek.egui.ext.EgCardRow(title = "第一行", subtitle = "内容")),
                                    cancelText = "关闭",
                                    confirmText = "确定",
                                    onCancel = {},
                                    onConfirm = {},
                                )
                            })
                            else -> SecondPage(pagePadding)
                        }
                    }
                }
                EgNavigationBar(
                    items = navItems,
                    selectedIndex = page,
                    onSelect = { page = it },
                    modifier = Modifier.align(Alignment.BottomCenter),
                    backdrop = backdrop,
                )
                EgPopupDeckHost(state = deck)
                BackHandler(enabled = deck.canHandleBack) { deck.handleBack() }
            }
        }
    }
}

@Composable
private fun eguiPagePadding(): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    val bars = WindowInsets.systemBars.asPaddingValues()
    return PaddingValues(
        start = bars.calculateStartPadding(layoutDirection),
        top = bars.calculateTopPadding(),
        end = bars.calculateEndPadding(layoutDirection),
        bottom = bars.calculateBottomPadding() + NavClearance,
    )
}

@Composable
private fun FirstPage(contentPadding: PaddingValues, onAddCard: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item {
            Card(modifier = Modifier.padding(16.dp), insideMargin = PaddingValues(16.dp)) {
                Text("EGUI Tab 0")
                Button(onClick = onAddCard) { Text("新加卡片") }
            }
        }
    }
}

@Composable
private fun SecondPage(contentPadding: PaddingValues) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item {
            Card(modifier = Modifier.padding(16.dp), insideMargin = PaddingValues(16.dp)) {
                Text("EGUI Tab 1")
            }
        }
    }
}
'''

README_TEMPLATE = '''# EGUI 宿主骨架

将同目录 `EguiHostScaffold.kt` 放入宿主模块源码目录，并按 EguiHostScaffold 的 package 声明调整路径。

## 依赖

```kotlin
implementation("com.elegantgeek.egui:egui:__VERSION__")
// 仅当宿主代码使用 MiuixIcons.Symbol.* 时需要（编译期）：
implementation("top.yukonga.miuix.kmp:miuix-icons-symbol:0.9.5")
```

Maven 仓库使用自包含 `EGUI-__VERSION__-maven.zip` 解压目录；无需 mavenLocal / 单独发布 Miuix。
AndroidManifest 在 minSdk < 33 时加：
`<uses-sdk tools:overrideLibrary="top.yukonga.miuix.kmp.blur" />`（manifest 根补 xmlns:tools）。

## 导航栏（真悬浮 overlay）

`EguiHostScaffold` 将全屏内容层挂 `layerBackdrop`，`EgNavigationBar` 放在根级 `Box` 内并以 `Modifier.align(Alignment.BottomCenter)` 贴底；**禁止放进 `Scaffold(bottomBar)`**。页面底部只保留一份 `NavClearance（88.dp）+ WindowInsets.navigationBars` 的滚动余量，不要叠加 `Scaffold` 的 `innerPadding`。

## 检查

```bash
egui audit <宿主工程目录>
```
'''


def cmd_scaffold(args) -> int:
    out = Path(args.out).resolve()
    out.mkdir(parents=True, exist_ok=True)
    pkg = args.package or "com.example.egui"
    kt = out / "EguiHostScaffold.kt"
    rd = out / "README.md"
    if kt.exists() and not args.force:
        print(f"refuse to overwrite {kt} (use --force)", file=sys.stderr)
        return 2
    kt.write_text(SG_TEMPLATE.replace("__PKG__", pkg).replace("__VERSION__", sdk_version()))
    rd.write_text(README_TEMPLATE.replace("__VERSION__", sdk_version()))
    print(f"generated: {kt}")
    print(f"generated: {rd}")
    return 0


def _api_dump() -> str:
    src = EGUI_REPO / "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext"
    decl_re = re.compile(
        r"^(?:@\w+(?:\([^)]*\))?\s+)?"
        r"(?:enum class|data class|class|object|interface|fun|val|const val)\s+"
        r"([A-Za-z_][A-Za-z0-9_]*)"
    )
    chunks: list[str] = []
    for f in sorted(src.glob("*.kt")):
        lines = [f"## {f.name}"]
        depth = 0
        paren = 0
        raw_lines = f.read_text().splitlines()
        clean_lines = _strip_kotlin_comments_and_strings(f.read_text()).splitlines()
        for _raw, code_line in zip(raw_lines, clean_lines):
            stripped = code_line.strip()
            if depth == 0 and paren == 0:
                if stripped.startswith("@"):
                    pass
                else:
                    m = decl_re.match(stripped)
                    if m and not any(x in stripped for x in ("private ", "internal ", "override ")):
                        lines.append("  " + stripped.split("{", 1)[0].rstrip()[:180])
            depth += code_line.count("{") - code_line.count("}")
            paren += code_line.count("(") - code_line.count(")")
        chunks.append("\n".join(lines))
    return "\n\n".join(chunks) + "\n"


def cmd_api(args) -> int:
    dump = _api_dump()
    snapshot = EGUI_REPO / "tools/egui-public-api.txt"
    if getattr(args, "update", False):
        snapshot.write_text(dump)
        print(f"updated: {snapshot}")
        return 0
    if getattr(args, "check", False):
        if not snapshot.is_file():
            print(f"missing API snapshot: {snapshot}", file=sys.stderr)
            return 1
        expected = snapshot.read_text()
        if expected != dump:
            exp_lines = expected.splitlines()
            cur_lines = dump.splitlines()
            removed = [l for l in exp_lines if l not in cur_lines]
            added = [l for l in cur_lines if l not in exp_lines]
            for l in removed[:30]:
                print("REMOVED:", l)
            for l in added[:30]:
                print("ADDED:", l)
            print("API snapshot mismatch (run `egui api --update` if intended)")
            return 1
        print("API snapshot OK")
        return 0
    print(dump, end="")
    return 0


def main() -> int:
    ap = argparse.ArgumentParser(prog="egui", description="EGUI SDK 配套 CLI")
    sub = ap.add_subparsers(dest="cmd", required=True)
    sub.add_parser("version", help="显示 SDK / Skill 版本").set_defaults(func=cmd_version)
    sub.add_parser("doctor", help="检查仓库版本 / 架构检查 / Skill 副本一致性").set_defaults(func=cmd_doctor)
    pa = sub.add_parser("audit", help="审计宿主工程 EGUI 接线")
    pa.add_argument("project")
    pa.add_argument("--json", action="store_true")
    pa.set_defaults(func=cmd_audit)
    ps = sub.add_parser("scaffold", help="生成 EGUI 标准宿主骨架")
    ps.add_argument("out")
    ps.add_argument("--package", default="com.example.egui")
    ps.add_argument("--force", action="store_true")
    ps.set_defaults(func=cmd_scaffold)
    api_p = sub.add_parser("api", help="概览 / 校验 :egui 公开 API 声明")
    api_p.add_argument("--check", action="store_true", help="与 tools/egui-public-api.txt 快照比对")
    api_p.add_argument("--update", action="store_true", help="更新 tools/egui-public-api.txt 快照")
    api_p.set_defaults(func=cmd_api)
    args = ap.parse_args()
    try:
        return args.func(args)
    except KeyboardInterrupt:
        return 2
    except Exception as e:
        print(f"egui: {e}", file=sys.stderr)
        return 2


if __name__ == "__main__":
    sys.exit(main())

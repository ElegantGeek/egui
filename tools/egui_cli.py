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
    texts = {p: p.read_text(errors="ignore") for p in files}
    all_text = "\n".join(texts.values())
    expected = sdk_version()

    # dependency version
    deps = re.findall(r"com\.elegantgeek\.egui:egui:([0-9][0-9A-Za-z.\-]*)", all_text)
    if deps:
        if expected not in deps:
            warnings.append(f"宿主依赖 EGUI {sorted(set(deps))} 与当前 Skill/SDK {expected} 不一致")
    elif "com.elegantgeek.egui" in all_text:
        warnings.append("发现 com.elegantgeek.egui 但未找到 egui:<version> 依赖坐标")
    uses_egui = "com.elegantgeek.egui" in all_text or any("EgPopupDeck" in t or "EgNavigationBar" in t or "EgTabContent" in t for t in texts.values())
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
                if "Scaffold(" in call_text or "EgNavigationBar(" in call_text:
                    errors.append(f"{rel}: EgTabContent 只包页面主体，禁止包 Scaffold / EgNavigationBar")
            # old layout transition patterns in host
            for tok in ("AnimatedContent", "slideInHorizontally", "slideOutHorizontally"):
                if tok in text and "EgTabContent" in text:
                    warnings.append(f"{rel}: 宿主代码出现布局型转场 `{tok}`，确认不是自写 Tab 转场")

        if "EgNavigationBar(" in all_text:
            if "bottomBar" not in all_text:
                errors.append("使用 EgNavigationBar 但未放在 Scaffold(bottomBar = { ... })")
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.symbol.toImageVector

/**
 * EGUI 标准宿主骨架（egui scaffold 生成）：
 * - 单 Scaffold / 单 EgNavigationBar 固定在 bottomBar；
 * - layerBackdrop 只挂 content 内层 Box；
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
            Box(Modifier.fillMaxSize()) {
                Scaffold(
                    bottomBar = {
                        EgNavigationBar(
                            items = navItems,
                            selectedIndex = page,
                            onSelect = { page = it },
                            backdrop = backdrop,
                        )
                    },
                ) { inner ->
                    Box(
                        Modifier
                            .fillMaxSize()
                            .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
                    ) {
                        EgTabContent(selectedIndex = page) { tab ->
                            when (tab) {
                                0 -> FirstPage(inner, onAddCard = {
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
                                else -> SecondPage(inner)
                            }
                        }
                    }
                }
                EgPopupDeckHost(state = deck)
                BackHandler(enabled = deck.canHandleBack) { deck.handleBack() }
            }
        }
    }
}

@Composable
private fun FirstPage(inner: PaddingValues, onAddCard: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = inner,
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
private fun SecondPage(inner: PaddingValues) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = inner,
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


def cmd_api(args) -> int:
    src = EGUI_REPO / "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext"
    decl_re = re.compile(
        r"^(?:@\w+(?:\([^)]*\))?\s+)?"
        r"(?:enum class|data class|class|object|interface|fun|val|const val)\s+"
        r"([A-Za-z_][A-Za-z0-9_]*)"
    )
    for f in sorted(src.glob("*.kt")):
        print(f"\n## {f.name}")
        depth = 0
        paren = 0
        pending = False
        for raw in f.read_text().splitlines():
            stripped = raw.strip()
            if depth == 0 and paren == 0:
                if stripped.startswith("@"):
                    pending = True
                else:
                    m = decl_re.match(stripped)
                    if m and not any(x in stripped for x in ("private ", "internal ", "override ")):
                        print("  " + stripped.split("{", 1)[0].rstrip()[:180])
                    pending = False
            # 顶层声明内不统计花括号前先判断；注释行简单跳过
            code = raw.split("//", 1)[0]
            depth += code.count("{") - code.count("}")
            paren += code.count("(") - code.count(")")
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
    sub.add_parser("api", help="概览 :egui 公开 API 声明").set_defaults(func=cmd_api)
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

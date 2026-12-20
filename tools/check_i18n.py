#!/usr/bin/env python3
"""Static i18n audit for the EGUI demo.

Checks:
 1. Every single-arg tr("...") key is covered by ZH_MAP or a dynamic pattern rule.
 2. Every two-arg tr(en, zh) has a non-empty zh literal.
 3. No visible hardcoded Chinese remains outside tr(...) / allowlisted language names.
 4. No visible hardcoded English UI literal sits outside tr(...) or an explicit
    `if (EgLocale.isChinese)` bilingual branch, apart from documented allowlist
    identities (keys, URLs, package/resource names, units, brand/protocol tokens,
    API property names, GLSL/exception/JNI strings).

The gate is deterministic and repeatable; it exits 0 only when everything passes.
"""
import glob
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ROOTS = [
    os.path.join(ROOT, "egui-app/shared/src/commonMain/kotlin"),
    os.path.join(ROOT, "egui-app/shared/src/androidMain/kotlin"),
    os.path.join(ROOT, "egui-app/src/main/kotlin"),
    os.path.join(ROOT, "egui/src/commonMain/kotlin"),
]
SRC = ROOTS[0]
I18N = os.path.join(SRC, "i18n/I18n.kt")
APP_KT = os.path.join(SRC, "App.kt")

# ---------------------------------------------------------------------------
# Allowlist documentation
# ---------------------------------------------------------------------------
# No file-level exemptions: every UI file must pass the same bilingual gate.
FILE_EXEMPT = set()

# Properties that hold lazy-list / transition identities, never user-facing copy.
NON_VISIBLE_PROPS = {"key", "contentType", "sourceKey", "keyPrefix"}

# Brand / protocol / technology acronyms that keep their original spelling.
BRAND_TOKENS = {
    "EGUI", "AOSP", "Miuix", "Miui", "GitHub", "Apache-2.0", "HEX", "HSL", "RGBA",
    "OS2", "OS3", "Wi-Fi", "WiFi", "Monet", "Compose", "Spec2021", "Spec2026",
    "Cmf", "TonalSpot", "wght", "R",
}

# Unit / symbol tokens carrying no natural-language copy.
UNIT_TOKENS = {"sp", "dp", "em", "px", "%", "°", "·", "∶", "/", "--", "x", "v"}

# Files whose literals are GLSL shaders, exceptions, or JNI signatures (non-visible).
CODE_ONLY_FILES = {
    "OS2BgFrag.kt", "OS3BgFrag.kt", "BgEffectPainter.kt",
    "SimpleJsonParser.kt", "AppState.kt", "MainActivity.kt",
    "EgLog.android.kt", "EgLogNative.kt", "EgShare.kt",
}

# Regexes for identity / resource-like literals that are not display copy.
URL_RE = re.compile(r"^(https?://|/storage/|/data/|com\.|android\.|Landroid|files/|aboutlibraries|misc/)")
IDENT_RE = re.compile(r"^[a-z][A-Za-z0-9_]*$")
KEBAB_RE = re.compile(r"^[a-z][a-z0-9-]*$")
# Whole literal is only placeholders, digits, units and operators (no free letters).
TEMPLATE_ONLY_RE = re.compile(r"^[\s\$%{}().,/:|×x#0-9_-]*$")
# Language native names shown in the language picker (keep original spelling).
ALLOWED_NATIVE_NAMES = {"English", "简体中文"}
ALLOWED_CJK_LINES = ("简体中文", "跟随系统")

# Lazy-key / transition-key templates: placeholders joined by identifier chars.
KEY_TEMPLATE_RE = re.compile(r"^[A-Za-z_$][A-Za-z0-9_${}.-]*$")
# PascalCase identifier used as an animation debug `label` (not display copy).
PASCAL_IDENT_RE = re.compile(r"^[A-Z][A-Za-z0-9]*$")
# Non-visible telemetry / audit action identifiers, e.g. ui.page, deck.card.push.
LOG_ACTION_RE = re.compile(r"^(app|ui|deck|log)\.[a-z][A-Za-z0-9_.]*$")


def unescape_kt(s: str) -> str:
    out = []
    i = 0
    while i < len(s):
        c = s[i]
        if c == "\\" and i + 1 < len(s):
            n = s[i + 1]
            out.append({"n": "\n", "t": "\t", "r": "\r", '"': '"', "\\": "\\", "$": "$"}.get(n, n))
            i += 2
        else:
            out.append(c)
            i += 1
    return "".join(out)


def load_i18n():
    text = open(I18N, encoding="utf-8").read()
    map_start = text.index("private val ZH_MAP")
    map_end = text.index("\n)", map_start)
    zmap = {}
    for line in text[map_start:map_end].splitlines()[1:]:
        m = re.match(r'\s*"((?:[^"\\]|\\.)*)"\s+to\s+"((?:[^"\\]|\\.)*)"\s*,?\s*$', line)
        if m:
            zmap[unescape_kt(m.group(1))] = unescape_kt(m.group(2))
    rules = []
    rules_start = text.index("private val patternRules")
    rules_end = text.index("private fun translatePattern")
    for m in re.finditer(r'Regex\("((?:[^"\\]|\\.)*)"\)', text[rules_start:rules_end]):
        rules.append(re.compile(unescape_kt(m.group(1))))
    return zmap, rules


def read_string(text, i, quote='"'):
    """Parse Kotlin string starting at quote; supports ${...} with nested braces/strings."""
    assert text[i] == quote
    i += 1
    raw = []
    depth = 0
    while i < len(text):
        c = text[i]
        if c == "\\" and i + 1 < len(text):
            raw.append(text[i:i + 2]); i += 2; continue
        if c == "$" and i + 1 < len(text) and text[i + 1] == "{":
            # copy template expression balancing braces, skipping nested strings
            raw.append("${"); i += 2; depth = 1
            while i < len(text) and depth > 0:
                ch = text[i]
                if ch == '"':
                    j = i + 1
                    while j < len(text):
                        if text[j] == "\\": j += 2; continue
                        if text[j] == '"': j += 1; break
                        j += 1
                    raw.append(text[i:j]); i = j; continue
                if ch == "{": depth += 1
                elif ch == "}":
                    depth -= 1
                    if depth == 0:
                        raw.append("}"); i += 1; break
                raw.append(ch); i += 1
            continue
        if c == quote:
            return "".join(raw), i + 1
        raw.append(c); i += 1
    raise ValueError("unterminated string")


def strip_comments_preserve_lines(text):
    out = []
    i = 0
    n = len(text)
    state = None  # 'line', 'block', 'str'
    while i < n:
        c = text[i]
        if state == 'line':
            if c == '\n': state = None; out.append(c)
            else: out.append(' ')
            i += 1
        elif state == 'block':
            if text.startswith('*/', i):
                out.append('  '); i += 2; state = None
            else:
                out.append('\n' if c == '\n' else ' '); i += 1
        elif state == 'str':
            if c == '\\' and i + 1 < n:
                out.append(text[i:i + 2]); i += 2
            elif c == '"':
                out.append(c); i += 1; state = None
            else:
                out.append(c); i += 1
        else:
            if text.startswith('//', i):
                state = 'line'; out.append('  '); i += 2
            elif text.startswith('/*', i):
                state = 'block'; out.append('  '); i += 2
            elif c == '"':
                state = 'str'; out.append(c); i += 1
            else:
                out.append(c); i += 1
    return ''.join(out)


def template_sample(raw: str) -> str:
    # unescape, then collapse Kotlin template expressions to a sample token
    s = unescape_kt(raw)
    out = []; i = 0
    while i < len(s):
        if s.startswith("${", i):
            depth = 1; i += 2
            while i < len(s) and depth:
                if s[i] == "{": depth += 1
                elif s[i] == "}": depth -= 1
                i += 1
            out.append("1")
        elif s[i] == "$" and i + 1 < len(s) and (s[i + 1].isalpha() or s[i + 1] == "_"):
            i += 1
            while i < len(s) and (s[i].isalnum() or s[i] == "_"): i += 1
            out.append("1")
        else:
            out.append(s[i]); i += 1
    return "".join(out)


def iter_kt_files():
    for root in ROOTS:
        for path in sorted(glob.glob(os.path.join(root, "**/*.kt"), recursive=True)):
            yield path


def mark_tr_spans(text):
    """Return a bool array: True inside a tr(...) call's string arguments."""
    in_tr = [False] * len(text)
    for m in re.finditer(r'\btr\s*\(', text):
        i = m.end()
        while i < len(text):
            c = text[i]
            if c == '"':
                try:
                    _, j = read_string(text, i)
                    for x in range(i, j):
                        in_tr[x] = True
                    i = j; continue
                except ValueError:
                    break
            if c == ')':
                for x in range(m.start(), i + 1):
                    in_tr[x] = True
                break
            i += 1
    return in_tr


def english_words(decoded: str):
    """Natural-language English words left after stripping templates and identifiers."""
    s = re.sub(r'\$\{.*?\}', ' ', decoded)
    s = re.sub(r'\$[A-Za-z_]\w*', ' ', s)
    words = re.findall(r'[A-Za-z]{2,}', s)
    leftover = []
    for w in words:
        if w in BRAND_TOKENS or w in UNIT_TOKENS:
            continue
        if w.isupper():  # acronym / technical constant
            continue
        leftover.append(w)
    return leftover


def classify_english_literal(rel, line, raw, prop_name, bilingual_line, zmap):
    """Return None if allowlisted, otherwise a reason string."""
    base = os.path.basename(rel)
    if base in FILE_EXEMPT or base in CODE_ONLY_FILES:
        return None
    if prop_name in NON_VISIBLE_PROPS:
        return None
    # Invariant exceptions (error("...")) are developer diagnostics, never UI copy.
    if re.search(r'\berror\s*\(', line):
        return None
    decoded = unescape_kt(raw)
    sample = template_sample(raw)
    if not decoded.strip():
        return None
    if decoded.strip() in ALLOWED_NATIVE_NAMES:
        return None
    if URL_RE.match(decoded.strip()):
        return None
    # String that doubles as a tr(...) dictionary key but is passed to the UI
    # via an enum / list (render site wraps it in tr(...)).
    if decoded.strip() in zmap:
        return None
    if IDENT_RE.match(decoded.strip()) or KEBAB_RE.match(decoded.strip()):
        return None
    if LOG_ACTION_RE.match(decoded.strip()):
        return None
    # Lazy-list / transition key templates such as "section_${title}_row_$it".
    if "$" in decoded and KEY_TEMPLATE_RE.match(decoded.strip()):
        return None
    if TEMPLATE_ONLY_RE.match(sample):
        return None
    if bilingual_line:
        return None
    if prop_name == "label" and PASCAL_IDENT_RE.match(decoded.strip()):
        return None
    words = english_words(decoded)
    if not words:
        return None
    return "bare English UI literal: " + decoded[:80]


def main():
    zmap, rules = load_i18n()
    missing = []
    empty_zh = []
    en_violations = []
    cjk_hits = []
    calls = 0

    for path in iter_kt_files():
        rel = os.path.relpath(path, ROOT)
        if os.path.abspath(path) == os.path.abspath(I18N):
            continue
        text = strip_comments_preserve_lines(open(path, encoding="utf-8").read())
        in_tr = mark_tr_spans(text)

        # 1/2: tr(...) coverage and non-empty zh
        for m in re.finditer(r'\btr\s*\(', text):
            i = m.end()
            while i < len(text) and text[i].isspace(): i += 1
            if i >= len(text) or text[i] != '"':
                continue
            try:
                raw, j = read_string(text, i)
            except ValueError:
                continue
            calls += 1
            k = j
            while k < len(text) and text[k].isspace(): k += 1
            line = text.count("\n", 0, m.start()) + 1
            if k < len(text) and text[k] == ',':
                k += 1
                while k < len(text) and text[k].isspace(): k += 1
                if k < len(text) and text[k] == '"':
                    try:
                        raw_zh, _ = read_string(text, k)
                        if unescape_kt(raw_zh).strip() == "":
                            empty_zh.append(f"{rel}:{line} empty zh")
                    except ValueError:
                        pass
                continue
            key = unescape_kt(raw)
            sample = template_sample(raw)
            ok = key in zmap or sample in zmap or any(r.match(sample) for r in rules)
            if not ok:
                missing.append((f"{rel}:{line}", raw, sample))

        # 3: hardcoded Chinese outside tr / bilingual branches / language names
        chars = list(text)
        for m in re.finditer(r'\btr\s*\(', text):
            i = m.end()
            while i < len(text):
                c = text[i]
                if c == '"':
                    try:
                        _, j = read_string(text, i)
                    except ValueError:
                        break
                    for x in range(i, j):
                        if chars[x] != '\n': chars[x] = ' '
                    i = j; continue
                if c == ')':
                    for x in range(m.start(), i + 1):
                        if chars[x] != '\n': chars[x] = ' '
                    break
                i += 1
        stripped = ''.join(chars)
        for idx, line in enumerate(stripped.splitlines(), 1):
            if not any(ord(ch) > 0x2e80 for ch in line):
                continue
            if any(a in line for a in ALLOWED_CJK_LINES):
                continue
            if "if (zh)" in line or "if (EgLocale.isChinese)" in line:
                continue
            cjk_hits.append(f"{rel}:{idx}: {line.strip()[:120]}")

        # 4: bare English literals outside tr / bilingual branches
        for m in re.finditer(r'"((?:[^"\\]|\\.)*)"', text):
            s = m.group(1)
            if any(in_tr[x] for x in range(m.start(), m.end())):
                continue
            line_no = text.count("\n", 0, m.start()) + 1
            line_text = text.splitlines()[line_no - 1] if line_no - 1 < len(text.splitlines()) else ""
            bilingual_line = "if (EgLocale.isChinese)" in line_text or "if (zh)" in line_text
            prop_match = re.search(r'([A-Za-z_]\w*)\s*=\s*$', text[max(0, m.start() - 40):m.start()])
            prop_name = prop_match.group(1) if prop_match else ""
            reason = classify_english_literal(rel, line_text, s, prop_name, bilingual_line, zmap)
            if reason:
                en_violations.append(f"{rel}:{line_no}: {reason}")

    # wiring chain
    app_kt = open(APP_KT, encoding="utf-8").read()
    wiring_ok = app_kt.count("applyAppLanguage(appState.language)") >= 2
    i18n_text = open(I18N, encoding="utf-8").read()
    wiring_ok = wiring_ok and "EgLocale.isChinese = chinese" in i18n_text

    print(f"EgLocale assignment wiring (App.kt x{app_kt.count('applyAppLanguage(appState.language)')}): {'OK' if wiring_ok else 'MISSING'}")
    print(f"tr calls analyzed: {calls}; ZH_MAP entries: {len(zmap)}; pattern rules: {len(rules)}")
    print(f"missing single-arg keys: {len(missing)}")
    for x in missing:
        print("  MISSING", x[0], repr(x[1]), "-> sample", repr(x[2]))
    print(f"empty zh args: {len(empty_zh)}")
    for x in empty_zh: print("  EMPTY", x)
    print(f"hardcoded Chinese lines outside tr: {len(cjk_hits)}")
    for x in cjk_hits: print("  CJK", x)
    print(f"bare English UI literals outside tr: {len(en_violations)}")
    for x in en_violations: print("  EN", x)

    if missing or empty_zh or cjk_hits or en_violations or not wiring_ok:
        sys.exit(1)
    print("I18N CHECK PASSED")


if __name__ == "__main__":
    main()

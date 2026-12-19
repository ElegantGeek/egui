#!/usr/bin/env python3
"""Static i18n audit for EGUI demo.
Checks:
 1. Every single-arg tr("...") key is covered by ZH_MAP or a dynamic pattern rule.
 2. Every two-arg tr(en, zh) has a non-empty zh literal.
 3. No visible hardcoded Chinese remains outside tr(...) / allowlisted language names.
"""
import glob, os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "egui-app/shared/src/commonMain/kotlin")
I18N = os.path.join(SRC, "i18n/I18n.kt")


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
    # replace ${...} (may contain nested braces; simple balanced scan)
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


def main():
    zmap, rules = load_i18n()
    missing = []
    empty_zh = []
    calls = 0
    files = sorted(glob.glob(os.path.join(SRC, "**/*.kt"), recursive=True))
    for path in files:
        rel = os.path.relpath(path, ROOT)
        if os.path.abspath(path) == os.path.abspath(I18N):
            continue
        text = strip_comments_preserve_lines(open(path, encoding="utf-8").read())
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
            # second arg?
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
    # scan hardcoded Chinese outside tr; allow comments and language native names
    allowed_lines = ("简体中文", "跟随系统")
    cjk_hits = []
    def strip_tr_spans(t):
        chars = list(t)
        for m in re.finditer(r'\btr\s*\(', t):
            i = m.end()
            while i < len(t):
                c = t[i]
                if c == '"':
                    try:
                        _, j = read_string(t, i)
                    except ValueError:
                        break
                    for x in range(i, j):
                        if chars[x] != '\n': chars[x] = ' '
                    i = j; continue
                if c == '(':
                    pass
                elif c == ')':
                    for x in range(m.start(), i + 1):
                        if chars[x] != '\n': chars[x] = ' '
                    break
                i += 1
        return ''.join(chars)
    for path in files:
        rel = os.path.relpath(path, ROOT)
        if os.path.abspath(path) == os.path.abspath(I18N):
            continue
        text = strip_tr_spans(strip_comments_preserve_lines(open(path, encoding="utf-8").read()))
        for idx, line in enumerate(text.splitlines(), 1):
            if not any(ord(ch) > 0x2e80 for ch in line):
                continue
            if any(a in line for a in allowed_lines):
                continue
            if "if (zh)" in line or "if (EgLocale.isChinese)" in line:
                continue
            cjk_hits.append(f"{rel}:{idx}: {line.strip()[:120]}")
    # verify EgLocale assignment wiring chain
    app_kt = open(os.path.join(SRC, "App.kt"), encoding="utf-8").read()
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
    if missing or empty_zh or cjk_hits or not wiring_ok:
        sys.exit(1)
    print("I18N CHECK PASSED")


if __name__ == "__main__":
    main()

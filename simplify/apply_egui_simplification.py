#!/usr/bin/env python3
# Copyright 2026, EGUI contributors
# SPDX-License-Identifier: Apache-2.0
"""Apply the EGUI simplification package to a clean Miuix 0.9.5 snapshot.

Usage:
  python3 apply_egui_simplification.py <upstream-miuix-dir> [options]

Options:
  --dry-run       Only print the planned operations; do not modify files.
  --verify        Do not modify files; only verify an already-applied tree.
  --force         Overwrite target files even if their hash is unknown (upstream drift).
  --no-verify     Skip the post-apply verification (not recommended).
  --quiet         Less output.

The script is idempotent: a second run reports all overlay files as unchanged,
all deletions as already-absent, and exits 0 after verification passes.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import sys
from pathlib import Path

PKG_DIR = Path(__file__).resolve().parent
OVERLAY_DIR = PKG_DIR / "overlay"
MANIFEST_PATH = PKG_DIR / "manifest.json"

FORBIDDEN_NAV_TOKENS = [
    "GlassNavigationBarLayout",
    "GlassNavigationBar",
    "GlassNavigationIndicator",
    "GlassNavigationRailDefaults",
    "GlassNavigationRail",
    "NavigationRailInteraction",
    "NavigationRailItem",
    "NavigationRailDefaults",
    "NavigationRail",
    "FloatingNavigationBarItem",
    "FloatingNavigationBar",
    "NavigationBarItem",
    "NavigationBarDefaults",
    "NavigationBarDisplayMode",
    "LocalNavigationBarDisplayMode",
]
FORBIDDEN_NAV_PATTERN = re.compile(r"\b(" + "|".join(re.escape(t) for t in FORBIDDEN_NAV_TOKENS) + r")\b")

EGUI_THEME_HEXES = [
    "0xFF36D167",  # Green (default)
    "0xFF3482FF",  # Blue
    "0xFF7C4DFF",  # Purple
    "0xFFFFB21D",  # Yellow
    "0xFFFF5722",  # Orange
    "0xFFE91E63",  # Pink
    "0xFF00BCD4",  # Teal
]

PANEL_FORBIDDEN = [
    "import android.",
    "import java.",
    "import okhttp",
    "import java.io",
    "java.io.",
    "java.net.",
    "Runtime.getRuntime",
    "ProcessBuilder",
    "FileInputStream",
    "FileOutputStream",
    "Socket(",
    "URL(",
]


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def sha256_file(path: Path) -> str:
    return sha256_bytes(path.read_bytes())


def safe_rel(rel: str) -> Path:
    p = Path(rel)
    if p.is_absolute() or ".." in p.parts or not p.parts:
        raise ValueError(f"unsafe manifest path: {rel}")
    return p


def load_manifest() -> dict:
    if not MANIFEST_PATH.is_file():
        raise SystemExit(f"ERROR: manifest missing: {MANIFEST_PATH}")
    return json.loads(MANIFEST_PATH.read_text(encoding="utf-8"))


def verify_package_integrity(manifest: dict) -> list[str]:
    errors: list[str] = []
    listed: set[str] = set()
    for entry in manifest["overlay"]:
        rel = entry["path"]
        listed.add(rel)
        src = OVERLAY_DIR / safe_rel(rel)
        if not src.is_file():
            errors.append(f"package overlay missing: {rel}")
            continue
        actual = sha256_file(src)
        if actual != entry["sha256"]:
            errors.append(f"package overlay checksum mismatch: {rel} (expected {entry['sha256']}, got {actual})")
    if OVERLAY_DIR.is_dir():
        for dirpath, _, filenames in os.walk(OVERLAY_DIR):
            for name in filenames:
                rel = (Path(dirpath) / name).relative_to(OVERLAY_DIR).as_posix()
                if rel not in listed:
                    errors.append(f"package overlay has unlisted file: {rel}")
    return errors


def target_version_state(target: Path, manifest: dict) -> tuple[bool, str]:
    """Return (ok, message) after checking the target looks like the expected baseline."""
    build_config = target / "build-logic/src/main/kotlin/BuildConfig.kt"
    if not build_config.is_file():
        return False, f"missing {build_config.relative_to(target)}"
    overlay_entry = next(
        (e for e in manifest["overlay"] if e["path"] == "build-logic/src/main/kotlin/BuildConfig.kt"),
        None,
    )
    actual_hash = sha256_file(build_config)
    if overlay_entry and actual_hash == overlay_entry["sha256"]:
        return True, "already applied (BuildConfig matches EGUI overlay)"
    text = build_config.read_text(encoding="utf-8", errors="replace")
    m = re.search(r'LIBRARY_VERSION\s*=\s*"([^"]+)"', text)
    version = m.group(1) if m else "unknown"
    expected = manifest["upstream"]["libraryVersion"]
    if version != expected:
        return False, f"LIBRARY_VERSION={version}, expected baseline {expected}"
    return True, f"baseline LIBRARY_VERSION={version}"


def build_plan(target: Path, manifest: dict, force: bool) -> tuple[list[tuple[str, str]], list[str], list[str]]:
    """Return (operations, conflicts, notes).

    Each operation is (kind, rel) with kind in {"write", "delete", "skip-overlay", "skip-delete"}.
    """
    ops: list[tuple[str, str]] = []
    conflicts: list[str] = []
    notes: list[str] = []

    for entry in manifest["overlay"]:
        rel = entry["path"]
        dst = target / safe_rel(rel)
        src = OVERLAY_DIR / safe_rel(rel)
        expected_new = entry["sha256"]
        expected_base = entry.get("baselineSha256")
        if dst.is_file():
            current = sha256_file(dst)
            if current == expected_new:
                ops.append(("skip-overlay", rel))
            elif current == expected_base or force:
                if current != expected_base:
                    notes.append(f"forced overwrite (upstream drift): {rel}")
                ops.append(("write", rel))
            else:
                conflicts.append(
                    f"overlay conflict: {rel} has unexpected content "
                    f"(sha256={current[:12]}…; baseline={str(expected_base)[:12]}…, overlay={expected_new[:12]}…)"
                )
        else:
            if expected_base is not None and not force:
                conflicts.append(f"baseline file missing (expected to exist before patch): {rel}")
            elif expected_base is not None:
                notes.append(f"forced write of missing baseline file: {rel}")
                ops.append(("write", rel))
            else:
                ops.append(("write", rel))

    for entry in manifest["deletions"]:
        rel = entry["path"]
        dst = target / safe_rel(rel)
        if not dst.exists():
            ops.append(("skip-delete", rel))
            continue
        current = sha256_file(dst)
        if current == entry["baselineSha256"] or force:
            if current != entry["baselineSha256"]:
                notes.append(f"forced delete of modified upstream file: {rel}")
            ops.append(("delete", rel))
        else:
            conflicts.append(
                f"deletion conflict: {rel} differs from upstream baseline "
                f"(sha256={current[:12]}…; baseline={entry['baselineSha256'][:12]}…)"
            )

    # EGUI repo itself never ships a demo/app module; refuse to certify a tree that still has one.
    for demo_dir in ("egui-app",):
        if (target / demo_dir).exists():
            conflicts.append(f"demo module must not exist: {demo_dir}/")
    return ops, conflicts, notes


def apply_plan(target: Path, ops: list[tuple[str, str]]) -> tuple[int, int, int]:
    written = deleted = skipped = 0
    for kind, rel in ops:
        src = OVERLAY_DIR / safe_rel(rel)
        dst = target / safe_rel(rel)
        if kind == "write":
            dst.parent.mkdir(parents=True, exist_ok=True)
            data = src.read_bytes()
            dst.write_bytes(data)
            entry = next(e for e in CURRENT_MANIFEST["overlay"] if e["path"] == rel)
            os.chmod(dst, entry.get("mode", 0o644))
            written += 1
        elif kind == "delete":
            dst.unlink()
            deleted += 1
        else:
            skipped += 1
    return written, deleted, skipped


def verify_target(target: Path, manifest: dict, verbose: bool = True) -> list[str]:
    errors: list[str] = []

    def fail(msg: str) -> None:
        errors.append(msg)

    def ok(msg: str) -> None:
        if verbose:
            print(f"[PASS] {msg}")

    # 1) overlay checksums
    overlay_errors: list[str] = []
    for entry in manifest["overlay"]:
        rel = entry["path"]
        dst = target / safe_rel(rel)
        if not dst.is_file():
            overlay_errors.append(f"missing overlay file: {rel}")
        else:
            actual = sha256_file(dst)
            if actual != entry["sha256"]:
                overlay_errors.append(f"overlay file checksum mismatch: {rel}")
    if overlay_errors:
        for e in overlay_errors:
            fail(e)
    else:
        ok(f"overlay files match manifest ({len(manifest['overlay'])} files)")

    # 2) deletions are absent
    deletion_errors = [
        f"forbidden/deleted file still present: {entry['path']}"
        for entry in manifest["deletions"]
        if (target / safe_rel(entry["path"])).exists()
    ]
    if deletion_errors:
        for e in deletion_errors:
            fail(e)
    else:
        ok(f"upstream navigation/demo files removed ({len(manifest['deletions'])} deletions)")

    # 3) required files
    required_errors = [f"required file missing: {rel}" for rel in manifest.get("requiredFiles", []) if not (target / rel).is_file()]
    if required_errors:
        for e in required_errors:
            fail(e)
    else:
        ok(f"required EGUI files present ({len(manifest.get('requiredFiles', []))} files)")

    # 4) forbidden navigation variant tokens stay out of Miuix + EGUI sources
    token_files: list[Path] = []
    for root_rel in (
        "miuix-ui/src",
        "miuix-glass/src",
        "egui/src",
    ):
        root = target / root_rel
        if root.is_dir():
            token_files.extend(p for p in root.rglob("*.kt") if p.is_file())
    token_hits: list[str] = []
    for path in token_files:
        text = path.read_text(encoding="utf-8", errors="replace")
        for lineno, line in enumerate(text.splitlines(), 1):
            if FORBIDDEN_NAV_PATTERN.search(line):
                token_hits.append(f"{path.relative_to(target)}:{lineno}: {line.strip()[:120]}")
    if token_hits:
        for hit in token_hits[:20]:
            fail(f"forbidden navigation variant token: {hit}")
        if len(token_hits) > 20:
            fail(f"... and {len(token_hits) - 20} more forbidden navigation tokens")
    else:
        ok("no forbidden navigation variant badges/files remain (miuix-ui / miuix-glass / egui)")

    # 5) single navigation API: EgNavigationBar + EgNavItem, parameter whitelist
    nav_path = target / "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgNavigationBar.kt"
    if nav_path.is_file():
        nav_text = nav_path.read_text(encoding="utf-8", errors="replace")
        if "fun EgNavigationBar(" not in nav_text or "data class EgNavItem(" not in nav_text:
            fail("EgNavigationBar.kt: missing EgNavigationBar(...) / EgNavItem(...)")
        else:
            m = re.search(r"fun EgNavigationBar\s*\((.*?)\)\s*\{", nav_text, re.S)
            params = " ".join(m.group(1).split()) if m else ""
            allowed = ["items", "selectedIndex", "onSelect", "modifier", "backdrop"]
            param_names = [p.strip().split(":")[0].strip() for p in params.split(",") if p.strip()]
            if param_names != allowed:
                fail(f"EgNavigationBar parameters changed: {param_names} != whitelist {allowed}")
            else:
                ok("unique navigation API: EgNavigationBar(items, selectedIndex, onSelect, modifier, backdrop) + EgNavItem")
    else:
        fail("EgNavigationBar.kt missing")

    # 6) fixed theme color (default green #36D167, 7 presets, always explicit keyColor)
    theme_path = target / "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgTheme.kt"
    if theme_path.is_file():
        theme_text = theme_path.read_text(encoding="utf-8", errors="replace")
        missing_hex = [h for h in EGUI_THEME_HEXES if h not in theme_text]
        if missing_hex:
            fail(f"EgTheme.kt missing preset colors: {missing_hex}")
        elif "val Default: EgThemeColor = Green" not in theme_text:
            fail("EgTheme.kt: default theme color must be Green (#36D167)")
        elif "keyColor = themeColor.color" not in theme_text:
            fail("EgTheme.kt: must always pass explicit keyColor (no dynamic color fallback)")
        elif "platformDynamicColors" in theme_text:
            fail("EgTheme.kt: must not reference platformDynamicColors")
        else:
            ok("fixed theme colors locked in :egui (default #36D167 + 7 presets, explicit keyColor only)")
    else:
        fail("EgTheme.kt missing")

    eglc_path = target / "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgEglcPanel.kt"
    egm_path = target / "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgEgmPanel.kt"
    panel_errors: list[str] = []
    for panel_path in (eglc_path, egm_path):
        if not panel_path.is_file():
            panel_errors.append(f"panel file missing: {panel_path.relative_to(target)}")
            continue
        text = panel_path.read_text(encoding="utf-8", errors="replace")
        for token in PANEL_FORBIDDEN:
            if token in text:
                panel_errors.append(f"{panel_path.name}: forbidden host/IO token {token!r}")
    if panel_errors:
        for e in panel_errors:
            fail(e)
    else:
        ok("EgEglcPanel / EgEgmPanel are pure UI panels (state/texts injected, no IO/host APIs)")

    # 7) settings + version consistency
    settings_path = target / "settings.gradle.kts"
    if settings_path.is_file():
        settings = settings_path.read_text(encoding="utf-8", errors="replace")
        if 'include(":egui-app")' in settings or 'include(":egui-app:shared")' in settings:
            fail("settings.gradle.kts still includes demo app modules")
        elif 'include(":egui")' not in settings:
            fail("settings.gradle.kts does not include :egui")
        else:
            ok("settings.gradle.kts includes :egui and has no demo app module")
    else:
        fail("settings.gradle.kts missing")

    build_config = target / "build-logic/src/main/kotlin/BuildConfig.kt"
    if build_config.is_file():
        m = re.search(r'EGUI_SDK_VERSION\s*=\s*"([^"]+)"', build_config.read_text(encoding="utf-8", errors="replace"))
        if not m:
            fail("BuildConfig.kt: missing EGUI_SDK_VERSION")
        elif m.group(1) != manifest["eguiVersion"]:
            fail(f"BuildConfig.kt: EGUI_SDK_VERSION={m.group(1)} != package eguiVersion={manifest['eguiVersion']}")
        else:
            ok(f"EGUI SDK version matches package manifest: {manifest['eguiVersion']}")
    else:
        fail("build-logic/.../BuildConfig.kt missing")

    if (target / "egui-app").exists():
        fail("demo module directory egui-app/ must not exist")
    for leftover in ("tools/check_i18n.py",):
        if (target / leftover).exists():
            fail(f"demo-only tool still present: {leftover}")

    return errors


def main() -> int:
    global CURRENT_MANIFEST

    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("target", help="Clean Miuix 0.9.5 snapshot directory (or already-applied EGUI tree).")
    parser.add_argument("--dry-run", action="store_true", help="Print the plan without writing anything.")
    parser.add_argument("--verify", action="store_true", help="Do not modify files; only verify the target tree.")
    parser.add_argument("--force", action="store_true", help="Overwrite files whose hash is neither baseline nor overlay.")
    parser.add_argument("--no-verify", action="store_true", help="Skip verification after applying.")
    parser.add_argument("--quiet", action="store_true", help="Reduce output.")
    args = parser.parse_args()

    target = Path(args.target).resolve()
    if not target.is_dir():
        print(f"ERROR: target directory not found: {target}", file=sys.stderr)
        return 2

    manifest = load_manifest()
    CURRENT_MANIFEST = manifest

    print(f"EGUI simplification package: {manifest['name']} (EGUI {manifest['eguiVersion']})")
    print(
        f"Upstream baseline: {manifest['upstream']['repository']} "
        f"{manifest['upstream']['tag']} @ {manifest['upstream']['commit'][:12]} "
        f"(LIBRARY_VERSION {manifest['upstream']['libraryVersion']})"
    )
    print(f"Target: {target}")

    pkg_errors = verify_package_integrity(manifest)
    if pkg_errors:
        print("FAIL: package integrity check failed:", file=sys.stderr)
        for e in pkg_errors:
            print(f"  - {e}", file=sys.stderr)
        return 2
    if not args.quiet:
        print(f"[PASS] package integrity ({len(manifest['overlay'])} overlay files match manifest checksums)")

    if args.verify:
        errors = verify_target(target, manifest, verbose=not args.quiet)
        if errors:
            print(f"\nFAIL: {len(errors)} verification error(s):", file=sys.stderr)
            for e in errors:
                print(f"  - {e}", file=sys.stderr)
            return 1
        print("\nPASS: simplification verified")
        return 0

    ok_baseline, msg = target_version_state(target, manifest)
    if not ok_baseline:
        print(f"ERROR: target is not a compatible Miuix 0.9.5 baseline: {msg}", file=sys.stderr)
        return 2
    if not args.quiet:
        print(f"[INFO] baseline: {msg}")

    ops, conflicts, notes = build_plan(target, manifest, args.force)
    writes = sum(1 for k, _ in ops if k == "write")
    deletes = sum(1 for k, _ in ops if k == "delete")
    skips = sum(1 for k, _ in ops if k.startswith("skip-"))

    if not args.quiet or args.dry_run:
        for kind, rel in ops:
            if kind in ("write", "delete"):
                print(f"  {kind:6s} {rel}")
        for n in notes:
            print(f"  [NOTE] {n}")
        for c in conflicts:
            print(f"  [CONFLICT] {c}")

    print(f"Plan: write={writes}, delete={deletes}, unchanged={skips}, conflicts={len(conflicts)}")

    if args.dry_run:
        if conflicts:
            print("DRY-RUN: conflicts found; applying would fail without --force.")
            return 1
        print("DRY-RUN: no files modified.")
        return 0

    if conflicts and not args.force:
        print("ERROR: conflicts prevent applying; resolve them or pass --force.", file=sys.stderr)
        return 1
    if conflicts and args.force:
        # --force resolves hash conflicts; keep non-hash conflicts (e.g. demo module present) fatal.
        blocker = [c for c in conflicts if c.startswith("demo module must not exist")]
        if blocker:
            print("ERROR: " + "; ".join(blocker), file=sys.stderr)
            return 1

    written, deleted, skipped = apply_plan(target, ops)
    print(f"Applied: write={written}, delete={deleted}, unchanged={skipped}")

    if args.no_verify:
        return 0

    errors = verify_target(target, manifest, verbose=not args.quiet)
    if errors:
        print(f"\nFAIL: {len(errors)} verification error(s) after apply:", file=sys.stderr)
        for e in errors:
            print(f"  - {e}", file=sys.stderr)
        return 1
    print("\nPASS: simplification applied and verified")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
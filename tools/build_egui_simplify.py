#!/usr/bin/env python3
# Copyright 2026, EGUI contributors
# SPDX-License-Identifier: Apache-2.0
"""Build the EGUI simplification package under simplify/.

Compares the EGUI repo against a clean upstream Miuix 0.9.5 snapshot and writes:
  - simplify/manifest.json
  - simplify/overlay/**            (readable copies of every added/changed file)
  - simplify/EGUI-SIMPLIFY-<ver>.zip (apply script + manifest + overlay + README)

The hand-written simplify/README.md and simplify/apply_egui_simplification.py are
left untouched and packaged into the zip as-is.

Usage:
  python3 tools/build_egui_simplify.py --upstream /path/to/upstream-miuix
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SIMPLIFY = ROOT / "simplify"

SKIP_DIRS = {"build", ".gradle", ".kotlin", "node_modules", ".git", ".idea", "generated"}
SKIP_FILES = {"local.properties"}
SKIP_SUFFIXES = (".iml", ".hprof")

ROOT_SCOPE_FILES = ["build.gradle.kts", "settings.gradle.kts", "gradle.properties", ".gitignore"]
ROOT_SCOPE_DIRS = ["build-logic", "gradle", "spotless"]
EGUI_SCOPE_DIRS = ["egui", "egui-native"]

ZIP_TIMESTAMP = (2026, 1, 1, 0, 0, 0)


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def sha256_file(path: Path) -> str:
    return sha256_bytes(path.read_bytes())


def read_text(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def git_out(repo: Path, *args: str) -> str:
    try:
        return subprocess.check_output(["git", "-C", str(repo), *args], text=True, stderr=subprocess.DEVNULL).strip()
    except Exception:
        return ""


def collect(base: Path, roots: list[str]) -> dict[str, Path]:
    files: dict[str, Path] = {}
    for root in roots:
        path = base / root
        if not path.exists():
            continue
        if path.is_file():
            files[root] = path
            continue
        for dirpath, dirnames, filenames in os.walk(path):
            dirnames[:] = sorted(d for d in dirnames if d not in SKIP_DIRS)
            for name in sorted(filenames):
                if name in SKIP_FILES or name.endswith(SKIP_SUFFIXES):
                    continue
                fp = Path(dirpath) / name
                files[fp.relative_to(base).as_posix()] = fp
    return files


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument(
        "--upstream",
        required=True,
        help="Clean upstream Miuix snapshot directory (expected LIBRARY_VERSION 0.9.5).",
    )
    parser.add_argument("--out", default=str(SIMPLIFY), help="Output package directory (default: simplify/).")
    parser.add_argument("--check-only", action="store_true", help="Report differences but do not write files.")
    args = parser.parse_args()

    upstream = Path(args.upstream).resolve()
    out_dir = Path(args.out).resolve()
    if not upstream.is_dir():
        print(f"ERROR: upstream snapshot not found: {upstream}", file=sys.stderr)
        return 2

    upstream_build_config = upstream / "build-logic/src/main/kotlin/BuildConfig.kt"
    if not upstream_build_config.is_file():
        print(f"ERROR: not a Miuix snapshot (missing {upstream_build_config})", file=sys.stderr)
        return 2
    m = re.search(r'LIBRARY_VERSION\s*=\s*"([^"]+)"', read_text(upstream_build_config))
    upstream_library_version = m.group(1) if m else "unknown"
    if upstream_library_version != "0.9.5":
        print(
            f"ERROR: upstream LIBRARY_VERSION={upstream_library_version}, expected 0.9.5",
            file=sys.stderr,
        )
        return 2

    repo_build_config = ROOT / "build-logic/src/main/kotlin/BuildConfig.kt"
    m = re.search(r'EGUI_SDK_VERSION\s*=\s*"([^"]+)"', read_text(repo_build_config))
    egui_version = m.group(1) if m else "unknown"
    if egui_version == "unknown":
        print("ERROR: EGUI_SDK_VERSION missing in repo BuildConfig.kt", file=sys.stderr)
        return 2

    upstream_modules = sorted(p.name for p in upstream.iterdir() if p.is_dir() and p.name.startswith("miuix-"))
    repo_modules = sorted(p.name for p in ROOT.iterdir() if p.is_dir() and p.name.startswith("miuix-"))
    if upstream_modules != repo_modules:
        print(f"ERROR: miuix module set mismatch: upstream={upstream_modules} repo={repo_modules}", file=sys.stderr)
        return 2

    upstream_files = collect(upstream, ROOT_SCOPE_FILES + ROOT_SCOPE_DIRS + upstream_modules)
    repo_files = collect(ROOT, ROOT_SCOPE_FILES + ROOT_SCOPE_DIRS + repo_modules + EGUI_SCOPE_DIRS)

    overlay: list[dict] = []
    deletions: list[dict] = []
    overlay_blobs: dict[str, bytes] = {}

    for rel in sorted(set(upstream_files) | set(repo_files)):
        in_up = rel in upstream_files
        in_repo = rel in repo_files
        if in_up and not in_repo:
            deletions.append({"path": rel, "baselineSha256": sha256_file(upstream_files[rel])})
        elif in_repo and (not in_up or sha256_file(repo_files[rel]) != sha256_file(upstream_files[rel])):
            data = repo_files[rel].read_bytes()
            overlay_blobs[rel] = data
            overlay.append(
                {
                    "path": rel,
                    "sha256": sha256_bytes(data),
                    "baselineSha256": sha256_file(upstream_files[rel]) if in_up else None,
                    "mode": repo_files[rel].stat().st_mode & 0o777,
                }
            )

    if args.check_only:
        print(f"eguiVersion={egui_version} upstream={upstream_library_version}")
        print(f"overlay={len(overlay)} deletions={len(deletions)}")
        return 0

    out_dir.mkdir(parents=True, exist_ok=True)
    overlay_dir = out_dir / "overlay"
    if overlay_dir.exists():
        shutil.rmtree(overlay_dir)
    overlay_dir.mkdir(parents=True)

    for entry in overlay:
        rel = entry["path"]
        dst = overlay_dir / rel
        dst.parent.mkdir(parents=True, exist_ok=True)
        dst.write_bytes(overlay_blobs[rel])
        os.chmod(dst, entry["mode"])

    manifest = {
        "schema": 1,
        "name": "EGUI Miuix 0.9.5 simplification",
        "eguiVersion": egui_version,
        "upstream": {
            "repository": "https://github.com/compose-miuix-ui/miuix",
            "tag": git_out(upstream, "describe", "--tags", "--always") or "v0.9.5-rc06",
            "commit": git_out(upstream, "rev-parse", "HEAD") or "",
            "libraryVersion": upstream_library_version,
        },
        "generatedBy": "tools/build_egui_simplify.py",
        "scope": {
            "rootFiles": ROOT_SCOPE_FILES,
            "rootDirs": ROOT_SCOPE_DIRS,
            "miuixModules": upstream_modules,
            "eguiDirs": EGUI_SCOPE_DIRS,
            "excludedDirs": sorted(SKIP_DIRS),
        },
        "requiredFiles": [
            "egui/build.gradle.kts",
            "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgNavigationBar.kt",
            "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgTheme.kt",
            "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgPopupDeck.kt",
            "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgEglcPanel.kt",
            "egui/src/commonMain/kotlin/com/elegantgeek/egui/ext/EgEgmPanel.kt",
            "egui-native/build.gradle.kts",
        ],
        "stats": {
            "overlay": len(overlay),
            "deletions": len(deletions),
        },
        "deletions": deletions,
        "overlay": overlay,
    }
    manifest_path = out_dir / "manifest.json"
    manifest_path.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    readme = out_dir / "README.md"
    apply_script = out_dir / "apply_egui_simplification.py"
    for required in (readme, apply_script):
        if not required.is_file():
            print(f"ERROR: missing hand-written package file: {required}", file=sys.stderr)
            return 2

    zip_path = out_dir / f"EGUI-SIMPLIFY-{egui_version}.zip"
    if zip_path.exists():
        zip_path.unlink()

    def add(zf: zipfile.ZipFile, arcname: str, src: Path) -> None:
        info = zipfile.ZipInfo(arcname, date_time=ZIP_TIMESTAMP)
        info.compress_type = zipfile.ZIP_DEFLATED
        info.external_attr = (src.stat().st_mode & 0xFFFF) << 16
        zf.writestr(info, src.read_bytes(), compresslevel=9)

    with zipfile.ZipFile(zip_path, "w") as zf:
        add(zf, "README.md", readme)
        add(zf, "manifest.json", manifest_path)
        add(zf, "apply_egui_simplification.py", apply_script)
        for entry in overlay:
            add(zf, "overlay/" + entry["path"], overlay_dir / entry["path"])

    print(f"EGUI version: {egui_version}")
    print(f"Upstream: {manifest['upstream']['repository']} {manifest['upstream']['tag']} ({manifest['upstream']['commit']})")
    print(f"Overlay files: {len(overlay)}")
    print(f"Deletions: {len(deletions)}")
    print(f"Manifest: {manifest_path}")
    print(f"Overlay dir: {overlay_dir}")
    print(f"Zip: {zip_path} ({zip_path.stat().st_size} bytes, sha256={sha256_file(zip_path)})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
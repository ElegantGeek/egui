#!/usr/bin/env python3
# Copyright 2026, EGUI contributors
# SPDX-License-Identifier: Apache-2.0
"""Bundle the published EGUI SDK + full upstream Miuix 0.9.5 artifacts into one local Maven repo zip.

Prerequisite: publish artifacts to each module's local repository (see README / SDK-MAVEN-README):
  ./gradlew -Prelease \
    :miuix-core:publishAllPublicationsToLocalRepository \
    :miuix-squircle:publishAllPublicationsToLocalRepository \
    :miuix-material:publishAllPublicationsToLocalRepository \
    :miuix-icons-symbol:publishAllPublicationsToLocalRepository \
    :miuix-ui:publishAllPublicationsToLocalRepository \
    :miuix-blur:publishAllPublicationsToLocalRepository \
    :miuix-glass:publishAllPublicationsToLocalRepository \
    :egui:publishAllPublicationsToLocalRepository

Output (default): /home/user/egui-build/dist/EGUI-<ver>-maven.zip
Staging layout:
  README-SDK.md
  com/elegantgeek/egui/{egui,egui-android}/<ver>/...
  top/yukonga/miuix/kmp/<module>/<miuix-ver>/...          (root pom/module + metadata, no kar/desktop/javadoc)
  top/yukonga/miuix/kmp/<module>-android/<miuix-ver>/...  (aar/pom/module/sources + checksums)
"""

from __future__ import annotations

import argparse
import hashlib
import re
import shutil
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BUILD_CONFIG = ROOT / "build-logic/src/main/kotlin/BuildConfig.kt"
TEMPLATE = ROOT / "tools/SDK-MAVEN-README.md"
DEFAULT_OUT = Path("/home/user/egui-build/dist")

MIUIX_MODULES = [
    "miuix-core",
    "miuix-squircle",
    "miuix-material",
    "miuix-icons-symbol",
    "miuix-ui",
    "miuix-blur",
    "miuix-glass",
]

CHECKSUM_SUFFIXES = (".md5", ".sha1", ".sha256", ".sha512")


def read_config() -> tuple[str, str]:
    text = BUILD_CONFIG.read_text(encoding="utf-8")
    egui_ver = re.search(r'EGUI_SDK_VERSION\s*=\s*"([^"]+)"', text)
    miuix_ver = re.search(r'LIBRARY_VERSION\s*=\s*"([^"]+)"', text)
    if not egui_ver or not miuix_ver:
        raise SystemExit("ERROR: EGUI_SDK_VERSION / LIBRARY_VERSION missing in BuildConfig.kt")
    return egui_ver.group(1), miuix_ver.group(1)


def strip_checksum(name: str) -> str | None:
    for suffix in CHECKSUM_SUFFIXES:
        if name.endswith(suffix):
            return name[: -len(suffix)]
    return None


def is_skipped_base(name: str) -> bool:
    return ".kar.xz" in name or "-javadoc.jar" in name


def copy_module_version(src_root: Path, dst_root: Path, rel_dir: str) -> int:
    """Copy one artifact/version dir, skipping kar/desktop/javadoc and their checksums."""
    src_dir = src_root / rel_dir
    if not src_dir.is_dir():
        raise SystemExit(f"ERROR: published dir missing: {src_dir}")
    count = 0
    for src in sorted(src_dir.iterdir()):
        if not src.is_file():
            continue
        name = src.name
        base = strip_checksum(name)
        if base is not None:
            if is_skipped_base(base):
                continue
        elif is_skipped_base(name):
            continue
        dst = dst_root / rel_dir / name
        dst.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(src, dst)
        count += 1
    return count


def zip_dir(staging: Path, zip_path: Path) -> None:
    zip_path.parent.mkdir(parents=True, exist_ok=True)
    if zip_path.exists():
        zip_path.unlink()
    with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as zf:
        for p in sorted(staging.rglob("*")):
            if p.is_file():
                zf.write(p, p.relative_to(staging).as_posix())


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--out-dir", default=str(DEFAULT_OUT), help="Output directory (default: /home/user/egui-build/dist)")
    parser.add_argument("--staging-dir", default=None, help="Staging directory (default: /home/user/egui-build/maven-repack-<ver>)")
    parser.add_argument("--no-zip", action="store_true", help="Only build staging dir, do not create zip")
    args = parser.parse_args()

    egui_ver, miuix_ver = read_config()
    out_dir = Path(args.out_dir)
    staging = Path(args.staging_dir) if args.staging_dir else Path(f"/home/user/egui-build/maven-repack-{egui_ver}")
    if staging.exists():
        shutil.rmtree(staging)
    staging.mkdir(parents=True)

    copied = 0

    # 1) EGUI SDK artifacts (root + android, including sources; everything published for this version).
    egui_repo = ROOT / "build/repository/local/com/elegantgeek/egui"
    for artifact in ("egui", "egui-android"):
        rel_dir = f"com/elegantgeek/egui/{artifact}/{egui_ver}"
        copied += copy_module_version(ROOT / "build/repository/local", staging, rel_dir)
    for required in (
        f"com/elegantgeek/egui/egui/{egui_ver}/egui-{egui_ver}.pom",
        f"com/elegantgeek/egui/egui/{egui_ver}/egui-{egui_ver}.module",
        f"com/elegantgeek/egui/egui-android/{egui_ver}/egui-android-{egui_ver}.aar",
        f"com/elegantgeek/egui/egui-android/{egui_ver}/egui-android-{egui_ver}.pom",
        f"com/elegantgeek/egui/egui-android/{egui_ver}/egui-android-{egui_ver}.module",
    ):
        if not (staging / required).is_file():
            raise SystemExit(f"ERROR: required EGUI artifact missing in staging: {required} (published under {egui_repo}?)")

    # 2) Full upstream Miuix artifacts (unmodified 0.9.5): root module metadata + -android artifacts
    #    for the 7 modules required by :egui (dependency closure).
    for module in MIUIX_MODULES:
        repo = ROOT / module / "build/repository/local"
        base = f"top/yukonga/miuix/kmp"
        copied += copy_module_version(repo, staging, f"{base}/{module}/{miuix_ver}")
        copied += copy_module_version(repo, staging, f"{base}/{module}-android/{miuix_ver}")
        for required in (
            f"{base}/{module}/{miuix_ver}/{module}-{miuix_ver}.pom",
            f"{base}/{module}/{miuix_ver}/{module}-{miuix_ver}.module",
            f"{base}/{module}-android/{miuix_ver}/{module}-android-{miuix_ver}.pom",
            f"{base}/{module}-android/{miuix_ver}/{module}-android-{miuix_ver}.module",
            f"{base}/{module}-android/{miuix_ver}/{module}-android-{miuix_ver}.aar",
        ):
            if not (staging / required).is_file():
                raise SystemExit(
                    f"ERROR: required Miuix artifact missing in staging: {required} "
                    f"(did you run :{module}:publishAllPublicationsToLocalRepository -Prelease?)"
                )

    # 3) README-SDK.md
    template = TEMPLATE.read_text(encoding="utf-8")
    readme = template.replace("@@EGUI_VERSION@@", egui_ver).replace("@@MIUIX_VERSION@@", miuix_ver)
    (staging / "README-SDK.md").write_text(readme, encoding="utf-8")

    total_bytes = sum(p.stat().st_size for p in staging.rglob("*") if p.is_file())
    print(f"EGUI version: {egui_ver}")
    print(f"Miuix version: {miuix_ver}")
    print(f"Staging: {staging}")
    print(f"Files copied: {copied} (+ README-SDK.md)")
    print(f"Staging size: {total_bytes / 1024 / 1024:.2f} MB")
    print("Top-level entries:")
    for p in sorted(staging.iterdir()):
        print(f"  - {p.name}")

    if args.no_zip:
        return 0

    out_dir.mkdir(parents=True, exist_ok=True)
    zip_path = out_dir / f"EGUI-{egui_ver}-maven.zip"
    zip_dir(staging, zip_path)
    print(f"Zip: {zip_path} ({zip_path.stat().st_size} bytes, sha256={sha256_file(zip_path)})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
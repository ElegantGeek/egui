#!/usr/bin/env bash
# Build the EGLC Rust core + JNI bridge (`egui-log-jni`) for Android and drop
# the resulting shared libraries into `egui-app/src/main/jniLibs`.
#
# Usage:
#   tools/build-eglc-android.sh [ABI ...]
#
# Default ABIs: arm64-v8a armeabi-v7a x86_64
# Override NDK: ANDROID_NDK_HOME=/path/to/ndk tools/build-eglc-android.sh
# Disable offline cargo: EGLC_NO_OFFLINE=1 tools/build-eglc-android.sh
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
CRATE_DIR="${REPO_ROOT}/egui-log-jni"
OUT_DIR="${REPO_ROOT}/egui-app/src/main/jniLibs"

NDK_DEFAULT="/home/user/android-sdk/ndk/27.2.12479018"
export ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-${NDK_DEFAULT}}"
export NDK_HOME="${ANDROID_NDK_HOME}"
export ANDROID_NDK_ROOT="${ANDROID_NDK_HOME}"

if [ ! -d "${ANDROID_NDK_HOME}" ]; then
  echo "NDK not found at ${ANDROID_NDK_HOME}" >&2
  exit 1
fi

export PATH="${HOME}/.cargo/bin:${PATH}"

ABIS=("arm64-v8a" "armeabi-v7a" "x86_64")
if [ "$#" -gt 0 ]; then
  ABIS=("$@")
fi

OFFLINE_FLAG="--offline"
if [ "${EGLC_NO_OFFLINE:-0}" = "1" ]; then
  OFFLINE_FLAG=""
fi

TARGET_ARGS=()
for abi in "${ABIS[@]}"; do
  TARGET_ARGS+=("-t" "${abi}")
done

mkdir -p "${OUT_DIR}"

cd "${CRATE_DIR}"
cargo ndk "${TARGET_ARGS[@]}" -o "${OUT_DIR}" build --release ${OFFLINE_FLAG}

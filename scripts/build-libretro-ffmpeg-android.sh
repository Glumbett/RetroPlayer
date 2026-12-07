#!/usr/bin/env bash
set -euo pipefail

# Reproducible first Android ARM64 build of the Libretro FFmpeg core.
# This is the historical libretro/FFmpeg mirror (FFmpeg 4.3-era source),
# pinned by commit so the build is reproducible. It is a compatibility
# baseline, not a claim that this is the latest upstream FFmpeg release.

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
WORK_DIR="$ROOT_DIR/.build/libretro-ffmpeg"
CORE_REPO="https://github.com/libretro/FFmpeg.git"
CORE_COMMIT="4920879d2f09a78cdf855403c349457cee1c31da"
NDK_VERSION="${ANDROID_NDK_VERSION:-27.2.12479018}"
NDK_HOME="${ANDROID_NDK_HOME:-$ANDROID_HOME/ndk/$NDK_VERSION}"
NDK_BUILD="$NDK_HOME/ndk-build"

if [[ ! -x "$NDK_BUILD" ]]; then
  echo "Android ndk-build not found at: $NDK_BUILD" >&2
  exit 2
fi

mkdir -p "$(dirname "$WORK_DIR")"
if [[ ! -d "$WORK_DIR/.git" ]]; then
  git clone --filter=blob:none "$CORE_REPO" "$WORK_DIR"
fi

git -C "$WORK_DIR" fetch --depth 1 origin "$CORE_COMMIT"
git -C "$WORK_DIR" checkout --detach "$CORE_COMMIT"

# The upstream Android.mk expects its working directory to be libretro/jni.
(
  cd "$WORK_DIR/libretro/jni"
  "$NDK_BUILD" \
    NDK_PROJECT_PATH=. \
    APP_BUILD_SCRIPT=Android.mk \
    NDK_APPLICATION_MK=Application.mk \
    APP_ABI=arm64-v8a \
    APP_PLATFORM=android-23 \
    NDK_OUT="$WORK_DIR/obj" \
    NDK_LIBS_OUT="$WORK_DIR/libs"
)

CORE_SO="$WORK_DIR/libs/arm64-v8a/libretro.so"
if [[ ! -s "$CORE_SO" ]]; then
  echo "Expected core output was not produced: $CORE_SO" >&2
  find "$WORK_DIR" -name '*.so' -print
  exit 3
fi

DEST="$ROOT_DIR/app/src/main/jniLibs/arm64-v8a"
mkdir -p "$DEST"
install -m 0644 "$CORE_SO" "$DEST/libffmpeg_libretro_android.so"

echo "Built Libretro FFmpeg core:"
file "$DEST/libffmpeg_libretro_android.so"
sha256sum "$DEST/libffmpeg_libretro_android.so"

# RetroPlayer

An open-source Android video player project exploring a standalone Libretro FFmpeg playback engine and RetroArch-compatible shaders.

## Current milestone: 0.1.0 application shell

This repository currently contains a native Kotlin Android app shell, Storage Access Framework video picker, and cloud debug-APK workflow.

**Not implemented yet:** FFmpeg Libretro core loading, real audio/video playback, shader compilation, Vulkan rendering, subtitles, playlists, or hardware decode integration. This milestone validates the cloud packaging pipeline; it is not yet a functional video player.

## Cloud build

Every push to `main`, pull request, or manual workflow dispatch builds a debug APK using GitHub Actions.

Open **Actions → Android CI → latest run → Artifacts** and download `RetroPlayer-debug-apk`. Extract it and install `app-debug.apk` on your Android device. Allow installation from your browser/file manager if Android prompts you.

## Architecture direction

- Kotlin Android app for library, document access, settings, and controls.
- Native C/C++ layer for hosting a Libretro core and handling callbacks.
- FFmpeg Libretro core as the first playback backend.
- Compatible frontend shader pipeline; Slang presets are the preferred target.
- OpenGL ES initial renderer; Vulkan is a later backend.

A Libretro core supplies frames and audio callbacks; a frontend must implement core lifecycle, rendering, audio, input, and timing. RetroArch shader support is frontend functionality and must be ported or reused deliberately.

## Licensing

The application source is intended to be GPL-3.0-or-later. Before bundling upstream components, preserve notices and verify exact license obligations for the selected FFmpeg configuration and any RetroArch/libretro code reused. FFmpeg build options can change applicable LGPL/GPL obligations.

## Upstream references

- https://github.com/libretro/RetroArch
- https://docs.libretro.com/library/ffmpeg/
- https://docs.libretro.com/development/shader/shader-overview/
- https://github.com/libretro/slang-shaders

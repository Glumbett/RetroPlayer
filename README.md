# RetroPlayer

An open-source Android video player project building toward a standalone Libretro FFmpeg playback engine and RetroArch-compatible shaders.

## Current app status

- **0.2.0:** Kotlin app shell, Storage Access Framework video picker, and fullscreen Media3 playback.
- **0.3.0-alpha1 (in development):** arm64-v8a native build and the first JNI boundary for loading and validating a Libretro core shared library.

The native bridge in this milestone only loads a supplied core library and checks its required Libretro ABI exports. It does **not** yet initialize the core, decode media, render video, or output audio. Media3 remains the active playback engine until the native frontend is implemented and tested.

## Architecture direction

- Kotlin Android app for library, document access, settings, and playback controls.
- Native C/C++ layer for hosting a Libretro core and handling callbacks.
- Official Libretro FFmpeg core as the first playback backend.
- OpenGL ES initial renderer; Vulkan is a later backend.
- RetroArch-compatible Slang shader support as a later frontend milestone.

A Libretro core supplies frames and audio callbacks. The frontend must implement core lifecycle, rendering, audio, input, and timing. RetroArch shader support is frontend functionality and must be ported or reused deliberately.

## Development milestones

1. Build and validate the Android arm64 native bridge.
2. Build or obtain a current, reproducible Android arm64 FFmpeg Libretro core and verify its provenance and license.
3. Implement core lifecycle and callbacks.
4. Implement video presentation and audio output.
5. Add track/subtitle selection and playback controls.
6. Test HEVC Main 10 MKV, AAC 5.1, MP4, and other representative media on physical devices.
7. Investigate compatible Slang shader support.

## Cloud build

Pushes to `main` and `feature/**`, pull requests, and manual workflow dispatches build an arm64-v8a debug APK using GitHub Actions.

## Licensing

The application source is intended to be GPL-3.0-or-later. Before bundling upstream components, preserve notices and verify exact license obligations for the selected FFmpeg configuration and any RetroArch/libretro code reused. FFmpeg build options can change applicable LGPL/GPL obligations.

## Upstream references

- https://github.com/libretro/RetroArch
- https://docs.libretro.com/library/ffmpeg/
- https://docs.libretro.com/development/retroarch/compilation/android/
- https://docs.libretro.com/development/shader/shader-overview/
- https://github.com/libretro/slang-shaders

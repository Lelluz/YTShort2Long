# Implementation roadmap

- [x] M0: Establish agent rules, architecture, roadmap and local Conventional Commit workflow.
- [x] M1: Android project, pinned build tooling, Compose theme, manifest and storage configuration.
- [x] M2: Immutable editing model, timeline/geometry validation and source import.
- [x] M3: Editor dashboard, padding/text controls, interactive canvas, playback and scrubber.
- [x] M4: Media3 composition, accelerated processing, foreground export, progress and cancellation.
- [x] M5: Gallery save, YouTube sharing, error handling and lifecycle cleanup.
- [x] M6: Unit tests, build/lint verification, usage documentation and recorded device-test checklist.

Each implementation change is followed by a separate local Conventional Commit. No push.

## Validation log
Verified on 2026-10-25, Windows / JDK 17, SDK 36. Device tests ran on an Android 15 (API 35) x86_64 emulator with WHPX and SwiftShader.

| Check | Result |
| --- | --- |
| `:app:assembleDebug` | PASS — installable debug APK generated |
| `:app:testDebugUnitTest` | PASS — 16 tests, zero failures |
| `:app:lintDebug` | PASS — zero issues; dependency upgrade advisories intentionally excluded |
| `:app:connectedDebugAndroidTest` | PASS — 5 tests, zero failures or skips |
| `:app:assembleRelease` | PASS — R8 optimized unsigned release APK generated |
| Debug install / launch | PASS — installed and launched on emulator; initial screen visually inspected |

The five Android tests cover the import screen, real MP4 concatenation with padding text and audio, output pixels/dimensions/duration, zoom/pan/crop, foreground rendering, MediaStore save and content-URI sharing, plus cancellation and partial-file cleanup.

Runtime testing found and fixed an Android 15 foreground-service compatibility issue. Visual inspection found and fixed unreadable system-bar icons with the permanent dark theme. Lint reports were regenerated after manifest changes to avoid stale incremental results.

Remaining manual coverage: physical device codec/thermal performance, rotated and HDR sources, audible audio synchronization, process death, accessibility/font scaling, and the external YouTube upload flow. No real YouTube upload was performed. See README for the checklist and reproduction commands.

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

## Version 1.0.1 — Pixel report and branding

Implemented on 2026-10-25:
- Original aspect ratio is the default; landscape canvas is opt-in.
- Intro and outro are independent accordions, initially collapsed, with duration summaries.
- Supplied PNG is used in the app header and adaptive launcher icon. The dark theme uses red, navy and violet accents from the logo, including slider tracks, controls and notifications.
- Preview enables the replay cache needed by Media3 1.9.3 for `VideoFrameProcessor.REDRAW`. The previous default configuration throws when an initialized preview is redrawn. Preview HDR is tone-mapped to SDR, matching export.
- Export unmounts the preview to release its decoder and GL resources, allows a finite 60-second muxer stall interval instead of the physical-device default of 10 seconds, and reports errors by category.
- Canvas background colors match Media3's default non-linear SDR working space.

Validation on Windows / JDK 17 / Android SDK 36; runtime tests on the existing Android 15 (API 35) emulator:

| Check | Result |
| --- | --- |
| `:app:assembleDebug` | PASS — signed debug APK, version 1.0.1 (code 2) |
| `:app:testDebugUnitTest` | PASS — 16 tests |
| `:app:lintDebug` | PASS — no issues; replay-cache workaround has a narrowly scoped RestrictedApi suppression |
| `:app:connectedDebugAndroidTest` | PASS — 7 tests, zero failures/skips |
| `:app:assembleRelease` | PASS — optimized unsigned release APK |
| Debug install / launch | PASS — logo, theme and import screen visually inspected |

New runtime coverage checks repeated paused preview redraws using actual TextureView pixels, including a midtone canvas color, and a portrait export with a 12-second outro, audio and rotation-aware output dimensions. Existing export, transform, service, gallery/share and cancellation coverage also passes.

The user's Pixel running Android 17 and the original failing source video were not available locally. The precise cause of that file's 7002 muxer timeout therefore remains unconfirmed; the resource and watchdog changes must be retested on that device. HDR tone mapping is configured but physical HDR codec support is not claimed as verified. No push was performed.

## Follow-up — real Pixel camera sample

On 2026-10-25 the user supplied an alternative local Pixel camera recording. The original failing video remains unavailable. The opt-in `LocalVideoCompatibilityTest` was added without including private media in the repository; see README for reproduction commands.

Source inspected on the Android 15 emulator: HEVC/H.265 SDR, encoded 1920×1080 with rotation metadata producing a 1080×1920 portrait display, 30 fps, duration 58,657 ms, AAC stereo at 48 kHz. Additional camera metadata tracks are present.

| Check using version 1.0.1 | Result |
| --- | --- |
| Import through content URI | PASS |
| Original portrait preview | PASS — visible source frame captured and visually inspected |
| Switch to 16:9, seek to the middle, repeated paused zoom/redraw | PASS — visible source frame captured and visually inspected |
| Preview release during foreground export | PASS — PlayerView removed from the editor |
| Full source with 1-second intro and extended outro | PASS — complete 1920×1080 MP4, exactly 181,000 ms, audio track present |
| Decode output frames in intro/source/outro | PASS |
| Opt-in instrumentation run | PASS — one test, 225.991 seconds |
| Test APK build and `:app:lintDebug` | PASS |

The exported MP4 (71,300,199 bytes), preview images and test evidence are retained under the ignored `.tools` directory for local review. This sample did not reproduce the reported errors in 1.0.1 on the emulator. No additional production-code change was needed. Physical Pixel / Android 17 verification and the original failing video's exact cause remain outside the executed coverage. All media processing stayed local; no push was performed.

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

## Version 1.0.2 — physical Pixel encoder deadlock

On 2026-10-25 the user's Pixel 7a became available over USB, running Android 17 / API 37. The most recently granted video was tested through its existing read permission, without copying or deleting the original: portrait HEVC SDR, 30 fps, 68,427 ms, AAC stereo / 48 kHz.

The unmodified 1.0.1 pipeline reproduced the reported failure: source-loading progress reached 99%, then export failed with 7002. Media3 tracing showed GL output blocking in the encoder surface queue during the outro, around 147 seconds of the 181-second timeline. The audio muxer subsequently waited for video and the finite watchdog fired. Increasing the timeout had not resolved that deadlock.

`ExportEngine` now limits in-flight encoder frames to three. This applies backpressure before the surface queue fills and enables Media3's existing completion check after all submitted frames drain, including encoders that omit their final EOS output. The service and test fixtures use the same configuration. The watchdog remains finite and completion still requires the Transformer's success callback. UI/notification completion is indeterminate after 99%, with no misleading short remaining-time estimate.

| Check | Result |
| --- | --- |
| Physical Pixel: same source, original aspect, no intro, outro to 3:01 | PASS — 608×1080 display, 181,023 ms, audio, readable source/outro frames; test 84.472 s |
| Physical Pixel: final 1.0.2, 16:9, 1-second intro, outro to 3:01 | PASS — 1920×1080, 181,033 ms, audio, readable intro/source/outro frames; test 64.685 s |
| `:app:testDebugUnitTest` | PASS — 16 tests |
| Android 15 emulator instrumentation | PASS — all 7 regular runtime tests, 31.905 s |
| `:app:lintDebug` | PASS — no issues |
| Debug/test APK and optimized unsigned release builds | PASS |
| Physical Pixel install | PASS — versionName 1.0.2, versionCode 3; existing app data and video grants retained |

The baseline/fixed traces, instrumentation logs and exported files are retained in ignored `.tools` files (`pixel-baseline-*`, `pixel-bounded-*`, `pixel-1.0.2-*`). Original videos were not altered. The physical device's temporary test package and test artifacts were removed after verification. No push was performed.

## Version 1.0.3 — AMOLED palette and adaptive icon

Implemented and verified on 2026-10-25:
- Compose backgrounds and primary surfaces, launch window and system bars use pure AMOLED black `#000000`. Raised controls use neutral grays, with no blue/violet tint. Accents use the current YouTube red `#FF0033`; black content on red buttons gives approximately 5.3:1 contrast.
- Recolored the supplied logo while retaining its composition and text. Project asset: `app/src/main/res/drawable-nodpi/app_logo.png`, 1254×1254 PNG. Generated with the built-in imagegen edit tool, then palette-normalized locally to exact red/black and neutral grays while retaining red/white edge antialiasing.
- Adaptive foreground uses a proportional 19.444444% inset on each side: the square image spans 66 dp of the 108 dp layer at every launcher size. Its rounded artwork fits within a measured radius of 31.488 dp, inside the 33 dp safe circle. Background remains full-bleed black. The monochrome vector also fits inside that circle.
- Version is 1.0.3 / code 4. No media-processing behavior changed.

| Check | Result |
| --- | --- |
| `:app:assembleDebug` / `:app:assembleRelease` | PASS — signed debug APK and optimized unsigned release APK |
| `:app:testDebugUnitTest` | PASS — 16 tests, zero failures |
| `:app:lintDebug` | PASS — no issues |
| `:app:connectedDebugAndroidTest` filtered to `EditorScreenTest` | PASS — one UI smoke test on the Android 15 emulator |
| Pixel palette / geometric analysis | PASS — 38,783 exact `#FF0033` pixels; remaining chromatic pixels are red/white edge antialiasing; all other pixels are neutral; artwork radius < 33 dp |
| Emulator install / launch / circular launcher icon | PASS — version 1.0.3 installed, black interface and complete icon visually inspected |

Evidence is retained in ignored `.tools/amoled-build.log`, `.tools/amoled-final-check.log`, `.tools/amoled-editor.png`, `.tools/amoled-launcher.png` and the local palette/geometry scripts. The video-export instrumentation suite was not rerun for this visual-only change; no physical device was connected during this verification. Local Conventional Commits only; no push.

Specifications: [Android adaptive icons](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive), [Google's YouTube color palette](https://partnermarketinghub.withgoogle.com/brands/youtube-kids/visual-identity/color-palette/).

Final imagegen prompt (edit target: the original project PNG; built-in tool, opaque background):

> Use case: precise-object-edit. Edit target: the supplied YTShort2Long app logo. Keep the exact composition, lettering YTShort2Long / Shorts / VIDEO EDITOR, phone on left, rightward conversion arrow, video player on right, white rounded-square tile, and current framing and outer black margins. Change only the palette: replace ALL navy blue, violet and blue portions (phone outline, right video player body, arrow interior etc) with flat pure AMOLED black #000000. Replace ALL dark or muted red and orange-red portions with solid contemporary YouTube red #FF0033, including YT lettering, Shorts symbols and red portion of playback progress bar. Replace multicolor gradients with crisp black/red separation; no blue or violet pixels, no colored shadows. Keep existing white areas and neutral gray details, lettering exactly as provided. Outside tile must be pure #000000, white tile position and size unchanged (roughly central 75% of square canvas). Keep geometry and proportions unchanged, clean anti-aliased flat brand graphic. This is a recolor of the supplied logo, not a new logo.

## Automated GitHub APK releases

Implemented on 2026-10-25:
- `.github/workflows/release.yml` publishes on pushed `v*` version tags, using official actions pinned to verified commit SHAs. The build job has read-only contents access; the publishing job alone has write access. Prerelease tags produce prereleases without replacing the latest stable download.
- Release signing reads four environment variables, with immediate rejection of incomplete configuration. Without signing variables, local builds retain their unsigned-release behavior. Keystores and generated release assets are ignored by Git.
- CI checks secrets, runs release-tooling tests, JVM tests and lint, builds and verifies a signed APK, validates the compiled version against the tag, and publishes the APK plus its SHA-256 checksum with generated release notes. Device instrumentation is not part of this workflow.
- README includes a stable latest-APK download button. `docs/RELEASING.md` explains key creation/reuse, the four GitHub repository secrets, signing locally, publishing version tags, and troubleshooting.

| Check | Result |
| --- | --- |
| `actionlint` 1.7.12 | PASS — workflow schema, expressions and action inputs; optional shellcheck/pyflakes integrations disabled |
| `python -W error -m unittest discover -s scripts/tests -v` | PASS — 8 tests covering asset/checksum staging, stable/prerelease versions, mismatched/invalid tags, debug/split outputs, unsigned/unexpected filenames, missing/empty APKs and invalid version codes |
| `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease` without signing variables | PASS — JVM suite remains 16 passing tests (Gradle reused its valid test outputs); lint reports no issues; debug and unsigned release builds succeed |
| Partial signing configuration | PASS — Gradle rejects an alias supplied without the other signing settings |
| Signed release build with a disposable local test keystore | PASS — Android `apksigner verify` confirms APK Signature Scheme v2; actual compiled 1.0.3 metadata matches `v1.0.3`; staging and checksum verification succeed |
| Post-test cleanup | PASS — disposable signing key deleted, test APK isolated under ignored `.tools/release-verified-test`, normal release output restored to unsigned |
| README local links, anchors and images | PASS — 25 references checked, local paths and anchors valid |

Evidence is retained in ignored `.tools/release-unsigned-check.log`, `.tools/release-incomplete-signing.log`, `.tools/release-signed-check.log`, `.tools/release-signature-check.log`, `.tools/release-restored-unsigned.log`, and `.tools/verify-release-signing.ps1`. No permanent production signing key was generated. GitHub repository secrets were not configured, no tag was pushed, and no GitHub Actions run or public Release was created. Remote publishing remains to be verified after the maintainer completes the one-time setup and pushes a version tag. Changes are committed locally; no push.

## Version 1.0.4 — hosted release lint fix

The user supplied the first GitHub Actions run log for `v1.0.3`. The signing-secret presence check and release-tooling tests had completed, but `:app:lintDebug` failed with `OldTargetApi` for `targetSdk = 36`. The warning was promoted to an error by `warningsAsErrors`; local SDK metadata had not produced the same advisory in the previous checks.

Added a documented exception for only `OldTargetApi`, consistent with the intentionally pinned, validated API 36 target. Other lint issues still fail the build. A target-SDK upgrade remains separate work requiring compatibility testing. Version is now 1.0.4 / code 5, so a new tag can include the fix without rewriting the failed `v1.0.3` tag. README and release documentation explain this policy.

Validation on 2026-10-25:

| Check | Result |
| --- | --- |
| `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease --rerun-tasks` | PASS — 99 tasks executed, 16 JVM tests passed, lint reports no issues, debug and unsigned release APKs built |
| Release signed with the production key | PASS — Android `apksigner verify` succeeds; actual version 1.0.4 matches `v1.0.4`; staged APK and checksum verified |

Evidence: ignored `.tools/release-1.0.4-check.log`, `.tools/release-1.0.4-signed.log`, `.tools/release-1.0.4-signature.log`, and `.tools/release-1.0.4/`. Signing credentials stay outside the repository and were not printed. No device instrumentation was rerun because this change affects release configuration only. The fixed GitHub run and public release still require pushing the new commits and tag; no push was performed by the agent.

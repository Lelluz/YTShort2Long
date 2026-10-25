<div align="center">
  <img src="app/src/main/res/drawable-nodpi/app_logo.png" alt="YTShort2Long app icon" width="176" height="176">

  <h1>YTShort2Long</h1>

  <p><strong>Give your short videos more room.</strong></p>
  <p>A native Android video editor for reframing clips, adding intros and outros,<br>and extending your timeline — with all processing on your device.</p>

  <p>
    <img src="https://img.shields.io/badge/Android-10%2B-3DDC84?style=flat-square&amp;logo=android&amp;logoColor=white" alt="Android 10 and above">
    <img src="https://img.shields.io/badge/Kotlin-2.2.21-7F52FF?style=flat-square&amp;logo=kotlin&amp;logoColor=white" alt="Kotlin 2.2.21">
    <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square" alt="Built with Jetpack Compose">
    <img src="https://img.shields.io/badge/Processing-On--device-FF0033?style=flat-square" alt="On-device video processing">
  </p>

  <p>
    <a href="https://github.com/Lelluz/YTShort2Long/releases/latest/download/YTShort2Long.apk"><img src="https://img.shields.io/badge/Download-latest%20APK-FF0033?style=for-the-badge&amp;logo=android&amp;logoColor=white" alt="Download the latest Android APK"></a>
  </p>

  <p>
    <a href="#download">Download</a> ·
    <a href="#features">Features</a> ·
    <a href="#preview">Preview</a> ·
    <a href="#quick-start">Quick start</a> ·
    <a href="#build-from-source">Build from source</a> ·
    <a href="#testing">Testing</a>
  </p>
</div>

---

Keep the original framing or switch to a **16:9 canvas**, fine-tune the composition, and export a ready-to-share MP4. Add a title card, a closing message, or extra time with independent intro and outro controls.

Built with **Kotlin, Jetpack Compose, Material 3, and Jetpack Media3**. The app has an **Italian-language interface**, a pure-black AMOLED theme, and red accents.

## Download

Get **YTShort2Long.apk** from the [latest GitHub Release](https://github.com/Lelluz/YTShort2Long/releases/latest), open it on your Android device, and allow installation from your browser or file manager when prompted. Requires **Android 10 or later**.

Each automated release includes a signed APK, release notes, and a SHA-256 checksum. APK downloads become available when the first signed release is published. Maintainers can follow the [release setup guide](docs/RELEASING.md) to enable publishing.

## Features

| | What you can do |
| --- | --- |
| **🎬 Reframe your video** | Preserve the original aspect ratio by default, or use a 1920 × 1080 landscape canvas. Pinch to zoom, drag to reposition, or adjust with corner handles and sliders. |
| **⏱ Extend the timeline** | Set intro and outro durations independently, from 0 to 600 seconds each, including fractional seconds. The **Extend to at least 3:01** preset adds time without shortening longer edits. |
| **✍️ Make it yours** | Customize backgrounds with hex colors. Give each intro/outro its own text, font size, text color, box color, opacity, and top/center/bottom placement. |
| **▶️ Preview the whole edit** | Play and scrub through intro, source video, and outro. Preview and export use the same canvas shader. Original audio is preserved, with silence in the added segments. |
| **📤 Export and share** | Export H.264/AAC SDR MP4 at up to 30 fps, with progress and cancellation. Save to the gallery or share to YouTube through Android. |
| **🔒 Keep processing local** | Pick individual videos through Android's document picker. Editing and rendering happen on-device, without uploading your media or requesting broad gallery access. |

**Designed for everyday editing:** collapsible intro/outro controls, gesture alternatives, draft restoration after Activity recreation, and background export through a foreground service.

## Preview

<p align="center">
  <img src="docs/images/editor.png" alt="YTShort2Long home screen with a black AMOLED background, white text, a portrait-to-landscape illustration, and a red Import video button" width="280">
  <br>
  <sub>The Italian interface, with pure AMOLED black and red accents.</sub>
</p>

## Quick start

1. **Import a clip** — tap **Importa video** and choose a video with Android's document picker.
2. **Add time and text** — open the intro/outro sections under **Padding e durata**. Scrub into either segment to preview your changes.
3. **Choose your framing** — keep the original aspect ratio, or enable 16:9 under **Formato e canvas**. Adjust the video with gestures, handles, or sliders; reset to center when needed.
4. **Export** — tap **Esporta video**. Rendering continues in the background; cancel from the app or its notification. The preview pauses during export to free video resources.
5. **Save or share** — choose **Salva in Galleria** or **Condividi su YouTube**. Gallery files are saved under `Movies/YTShort2Long`. If YouTube is unavailable, Android opens the share chooser.

Save/share actions use the **last completed export**. Export again after making further changes.

> **About YouTube:** the app controls the exported file's format and duration. YouTube determines how an uploaded video is classified.

## Build from source

### Requirements

| Component | Version |
| --- | --- |
| Android device or emulator | Android 10+ / API 29+ |
| JDK | 17 |
| Android SDK | Platform 36 |
| Android Build Tools | 35.0.0 |
| Target SDK | API 36 |
| Gradle | 8.13 — wrapper included |

Open the repository in Android Studio, select **JDK 17** as the Gradle JDK, and install the required SDK packages through SDK Manager. Android Studio creates `local.properties` with your SDK path. Run the **app** configuration on a device or emulator.

To build from a terminal with the SDK configured:

```bash
# macOS / Linux
./gradlew :app:assembleDebug
```

```powershell
# Windows / PowerShell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
.\gradlew.bat :app:assembleDebug
```

The installable debug APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

For a release build, run `:app:assembleRelease`. With all four signing environment variables configured, it generates a **signed release APK**; without them, local release builds remain unsigned. See the [signing and release guide](docs/RELEASING.md) for setup and publishing via version tags. Dependency versions are pinned, and the Gradle wrapper verifies its distribution checksum.

## Testing

Run JVM tests and lint, then the Android suite with a connected device or emulator:

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug
./gradlew :app:connectedDebugAndroidTest
```

On Windows, replace `./gradlew` with `.\gradlew.bat`.

| Area | Coverage |
| --- | --- |
| **Editing models** | Fit, crop, movement, corner anchoring, numeric bounds, timeline calculations, duration presets, and hex color parsing. |
| **Android runtime** | UI startup, preview redraws, real MP4 rendering, intro/video/outro pixels, text, zoom/pan/crop, output dimensions and duration, and audio-track presence. |
| **Export lifecycle** | Foreground service, cancellation and partial-file cleanup, MediaStore saves, and content-URI sharing. |
| **Static analysis** | Lint warnings are treated as errors. Dependency and target-SDK upgrade advisories are excluded for the pinned, validated toolchain. |

See [TASKS.md](TASKS.md) for executed checks, results, and device-specific validation history.

<details>
<summary><strong>Test with your own local video</strong></summary>

`LocalVideoCompatibilityTest` exercises a real local file: content-URI import, original/16:9 preview, seeking and redraws, player release during export, and a complete MP4 with intro/outro and an audio track. Test media is not committed to the repository. This test is skipped unless `localVideo=true` is supplied.

With a device/emulator connected and `adb` on your PATH, run these commands from PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell mkdir -p /sdcard/Android/data/com.ytshort2long/files
adb push "path-to-video.mp4" /sdcard/Android/data/com.ytshort2long/files/camera-sample.mp4
adb shell am instrument -w -r -e class com.ytshort2long.video.LocalVideoCompatibilityTest -e localVideo true com.ytshort2long.test/androidx.test.runner.AndroidJUnitRunner
```

The two preview images, `camera-compatibility-export.mp4`, and `camera-export-trace.json` remain in the device's app files directory for inspection. The temporary MediaStore copy is removed when the test finishes. Rendering has a 15-minute timeout; output checks sample frames from the intro, source, and outro.

| Optional argument | Behavior |
| --- | --- |
| `-e useLatestGrant true` | Use the most recently granted video URI instead of the copied sample. The original video is not deleted. |
| `-e exportLandscape false` | Export using the original aspect ratio. |
| `-e introMs 0` | Exclude the intro. |

Unlock physical devices before testing; the test keeps the screen awake. If multiple devices are connected, select one with `adb -s SERIAL`.

</details>

<details>
<summary><strong>Physical-device verification checklist</strong></summary>

- Portrait sources with 90°/270° rotation metadata, landscape sources, and clips with or without audio.
- H.264, HEVC/HDR, variable frame rates, and audible synchronization across segment boundaries.
- Intro only, outro only, both, or neither; compare text, background, and crop between preview and export.
- Screen rotation, backgrounding, denied notifications, cancellation, low storage, revoked URIs, and unsupported codecs.
- Gallery saves, sharing with/without YouTube installed, TalkBack, large fonts, and small screens.

</details>

## Project structure

```text
app/src/main/java/com/ytshort2long/
├── model/   Editing settings, timeline, dimensions, and geometry
├── data/    Video metadata, MediaStore, and FileProvider
├── ui/      ViewModel, StateFlow, Compose screens, and preview player
└── video/   GPU shader effects, padding frames, composition, and export service
```

Explore the [architecture](ARCHITECTURE.md), [implementation and validation log](TASKS.md), and [development guidelines](AGENT.md).

## Runtime notes

- Export survives Activity recreation and app backgrounding, but does not resume after process termination or a force stop.
- Partial files are removed on cancellation and at the next export. Completed MP4s remain in private app storage for sharing; save them to the gallery to keep them independently of the app.
- Format support and performance depend on device codecs. The encoder may reduce resolution if the requested output is unsupported. Original-aspect output fits within 1920 × 1080 without upscaling.
- Text that exceeds the canvas is truncated with an ellipsis, consistently in preview and export.
- On Android 13+, notification permission is optional for rendering. The export service uses `mediaProcessing` on Android 15+ and `dataSync` on earlier versions.

## Built with

- [Jetpack Media3 Transformer](https://developer.android.com/media/media3/transformer) — on-device video processing.
- [Media3 compositions](https://developer.android.com/media/media3/transformer/composition) — combining source video with intro/outro segments.
- [Android foreground services](https://developer.android.com/develop/background-work/services/fgs/service-types) — background export lifecycle.
- [Android Gradle Plugin 8.13](https://developer.android.com/build/releases/agp-8-13-0-release-notes) — pinned Android build tooling.

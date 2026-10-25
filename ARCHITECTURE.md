# Architecture

## Application structure
One Android `app` module, Kotlin, Compose Material 3, minSdk 29. Packages:
- `model`: immutable source metadata, editor settings, timeline segments and geometry.
- `data`: Storage Access Framework metadata, private work files, MediaStore save and FileProvider sharing.
- `ui`: lifecycle-aware ViewModel, single-screen editor, preview canvas and reusable controls.
- `video`: Media3 preview effects, composition construction, export foreground service and observable export state.

## State and data flow
Compose emits events to EditorViewModel. StateFlow exposes source, settings, preview position and error state. A process-scoped export repository exposes service progress independently of the activity. An export takes an immutable snapshot; edits cannot mutate an in-flight composition.

## Video pipeline
1. Import a document URI with a persistable read grant. Extract duration and rotation-aware dimensions on an I/O dispatcher; Media3 discovers audio tracks when loading the source.
2. Calculate output geometry (landscape 1920×1080 or original aspect ratio within 1080p). Shared scale/translation settings drive ExoPlayer preview and Media3 video effects.
3. Render optional intro/outro as solid-color bitmaps with styled text. Media3 image inputs have explicit durations and frame rate.
4. Concatenate intro, source and outro into one Composition. Source effects apply fit, zoom, translation, clipping and colored canvas; image segments already fill the canvas. Preserve source audio and synthesize silence for segments without audio.
5. Media3 Transformer exports H.264/AAC MP4 through the hardware codecs into private storage. A foreground service (`mediaProcessing` on Android 15+, `dataSync` on older releases) polls progress, estimates remaining time and supports cancellation.
6. On success, save to MediaStore Movies/YTShort2Long or share a FileProvider content URI to YouTube (fall back to the Android chooser).

## Preview
ExoPlayer handles source playback. Compose draws the source inside a clipped output frame with the same fit/zoom/translation equations used for export. Pinch and pan plus four corner handles edit the transform; sliders provide accessible alternatives. Scrubbing spans intro + source + outro, displaying the appropriate padding bitmap and seeking the source as necessary.

## Dependencies and platform boundaries
Use the maintained Jetpack Media3 Transformer/ExoPlayer/effect stack; avoid the retired FFmpegKit binary distribution. Storage Access Framework grants eliminate READ_MEDIA_VIDEO and legacy external-storage permissions. Android 13 notification permission is requested for export notifications; the service declares its foreground type and required permissions. Target Android 15+ compatible edge-to-edge and scoped storage.

## Recovery and limitations
The service survives activity recreation, but does not promise recovery after process death. A new process discards interrupted temporary files. Codec failures are surfaced with retry guidance. Device codec support, thermal limits and source formats require physical-device validation. Export duration and aspect ratio are deterministic; YouTube classification remains external.

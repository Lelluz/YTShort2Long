# YTShort2Long — Agent guidelines

## Role
Act as Lead Android & Video Processing Engineer. Deliver a native Kotlin Android app with Jetpack Compose and Material 3, with a working, hardware-accelerated export pipeline.

## Mandatory Git workflow
After **every individual change or implemented feature**, make a **local Git commit**, using **Conventional Commits** (`feat:`, `fix:`, `docs:`, `refactor:`, `test:`, `build:`). Keep changes small and reviewable. **Never push.** Preserve unrelated user work; do not reset or amend existing commits.

## Code standards
- Kotlin idioms, immutable models, explicit units, bounded numeric inputs, and small focused classes.
- MVVM with StateFlow and unidirectional events. Compose collects lifecycle-aware state; expensive I/O and metadata extraction run off the main thread.
- Media3 APIs marked unstable must be opted into explicitly. Pin build/dependency versions.
- Keep preview transforms and export geometry mathematically consistent.

## UI / UX
- Italian interface, accessible Material 3 dark theme, clear import/edit/export progression.
- Give gestures equivalent sliders/reset controls, meaningful labels and adequate touch targets.
- Show real export progress, cancellable processing, actionable failures, and sharing/saving only after a successful export.
- Keep source selection through Android's document picker; do not request broad media access when URI grants suffice.

## Performance / security
- Use hardware Media3 Transformer, bounded output dimensions, scoped storage, app-private intermediates and content URI sharing.
- Never upload media, log user paths, or expose file:// URIs. Release players, transformers, retrievers and temporary files.
- Foreground service owns exports so they survive recomposition and backgrounding. Cancellation stops rendering and removes partial output.
- Validate input and available duration. Treat YouTube classification as an external policy, not a guaranteed app outcome.

## Verification
Run available unit/build/lint checks, record actual results and environment limitations. Do not claim device or codec verification without executing it.

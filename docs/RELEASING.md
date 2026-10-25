# Publishing Android releases

The [release workflow](../.github/workflows/release.yml) runs when a tag beginning with `v` is pushed. It tests the project, builds and verifies a signed APK, checks that the tag matches the compiled version, and creates a GitHub Release with generated notes and two assets:

- `YTShort2Long.apk` — the installable release build.
- `YTShort2Long.apk.sha256` — its SHA-256 checksum.

Stable filenames let the README download button always point to the latest stable APK. Tags with a suffix such as `v1.0.4-beta.1` create prereleases and do not replace that stable download.

## One-time setup

### 1. Create or reuse your release signing key

If a release of this app has already been distributed, reuse its signing key. Otherwise, create a dedicated release key with Android Studio's **Build → Generate Signed App Bundle / APK → APK → Create new** flow, or use JDK 17's `keytool` from PowerShell:

```powershell
New-Item -ItemType Directory -Force "$env:USERPROFILE/.android" | Out-Null
& "$env:JAVA_HOME/bin/keytool.exe" -genkeypair -v -storetype PKCS12 -keystore "$env:USERPROFILE/.android/ytshort2long-release.jks" -alias ytshort2long-release -keyalg RSA -keysize 4096 -validity 10000
```

Set `JAVA_HOME` to your JDK 17 directory first if needed. The command prompts for the password and certificate information. For a PKCS12 keystore, use the same password for the keystore and its key.

Keep a secure backup of the key, alias, and passwords. Use the same key for every public update. The key is private; the signing certificate embedded in the APK is public. Key files are ignored by Git and must never be committed.

Development APKs use a different debug certificate. Switching an existing debug installation to the release certificate requires uninstalling the debug app first; save important videos to the gallery before uninstalling, because app-private data is removed.

### 2. Add four repository secrets

Open [repository Actions secrets](https://github.com/Lelluz/YTShort2Long/settings/secrets/actions) under **Settings → Secrets and variables → Actions**, then add these **repository secrets**:

| Secret | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | The complete keystore file encoded as Base64, on one line. |
| `ANDROID_KEYSTORE_PASSWORD` | The keystore password. |
| `ANDROID_KEY_ALIAS` | The signing key alias, for example `ytshort2long-release`. |
| `ANDROID_KEY_PASSWORD` | The key password; use the keystore password for PKCS12. |

To copy the Base64 value to the clipboard without printing it to the terminal:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$env:USERPROFILE/.android/ytshort2long-release.jks")) | Set-Clipboard
```

Paste it into the `ANDROID_KEYSTORE_BASE64` secret, then clear the clipboard:

```powershell
Set-Clipboard -Value ''
```

Use secrets, not repository variables or files. Base64 is an encoding, not encryption. GitHub's built-in `GITHUB_TOKEN` handles release creation, so no personal access token is required.

### 3. Enable GitHub Actions

Ensure Actions are enabled under **Settings → Actions → General** and that repository/organization policy permits the official `actions/*` actions used by this workflow. The build job has read-only repository access; only the publish job requests `contents: write` to create the Release. Organization policy must allow that permission.

Push the workflow and signing configuration to GitHub before creating the first release tag. Configuring secrets alone does not publish a release.

## Publish a new version

1. In [`app/build.gradle.kts`](../app/build.gradle.kts), set `versionName` to the version you want to release and increase `versionCode` above every previously distributed release. For example, change `1.0.4` / code `5` to `1.0.5` / code `6`.
2. Commit and push the version change and all intended app changes.
3. Create an annotated tag matching `versionName`, prefixed with `v`, and push it:

```bash
# Example, after committing and pushing the version 1.0.5 source
git tag -a v1.0.5 -m "Release 1.0.5"
git push origin v1.0.5
```

For a prerelease, use a matching `versionName` and tag, for example `1.0.4-beta.1` and `v1.0.4-beta.1`. Increase `versionCode` for prereleases too.

Follow **Actions → Publish Android release**. After both jobs succeed, the APK appears under [Releases](https://github.com/Lelluz/YTShort2Long/releases). Ordinary branch pushes do not publish anything. No new version is created automatically; you choose the version and tag.

## What is checked before publishing

- All four signing secrets are present.
- Release-tooling tests, Android JVM tests, and lint pass.
- The APK is signed and passes Android `apksigner verify`.
- The build is a single universal release APK with a positive `versionCode`.
- The compiled `versionName` exactly matches the pushed tag without its leading `v`.
- The staged APK's SHA-256 checksum still matches in the publishing job.

The target SDK stays at the validated API 36. The `OldTargetApi` upgrade advisory is deliberately excluded from release gating so that newer SDKs on hosted runners do not break a tagged build. Other lint warnings still fail the build. Target-SDK upgrades require separate compatibility testing.

Android emulator/device instrumentation tests are not run by this release workflow. Keep running those separately for changes to playback, rendering, or export behavior. The workflow does not compare `versionCode` with earlier releases; increasing it remains a maintainer responsibility.

The temporary keystore is restored only for signing and removed in an `always()` cleanup step. It is never included in the workflow artifact or the release. Public APK artifacts are retained in Actions for seven days; published release assets remain available independently.

## Signed local builds

The Gradle release configuration reads four environment variables:

| Environment variable | Value |
| --- | --- |
| `ANDROID_KEYSTORE_PATH` | Absolute path to the keystore file. |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password. |
| `ANDROID_KEY_ALIAS` | Key alias. |
| `ANDROID_KEY_PASSWORD` | Key password. |

Set them in your local process without committing their values, then run:

```powershell
.\gradlew.bat :app:assembleRelease
```

Signed output: `app/build/outputs/apk/release/app-release.apk`. With none of these variables set, local builds produce `app-release-unsigned.apk`. An incomplete signing configuration fails immediately instead of silently producing an unsigned build.

## Troubleshooting

| Problem | Resolution |
| --- | --- |
| Missing secret | Add all four repository secrets, then use **Re-run failed jobs** on the existing workflow run. |
| Tag/version mismatch | Publish a new tag matching the intended compiled version. |
| Invalid keystore, alias, or password | Check the four secrets against the same keystore; encode the complete binary file as Base64. |
| Release creation denied | Check repository/organization Actions policy and the publish job's `contents: write` permission. |
| A release already exists for the tag | Published releases are not overwritten. For a new build, increase the app version/code and publish a new tag. If an upload failed and left an incomplete release, remove that incomplete release before rerunning the publish job. |
| Latest-download button returns 404 | It starts working after the first successful stable release with the `YTShort2Long.apk` asset. Prereleases do not provide the stable latest download. |
| Android refuses an update | Confirm the same signing key was used and that `versionCode` increased. Debug and release certificates differ. |

## References

- [Android app signing](https://developer.android.com/studio/publish/app-signing)
- [GitHub Actions secrets](https://docs.github.com/en/actions/how-tos/write-workflows/choose-what-workflows-do/use-secrets)
- [GitHub CLI release creation](https://cli.github.com/manual/gh_release_create)

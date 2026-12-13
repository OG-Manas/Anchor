# Anchor

**Anchor** is a 100% offline Android focus and screen-time companion built with Kotlin and Jetpack Compose (Material 3).

- **Download Website**: [og-manas.github.io/Anchor](https://og-manas.github.io/Anchor/) (hosted from `docs/`)
- **APK Releases**: [GitHub Releases](https://github.com/OG-Manas/Anchor/releases)

## Features

- **Short-Form Blocker & Daily Budget**: Detects and blocks Instagram Reels, YouTube Shorts, TikTok, Facebook Reels, and Snapchat Spotlight with a configurable daily budget (`0m` instant block, `5m`, `10m`, or `15m`).
- **Time-Boxed Prompts**: Shows a mindful pause overlay (`2m`, `5m`, or `10m` unlock, or *Step Back*) before opening selected apps.
- **Strict Mode & Settings Guard**: Locks protection settings behind a PBKDF2-hashed 4–8 digit PIN.
- **Zero-Network Privacy**: The `INTERNET` permission is intentionally omitted from `AndroidManifest.xml`—all usage data and settings remain on your device.
- **Obsidian Dark & Calm Paper Light**: Switchable dark-first and light Material 3 themes.

## Build Locally

```bash
./gradlew testDebugUnitTest assembleDebug
```

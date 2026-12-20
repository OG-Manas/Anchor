# Anchor

**Anchor** (`v2.0.0`) is a 100% offline Android digital wellbeing companion built with Kotlin and Jetpack Compose (Material 3).

> *"Your time belongs to you. Anchor simply helps you notice where it goes."*

- **Download Website**: [og-manas.github.io/Anchor](https://og-manas.github.io/Anchor/) (hosted from `docs/`)
- **APK Releases**: [GitHub Releases](https://github.com/OG-Manas/Anchor/releases)

## Four Destinations, One Experience

- **Today (Reclaim)**: Greeting & date, 3-state Protection Status, Reclaimed Time Orb (conservative estimate with methodology), Screen-Time Summary (vs. 7-day average, app opens, night usage), Top 5 Most-Used Apps, Anchor Activity timeline, and daily suggestion.
- **Control (BePresent & NoScroll)**: Progressive doorway prompts based on today's opens and usage, 3-stage NoScroll short-form boundaries (Awareness → Boundary → Gentle Stop) with custom budgets, temporary pause (`15m / 30m / 60m`), Strict Mode PIN lock with throttling, and per-app rules (`Off`, `Time-Boxed Prompt`, `Daily Limit`, `Always Blocked`).
- **Focus**: Focus timer (`15m / 25m / 45m / 60m / Custom`) with `Deep Focus`, `Study`, `Rest`, and `Custom` modes, active app pausing, completion reflection, and Focus session history.
- **You**: Interactive Weekly Chart, Weekly Recap Story, 30-day Monthly Heatmap, Reality Check onboarding/replay, Permission Health (with Android 13+ Restricted Settings guide), Warm Ivory / Deep Charcoal / System theme modes, and local JSON Data Export / Clear / Reset.

## Privacy

- Zero network permissions (`INTERNET` intentionally omitted from `AndroidManifest.xml`).
- All usage logs, intervention records, focus sessions, and PBKDF2-hashed PINs remain strictly on-device.

## Build Locally

```bash
./gradlew testDebugUnitTest assembleDebug
```

## Team

- **[@OG-Manas](https://github.com/OG-Manas)** — Owner
- **[@mayank-devx](https://github.com/mayank-devx)** — Co-owner & Maintainer

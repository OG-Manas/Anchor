# Anchor

**Anchor** (`v2.1.0`) is a 100% offline Android digital wellbeing companion built with Kotlin and Jetpack Compose (Material 3).

> *"Your time belongs to you. Anchor simply helps you notice where it goes."*

- **Download Website**: [og-manas.github.io/Anchor](https://og-manas.github.io/Anchor/) (hosted from `docs/`)
- **APK Releases**: [GitHub Releases](https://github.com/OG-Manas/Anchor/releases)

## Four Destinations, One Experience

- **Home**: Greeting & Level/XP badge, Time Saved Orb (conservative estimate with methodology), Planned Activities with one-tap **Start Focus**, 7-day trend sparkline, Today's unified timeline, and Top 5 Most Used Apps with rule badges.
- **Focus**: Centered 2h daily focus goal ring with a floating **Start focus timer** pill (Countdown, Pomodoro, or Stopwatch), `Deep Focus`, `Study`, `Rest`, and `Custom` modes, topic/subject selection, active session timer with interruption tracking, and post-session reflection.
- **Plan**: Weekly Monday–Sunday calendar strip, visual day time axis bar, recurring time blocks (`Study`, `Deep Focus`, `Break`, `Bedtime`) with inline `Start Focus / Skip / Edit / Delete` actions, and one-tap Suggested Schedules.
- **Blocks**: App limits with `+ Add App`, **Block Shorts** with daily budgets (`0m / 5m / 10m / 15m / 30m`) per platform, **Block Websites** domain manager, and quick access to **Settings** (master protection & pause, Strict Mode PIN with throttling, permissions, Warm Ivory / Deep Charcoal / System themes, diagnostics, and local JSON data export/clear/reset).
- **Onboarding & Recap**: 6-step guided **Reality Check** setup and a Weekly Recap dialog.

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

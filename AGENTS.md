# AGENTS.md — Anchor Engineering & Skills Guide

## Project Profile
- **Application**: Anchor (`com.anchor.focus`), local-first Android digital wellbeing app (Reclaim × BePresent × NoScroll × Focus).
- **Stack**: Single-module Gradle project (`:app`), Kotlin `2.3.20`, AGP `9.0.1`, `minSdk 26`, `targetSdk 35`, `compileSdk 36`.
- **UI**: Jetpack Compose (Material 3), Navigation 3 (`androidx.navigation3`), ViewModel + `StateFlow`, `collectAsStateWithLifecycle`.
- **Persistence**: Room `2.7.0` (KSP + exported schemas under `app/schemas`) and DataStore Preferences `1.1.4`.
- **System Integration**: `AccessibilityService`, Foreground Service (`specialUse`), `UsageStatsManager`, local PBKDF2 Strict Mode PIN.
- **Privacy Boundary**: Strictly offline (`INTERNET` permission is intentionally absent). Keep all user usage, intervention, and focus data on-device.
- **Testing**: JUnit4 (`junit:4.13.2`), `kotlinx-coroutines-test`, Compose UI Test (`androidx.compose.ui:ui-test-junit4`), AndroidX Test & Espresso (`src/test` and `src/androidTest`).

---

## Project-Specific Guardrails (Supersedes Generic Skill Snippets)
1. **No Hilt / DI Framework**: Anchor does not use Hilt. Adapt `@HiltViewModel` / `@Inject` / `hiltViewModel()` examples in skills to constructor injection / manual ViewModel factories.
2. **Pure Android (Not KMP/CMP)**: Ignore `commonMain` / `iosMain` / CMP multiplatform notes inside installed `compose-*` skills.
3. **Offline-Only**: Ignore Retrofit, OkHttp, Crashlytics, or network-pinning steps unless networking is explicitly introduced later.
4. **Navigation 3 Only**: Use `androidx.navigation3` (`navigation-3`), never Navigation Compose 2.x.
5. **Testing Conventions**: Use **JUnit4** and **in-memory Fakes** (`picking-test-doubles`, `testing-coroutines-with-runtest`). Do not introduce JUnit5, Mockito, MockK, Robolectric, or third-party Gradle plugins unless explicitly requested.
6. **Compose Stability Authority**: Treat Google's `jetpack-compose-performance` skill as authoritative—under Strong Skipping Mode, keep standard `kotlin.collections.List` and avoid blanket `@Immutable` / `ImmutableList` annotations.
7. **Execution Mode**: When a review skill (e.g., `kotlin-quality`) suggests spawning parallel agents, follow standard Antigravity subagent tools (`invoke_subagent`) only when appropriate or run categories sequentially in one pass.

---

## Installed Skills Index (`.agents/skills/`)

### Kotlin, Architecture & Compose Engineering
| Domain | Skill | Use When |
|---|---|---|
| Kotlin quality | [`kotlin-quality`](.agents/skills/kotlin-quality/SKILL.md) | Auditing coroutines, Flow operators, null safety, sealed/value types, collections |
| Screen architecture | [`compose-architecture`](.agents/skills/compose-architecture/SKILL.md) | Structuring Screen/Content split, `UiState`/`UiAction`, `collectAsStateWithLifecycle` |
| Side effects | [`compose-effects`](.agents/skills/compose-effects/SKILL.md) | Implementing `LaunchedEffect`, `DisposableEffect`, `SideEffect`, `snapshotFlow`, `produceState` |
| Animations | [`compose-animations`](.agents/skills/compose-animations/SKILL.md) | Choosing `animate*AsState`, `updateTransition`, `AnimatedContent`, `Animatable`, `graphicsLayer` |
| Modifiers & Custom Drawing | [`compose-modifier-system`](.agents/skills/compose-modifier-system/SKILL.md) | Custom `Modifier.Node`, modifier order, layout phase, `drawBehind` / `drawWithCache` |
| Compose performance | [`jetpack-compose-performance`](.agents/skills/jetpack-compose-performance/SKILL.md) | Auditing recomposition, Strong Skipping, phase deferral, `LazyColumn` `key`/`contentType` |
| Navigation | [`navigation-3`](.agents/skills/navigation-3/SKILL.md), [`navigation-event`](.agents/skills/navigation-event/SKILL.md) | Implementing Navigation 3 routes, backstacks, scenes, and predictive back |

### Persistence, Background Services & Security
| Domain | Skill | Use When |
|---|---|---|
| Room & DataStore | [`android-data-persistence`](.agents/skills/android-data-persistence/SKILL.md) | Designing Room entities/DAOs/migrations, DataStore Preferences, repositories |
| Services & WorkManager | [`android-background-work`](.agents/skills/android-background-work/SKILL.md) | Foreground service types (API 34+), WorkManager periodic jobs, Doze/App Standby |
| Security & hardening | [`security-and-hardening`](.agents/skills/security-and-hardening/SKILL.md) | Keystore crypto, input validation, R8 log stripping, local data privacy |
| Permissions & Intents | [`android-permissions-security`](.agents/skills/android-permissions-security/SKILL.md), [`android-intent-security`](.agents/skills/android-intent-security/SKILL.md) | Auditing manifest permissions, exported services/receivers, Intent safety |
| Play policy & R8 | [`play-policy-insights`](.agents/skills/play-policy-insights/SKILL.md), [`r8-analyzer`](.agents/skills/r8-analyzer/SKILL.md) | Reviewing Play Accessibility/foreground/package disclosures and R8 keep rules |

### Accessibility, Layout & UI Design
| Domain | Skill | Use When |
|---|---|---|
| Accessibility | [`android-accessibility`](.agents/skills/android-accessibility/SKILL.md) | TalkBack semantics, 48dp touch targets, contrast ratios, Accessibility Scanner |
| Layout structure | [`layout-foundations`](.agents/skills/layout-foundations/SKILL.md), [`scaffold-and-navigation-chrome`](.agents/skills/scaffold-and-navigation-chrome/SKILL.md) | Structuring `Scaffold`, navigation bar chrome, non-redundant Compose containers |
| Visual polish | [`spacing-and-rhythm`](.agents/skills/spacing-and-rhythm/SKILL.md), [`alignment-and-hierarchy`](.agents/skills/alignment-and-hierarchy/SKILL.md) | 4/8/16/24/32dp spacing rhythm, typography hierarchy, calm card layout |
| Lists & states | [`list-and-grid-layouts`](.agents/skills/list-and-grid-layouts/SKILL.md), [`stateful-screen-layouts`](.agents/skills/stateful-screen-layouts/SKILL.md) | Lazy list structure and loading/empty/permission-missing/unavailable screen states |
| Adaptive & insets | [`adaptive`](.agents/skills/adaptive/SKILL.md), [`edge-to-edge`](.agents/skills/edge-to-edge/SKILL.md) | Window size classes, foldables, edge-to-edge insets, IME padding |
| Design systems | [`design-system`](.agents/skills/design-system/SKILL.md), [`ui-ux-pro-max`](.agents/skills/ui-ux-pro-max/SKILL.md) | Design tokens, palettes, typography scales, calm UX audits |

### Testing, Verification & Tooling
| Domain | Skill | Use When |
|---|---|---|
| Strategy & doubles | [`testing-setup`](.agents/skills/testing-setup/SKILL.md), [`choosing-what-to-test`](.agents/skills/choosing-what-to-test/SKILL.md), [`picking-test-doubles`](.agents/skills/picking-test-doubles/SKILL.md) | Deciding test scope, setting up harnesses, building in-memory Fakes |
| Coroutines & Flow | [`testing-coroutines-with-runtest`](.agents/skills/testing-coroutines-with-runtest/SKILL.md), [`testing-flows-with-turbine`](.agents/skills/testing-flows-with-turbine/SKILL.md) | Testing `suspend` functions, `ViewModel`, `TestScope`, `StateFlow`/`Room` Flows |
| Compose UI tests | [`structuring-a-compose-test`](.agents/skills/structuring-a-compose-test/SKILL.md), [`finding-nodes-by-tag-text-content`](.agents/skills/finding-nodes-by-tag-text-content/SKILL.md), [`asserting-node-state-and-text`](.agents/skills/asserting-node-state-and-text/SKILL.md), [`clicking-and-scrolling`](.agents/skills/clicking-and-scrolling/SKILL.md) | Writing Compose UI tests (`createComposeRule`, tags, assertions, scroll actions) |
| Sync, lists & state | [`synchronizing-with-idle`](.agents/skills/synchronizing-with-idle/SKILL.md), [`testing-animations-deterministically`](.agents/skills/testing-animations-deterministically/SKILL.md), [`testing-lazy-lists`](.agents/skills/testing-lazy-lists/SKILL.md), [`testing-state-restoration`](.agents/skills/testing-state-restoration/SKILL.md) | Eliminating flaky waits, stepping `mainClock`, testing `LazyColumn` and `rememberSaveable` |
| A11y & test debug | [`enabling-accessibility-checks`](.agents/skills/enabling-accessibility-checks/SKILL.md), [`printing-the-semantics-tree`](.agents/skills/printing-the-semantics-tree/SKILL.md), [`auditing-compose-test-suite`](.agents/skills/auditing-compose-test-suite/SKILL.md) | Enabling Compose a11y checks, inspecting semantics trees, reviewing UI test quality |
| Instrumentation & ADB | [`running-instrumented-tests-with-androidjunit4`](.agents/skills/running-instrumented-tests-with-androidjunit4/SKILL.md), [`launching-activities-with-activityscenario`](.agents/skills/launching-activities-with-activityscenario/SKILL.md), [`cross-app-tests-with-uiautomator`](.agents/skills/cross-app-tests-with-uiautomator/SKILL.md) | Instrumented `AndroidJUnit4` runs, `ActivityScenario`, cross-app `AccessibilityService`/Settings Guard tests |
| Device & perf debugging | [`android-cli`](.agents/skills/android-cli/SKILL.md), [`installing-and-managing-apps`](.agents/skills/installing-and-managing-apps/SKILL.md), [`extracting-logs-with-logcat`](.agents/skills/extracting-logs-with-logcat/SKILL.md), [`anr-audit-and-fix`](.agents/skills/anr-audit-and-fix/SKILL.md), [`android-profiler`](.agents/skills/android-profiler/SKILL.md) | Building/deploying to device, ADB install/reset, Logcat triage, ANRs, Perfetto traces |

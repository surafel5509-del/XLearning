# Build & Verification Guide

This document separates **checks executed on real Gradle + Android SDK 35 (GitHub Actions CI)**,
**checks executed inside the Arena sandbox**, and **checks that still require an emulator/device**.

## 1. Real Gradle + Android SDK verification (GitHub Actions CI)

Workflow: [`.github/workflows/android.yml`](../.github/workflows/android.yml) on `ubuntu-latest` (JDK 17 Temurin,
preinstalled Android SDK + `platforms;android-35` / `build-tools;35.0.0`, `gradle/actions/setup-gradle@v5`).
Each Gradle step runs through `tools/ci_run_gradle.sh`, which retries **only** transient Maven transport errors
including HTTP 429 / 5xx (up to 4 attempts with 20s / 40s / 60s backoff, 60s connect / 120s socket timeout) and
surfaces Kotlin/KSP multi-line errors, raw JUnit bootstrap messages + recent `[XL-STEP]` markers, Android Lint XML,
and Gradle root causes as escaped GitHub check-run annotations. A once-per-minute heartbeat (`::notice::`) captures
a `jstack` of `GradleWorkerMain` (`"main"` frames first) after 2 minutes on a single test and stops a stalled run at
3 minutes. Robolectric runs fully **offline** (`robolectric.offline=true`) from `app/build/robolectric/offline`,
staged from two independent Gradle configurations (`robolectricAndroidAll34` = `14-robolectric-10818077-i7`,
`robolectricAndroidAll35` = `15-robolectric-12650502-i7`) and cached via `actions/cache@v4`; version-keyed inputs +
size checks (>50 MB per jar) let `stageRobolectricAndroidAll` skip repository resolution entirely on cache hits.

### Latest: v1.4.0 (versionCode 5) — Vibrant learning path, duotone icons, colourful chunky CTAs & honest word-level speaking feedback

Run [`48134836382`](https://github.com/surafel5509-del/XLearning/actions/runs/48134836382) (`1bb8cc8`, branch
`arena/0a2fd069-xlearning`, 2026-12-08 18:49:41–19:01:00 UTC) — **ALL GREEN**
(`static-and-assets` / check-run `147720420809`; `gradle-build-test-lint` 11m17s / check-run `147720421056`;
0 error annotations).

| Step | Result | Scope |
|---|---|---|
| `static-and-assets` | **PASS** | `tools/static_audit.py` (`files=132 enums=46 ctors=332 issues=0`) + `tools/verify_packaged_assets.py` (`shards=25 vocab=14615 questions=1294 mp3=2724 errors=0`) |
| `:app:stageRobolectricAndroidAll :app:assembleDebug` | **PASS** | Kotlin 2.1.10 + Compose + KSP Room v1 + AAPT2 across the winding Learn path, duotone design system, 269 bundled illustrations, six palettes & Reduce Motion; `versionName=1.4.0-debug`, `versionCode=5` |
| `:app:testDebugUnitTest` | **PASS (82/82 tests)** | **55 pure-JVM domain** (49 existing + 6 `LearningPathPlannerTest`) + **27 Robolectric** (6 `BackupManagerTest`, 2 `PackagedSeedIntegrationTest`, 3 `IllustrationCatalogIntegrationTest`, 6 `ThemeDesignSystemTest`, 4 `VibrantWorkflowTest`, 2 `PictureStudioWorkflowTest`, 2 `NavigationRoutesSmokeTest`, 1 `FocusAndHubsWorkflowTest`, 1 `MainActivityStartLearningTest`) |
| `:app:lintDebug` | **PASS (0 errors)** | `abortOnError = true`, `warningsAsErrors = false` |
| `:app:assembleRelease` | **PASS** | Unsigned release build (`1.4.0`, `versionCode=5`) with R8 full-mode + `shrinkResources` |
| Upload artifacts | **PASS** | Artifact `apks-schemas-and-reports` (ID `16201807420`, 156,248,945 bytes) uploaded at `2026-12-08T19:00:51Z` |

Test totals are counted from the `@Test` methods in `app/src/test`; the sandbox blocks Actions log streaming and
artifact downloads, so per-step timings and the JUnit XML breakdown could not be read here.

**v1.4.0 test additions & upgrades (all passing on `48134836382`; all Robolectric suites pinned to `@Config(sdk = [34])`):**
- `LearningPathPlannerTest` (6 pure-JVM, registered in `tools/jvm_harness/JvmTestRunner.kt`): bounded winding sway
  (centered start, alternating sides, safe for negative/huge step indices), unit stops marking the first unfinished
  lesson current, a chest after every two non-final lessons plus a trailing unit exam, star thresholds that reward
  only real best scores (never unfinished lessons), final-exam centering, and `WordMatchPlanner` tokenization
  (punctuation preserved, missed beats matched, `formatPercent` clamping NaN/out-of-range input and printing one decimal).
- `ThemeDesignSystemTest` (3 → 6): adds `AcademyBrandColors` + `VibrantToneSpec` WCAG checks, a 6 palettes ×
  light/dark × 8 tones AA sweep, and two Compose tests covering marker headlines, word-match tokens and the tactile
  controls (one `setContent` composition per test).
- `VibrantWorkflowTest` (4 new Compose/Robolectric tests over the real seed + in-memory Room): winding level map →
  stat strip → stop popover → lesson launch → section guide; games hub listing all 13 toned modes and routing
  Sentence Building / Daily Challenge; Speaking mic tab showing un-scored target words (first word highlighted, no
  score pill before recognition); blank locked-question review staying neutral while a wrong answer and the exam
  pass mark stay honest.

**APKs & reports (`48134836382`):** open the run page → **Artifacts** → `apks-schemas-and-reports`
([API zip URL](https://api.github.com/repos/surafel5509-del/XLearning/actions/artifacts/16201807420/zip)):
- Zipped size: **156,248,945 bytes**; retention 14 days (expires `2026-12-22T19:00:46Z`). The sandbox cannot reach
  `*.blob.core.windows.net`, so the zip digest is not recorded here — run `sha256sum` after downloading.
- Contains `app-debug.apk` (`com.englishmaster.academy.debug`, debug-signed), `app-release-unsigned.apk`
  (R8-shrunk), JUnit XML/HTML, `lint-results-debug.*`, exported `app/schemas/`, and `/tmp/gradle-*.log`.
- `adb install -r app-debug.apk` upgrades `1.3.0-debug (4)` and earlier in place (`versionCode = 5`, Room v1
  unchanged). Switching between a self-signed release (`com.englishmaster.academy`) and CI debug (`.debug` suffix)
  still requires uninstalling the other package first.

### Previous: v1.3.0 (versionCode 4) — Tactile EdTech redesign + offline Picture Studio (274 uploads: 269 shipped, 5 excluded)

Run [`48076045385`](https://github.com/surafel5509-del/XLearning/actions/runs/48076045385) (`9fe863f`, branch
`arena/0a2fd069-xlearning`, 2026-12-08 13:58:45–14:12:03 UTC) — **ALL GREEN**
(`static-and-assets` 13s / check-run `147511205025`; `gradle-build-test-lint` 13m15s / check-run `147511204831`;
0 error annotations; only a runner notice that `actions/cache@v4` targets Node 20 and runs on forced Node 24).
Hard per-step bounds remain 15 / 12 / 12 / 15 min inside the 45-minute job.

| Step | Result | Scope |
|---|---|---|
| `static-and-assets` | **PASS (13s)** | `tools/static_audit.py` rules 1–10 + import checks (`files=126 enums=42 ctors=328 issues=0`) + `tools/verify_packaged_assets.py` (`shards=25 vocab=14615 questions=1294 mp3=2724 errors=0`) |
| Robolectric SDK cache | **PASS** | Restored both offline instrumented SDK 34 & 35 jars; zero runtime `repo1.maven.org` fetches |
| `:app:stageRobolectricAndroidAll :app:assembleDebug` | **PASS (4m43s)** | Kotlin 2.1.10 + Compose + KSP Room v1 + AAPT2 across Picture Studio, 269 bundled illustrations (~25 MB, 8 category subdirs), tactile design system, six palettes & Reduce Motion; `versionName=1.3.0-debug`, `versionCode=4` |
| `:app:testDebugUnitTest` | **PASS (1m38s, 69/69 tests)** | **49 pure-JVM domain** (43 existing + 6 `PictureQuizPlannerTest`) + **11 Robolectric data/backup/catalog** (6 `BackupManagerTest` + 2 `PackagedSeedIntegrationTest` + 3 `IllustrationCatalogIntegrationTest`) + **9 Compose/Robolectric shell, route, Focus, Picture Studio & theme tests** (breakdown below) |
| `:app:lintDebug` | **PASS (2m38s, 0 errors)** | `abortOnError = true`, `warningsAsErrors = false`; non-fatal lint warnings remain reported in `lint-results-debug.*` |
| `:app:assembleRelease` | **PASS (3m47s)** | Unsigned release build (`1.3.0`, `versionCode=4`) with R8 full-mode + `shrinkResources` |
| Upload artifacts | **PASS (7s)** | Artifact `apks-schemas-and-reports` (ID `16176415251`) uploaded at `2026-12-08T14:11:57Z` |

**v1.3.0 test additions & upgrades (all 69 passing on `48076045385`; all Robolectric suites pinned to `@Config(sdk = [34])`):**
- `PictureQuizPlannerTest` (6 pure-JVM, registered in `tools/jvm_harness/JvmTestRunner.kt`): hypernym/member
  (`bird`, `fish`) & lookalike `choiceGroup` exclusion while allowing distinct specific birds; all primary targets
  build deterministic 4-option mutually compatible grids; primary-only pool excludes variants, mascots, decor &
  unshipped files; ABCD & verified digits (`0,2,4,5,6,7,8,9`) follow `conceptOrder` with X final (24th); target
  selection prefers unused + unmastered concepts and survives `Int.MIN_VALUE` seeds; deterministic bounded XP
  scoring (8/8 = 24 XP) and mascot/star reward selection.
- `IllustrationCatalogIntegrationTest` (3 Robolectric against merged app assets): loads all **269** shipped files in
  recorded order while excluding the 5 unsafe/stock uploads (rifle #85, radiation #237, Shutterstock #267/#268/#272);
  verifies A–Z, digits, sense-checked `wordId` bindings (132/132 exist in packaged vocab; unbound concepts stay
  `null`) and full distractor pools; checks power-of-two bitmap sampling and rejects `..`, backslash, `//`, leading
  `/`, non-`illustrations/` paths, and missing assets.
- `PictureStudioWorkflowTest` (2 Compose, `w390dp-h844dp`, `NATIVE` graphics, `PAUSED` looper, `autoAdvance=false`):
  (a) plays all **8 rounds** of an `animals` quiz against real in-memory Room + bundled catalog/seed, locks answers
  after selection, checks reveal/Continue, verifies exactly one `PICTURE_QUIZ` activity + persisted XP, asserts Room
  `vocab_progress` keys equal **only** the sense-checked bound targets (unbound targets never invent `wordId`s),
  waits out the finite 850 ms celebration, scrolls `picture_result_root` to `picture_play_again`, and verifies replay
  resets to session 2 round 0 before clean shutdown; (b) scrolls `picture_category_root` (`abcd`) with single-shot
  `performScrollToIndex` to index 23 (`ill_036_letter_x`, 24th primary), opens X, and verifies the anchor phrase
  `"X is the last sound in box."` with box #239 kept `FINAL`.
- `NavigationRoutesSmokeTest` (2): adds all **4 Picture Studio routes** (category browser + quiz for category &
  mixed) to the every-destination real-VM/Room/seed traversal alongside the wide `960×720dp` `NavigationRail` trip.
- `ThemeDesignSystemTest` (3): retains all 6 palettes × light/dark WCAG AA + pastel/on-pastel (`≥ 4.5:1`) & CEFR
  checks, and drives live `SettingsScreen` (`settings_root_list` + `awaitDisplayedWithScroll`) across
  `theme_mode_DARK` → `palette_EMERALD_SCHOLAR` → `palette_VIOLET_NOVA` → `palette_CRIMSON_ROSE` →
  `reduce_motion_switch` → `theme_mode_LIGHT`, awaiting applied `ColorScheme` and DataStore persistence.
- Existing `FocusAndHubsWorkflowTest` (1), `MainActivityStartLearningTest` (1), `BackupManagerTest` (6),
  `PackagedSeedIntegrationTest` (2), and all 43 earlier pure-JVM domain tests continue to pass.

**APKs & reports (`48076045385`):** open the run page → **Artifacts** → `apks-schemas-and-reports`
([API zip URL](https://api.github.com/repos/surafel5509-del/XLearning/actions/artifacts/16176415251/zip)):
- Zipped size: **156,034,433 bytes**; digest: `sha256:bf23faf1431f008977eae25d95d16d64bf6a2b2177f75ba347ac60c78ade03ea`;
  retention 14 days (expires `2026-12-22T14:11:50Z`).
- Contains `app-debug.apk` (`com.englishmaster.academy.debug`, debug-signed, installable directly),
  `app-release-unsigned.apk` (R8-shrunk; sign with your release keystore), JUnit XML/HTML, `lint-results-debug.*`,
  exported `app/schemas/`, and `/tmp/gradle-*.log`.
- `adb install -r app-debug.apk` upgrades `1.2.0-debug (3)` / `1.1.0-debug (2)` / `1.0.0-debug (1)` in place
  (`versionCode = 4`, Room v1 unchanged; `reduce_motion` defaults to `false` in DataStore and is included in backups).
  Switching between a self-signed release (`com.englishmaster.academy`) and CI debug (`.debug` suffix) still requires
  uninstalling the other package first.

### Previous: v1.2.0 (versionCode 3) — Guided Focus Sessions, redesigned hubs, analytics & six-palette Material 3

Run [`47937132587`](https://github.com/surafel5509-del/XLearning/actions/runs/47937132587) (`f285f4b`, branch
`arena/0a2fd069-xlearning`, 2026-12-07 22:43:50–22:54:04 UTC) — **ALL GREEN**
(`static-and-assets` 10s / check-run `147040666718`; `gradle-build-test-lint` 10m10s / check-run `147040666339`;
**0 check-run annotations on both jobs**). Hard per-step bounds remain 15 / 12 / 12 / 15 min inside the 45-minute job.

| Step | Result | Scope |
|---|---|---|
| `static-and-assets` | **PASS (10s)** | `tools/static_audit.py` (`files=114 enums=35 ctors=308 issues=0`) + `tools/verify_packaged_assets.py` (`shards=25 vocab=14615 questions=1294 mp3=2724 errors=0`) |
| `:app:assembleDebug` | **PASS (3m45s)** | Full Kotlin 2.1.10 + Compose + KSP Room v1 + AAPT2 compile of new Focus runner, v2 components, six palettes, and all rebuilt Home/Learn/Skills/Practice/Stats/Achievements hubs; `versionName=1.2.0-debug`, `versionCode=3` |
| `:app:testDebugUnitTest` | **PASS (1m14s, 58/58 tests)** | **43 pure-JVM domain** (37 existing + 6 `FocusSessionPlannerTest`) + 6 `BackupManagerTest` + 2 `PackagedSeedIntegrationTest` + **7 Compose/Robolectric shell, route, Focus-workflow & theme tests** (breakdown below) |
| `:app:lintDebug` | **PASS (1m47s, 0 errors)** | `abortOnError = true`, `warningsAsErrors = false`; non-fatal lint warnings remain reported in `lint-results-debug.*` |
| `:app:assembleRelease` | **PASS (2m52s)** | Unsigned release build (`1.2.0`, `versionCode=3`) with R8 full-mode + `shrinkResources` |
| Upload artifacts | **PASS (5s)** | Artifact `apks-schemas-and-reports` (ID `16114170037`) uploaded at `2026-12-07T22:53:59Z` |

**v1.2.0 test additions & upgrades (all passing on `47937132587`):**
- `FocusSessionPlannerTest` (6 pure-JVM, registered in `tools/jvm_harness/JvmTestRunner.kt`): empty-plan safety; first-open
  vs all-done review index (`0`) and out-of-range `safeIndex`; wrap-once `nextIncompleteIndex`; skip preference for open
  tasks + single-item / negative-index edges; separate `taskFraction` vs clamped `minuteFraction` with negative
  minute/XP clamping; and `isStreakAtRisk` requiring a carried streak from yesterday below `MIN_DAILY_XP = 10`.
- `FocusAndHubsWorkflowTest` (1 Robolectric SDK 34, `w390dp-h844dp`, `NATIVE` graphics, `PAUSED` looper): against the real
  bundled seed, real in-memory Room and explicit `AppContainer`, (a) lets the real first dashboard load generate today's
  plan, fires `FocusSessionViewModel.completeCurrentAndAdvance()` twice rapidly off-main-thread and proves `updatingTask`
  rejects the second call so **exactly one** completion is written, task IDs stay unchanged, and `generatedBy = "MANUAL"`;
  (b) mounts compact `AcademyAppShell`, verifies Home keeps that `MANUAL` plan intact, taps `home_start_focus`, completes
  a task via `focus_complete_next` in UI, verifies `focus_pause_toggle` / `focus_open_activity` / `focus_skip` and that
  pause/skip do not change completed counts (or `focus_finish_back` if already complete), returns to Home, visits Learn
  (`Pre-A1 to C2 journey`), Skills (`Core skill studios`), Practice (`Exam readiness`), and More → `Guided Focus Session`
  back into `focus_session_root`.
- `NavigationRoutesSmokeTest` (2): adds `Routes.FOCUS` to the every-destination real-VM/Room/seed traversal alongside the
  wide `DpSize(960.dp, 720.dp)` `NavigationRail` round-trip through the rebuilt hubs.
- `ThemeDesignSystemTest` (3): WCAG AA now covers **all 6 `AppThemePalette`s × light/dark** including `warningContainer` /
  `onWarningContainer` and `infoContainer` / `onInfoContainer`; CEFR badge contrast; and live `SettingsScreen` switching
  `theme_mode_DARK` → `palette_EMERALD_SCHOLAR` → `palette_VIOLET_NOVA` → `palette_CRIMSON_ROSE` → `theme_mode_LIGHT`,
  awaiting each applied `MaterialTheme.colorScheme` and asserting DataStore persisted `LIGHT` + `CRIMSON_ROSE`.
- Existing `MainActivityStartLearningTest` (1), `BackupManagerTest` (6), and `PackagedSeedIntegrationTest` (2) all still pass.

**APKs & reports (`47937132587`):** open the run page → **Artifacts** → `apks-schemas-and-reports`
([API zip URL](https://api.github.com/repos/surafel5509-del/XLearning/actions/artifacts/16114170037/zip)):
- Zipped size: **106,929,061 bytes**; digest: `sha256:c0c7b391de7185d49bd455b097115eda01434bdb6da53e37be79ea5e802f92c4`;
  retention 14 days (expires `2026-12-21T22:53:54Z`).
- Contains `app-debug.apk` (`com.englishmaster.academy.debug`, debug-signed, installable directly),
  `app-release-unsigned.apk` (R8-shrunk; sign with your release keystore), JUnit XML/HTML, `lint-results-debug.*`,
  exported `app/schemas/`, and `/tmp/gradle-*.log`.
- `adb install -r app-debug.apk` upgrades `1.1.0-debug (2)` or `1.0.0-debug (1)` in place (`versionCode = 3`, Room v1
  unchanged). Switching between a self-signed release (`com.englishmaster.academy`) and CI debug (`.debug` suffix) still
  requires uninstalling the other package first.

### Earlier: v1.1.0 (versionCode 2) — Start-learning crash fix + professional UI/theme upgrade

Run [`47897565588`](https://github.com/surafel5509-del/XLearning/actions/runs/47897565588) (`5a27106`, branch
`arena/0a2fd069-xlearning`, 2026-12-07 19:02–19:15 UTC) — **ALL GREEN**
(`static-and-assets` 14s / check-run `146904148582`; `gradle-build-test-lint` 12m53s / check-run `146904148899`;
**0 check-run annotations on both jobs**). Each Gradle step also has a hard Actions `timeout-minutes` bound
(15 / 12 / 12 / 15 min) inside the 45-minute job timeout.

| Step | Result | Scope |
|---|---|---|
| `static-and-assets` | **PASS (14s)** | `tools/static_audit.py` + `tools/verify_packaged_assets.py` |
| `:app:assembleDebug` | **PASS (4m51s)** | Manifest merger, AAPT2 resources (incl. refreshed launcher/splash vectors & day/night/v27 themes), KSP Room v1 (36 entities + DAOs + schema export `app/schemas/`), Kotlin 2.1.10 + Compose compiler across all `src/main` sources, D8 dexing & APK packaging (`noCompress` MP3/gz), `versionName=1.1.0-debug`, `versionCode=2` |
| `:app:testDebugUnitTest` | **PASS (1m30s, 51/51 tests)** | 37 pure-JVM domain tests + 6 `BackupManagerTest` + 2 `PackagedSeedIntegrationTest` + **6 new Compose/Robolectric regression & design-system tests** (breakdown below) |
| `:app:lintDebug` | **PASS (2m19s, 0 errors)** | `abortOnError = true`, `warningsAsErrors = false`; non-fatal lint warnings remain reported in `lint-results-debug.*` |
| `:app:assembleRelease` | **PASS (3m53s)** | Unsigned release build (`1.1.0`, `versionCode=2`) with R8 full-mode + `shrinkResources` (includes `kotlinx.serialization` DTO/entity keep rules) |
| Upload artifacts | **PASS (5s)** | Artifact `apks-schemas-and-reports` (ID `16094444261`) uploaded at `2026-12-07T19:14:46Z` |

**New Compose + Navigation + theme tests (all passing on `47897565588`, Robolectric SDK 34 + `NATIVE` graphics + `PAUSED` looper):**
- `MainActivityStartLearningTest` (1): launches the **real `MainActivity` + `EnglishMasterApp`** on a fresh app data
  directory at `w390dp-h844dp`, waits for real cold import of all 25 bundled shards, completes all 4 onboarding steps
  as `"Selam"`, taps **Start learning** twice back-to-back, asserts `home_root_list` + `"Hello, Selam!"` appear (no
  `"No active learner profile"` fallback), scrolls to `"Continue learning"`, verifies **exactly one** persisted
  `"Selam"` profile in Room, then clicks `top_nav_learn`, `top_nav_skills`, `top_nav_practice`, `top_nav_more`, and
  `top_nav_home` and re-verifies Home.
- `NavigationRoutesSmokeTest` (2): mounts `AcademyNavGraph` with real `AppContainer` factories, real in-memory Room,
  and the real bundled seed across **every registered top-level & detail route** (levels, tracks, lessons, dictionary,
  words, grammar, phrase kinds, pronunciation, reading/listening/speaking/writing, translator, tutor, exams, 3 quiz
  modes, placement-from-settings, all `GameType`s, flashcards, decks, 4 notebook tabs, search, stats, achievements,
  settings, profiles, backup, about) asserting `nav.currentDestination` after each navigation; plus mounts
  `AcademyAppShell` at `DpSize(960.dp, 720.dp)` and round-trips all 5 `NavigationRail` destinations back to Home.
- `ThemeDesignSystemTest` (3): WCAG AA contrast checks across all 4 `AppThemePalette`s × light/dark `ColorScheme` and
  `AcademyBrandColors`; all `CefrLevel` badge colors ≥ 4.5:1 against light & dark `surface` in one composition; and a
  live `SettingsScreen` test that switches `theme_mode_DARK` then `palette_EMERALD_SCHOLAR`, awaits the applied
  `MaterialTheme.colorScheme` (`#A5B4FC` Royal Indigo dark → `#5EEAD4` Emerald dark), and verifies DataStore persisted
  `ThemeMode.DARK` + `AppThemePalette.EMERALD_SCHOLAR`.

**APKs & reports (`47897565588`):** open the run page → **Artifacts** → `apks-schemas-and-reports`
([API zip URL](https://api.github.com/repos/surafel5509-del/XLearning/actions/artifacts/16094444261/zip)):
- Zipped size: **106,629,537 bytes**; digest: `sha256:910f5847ae4edcf3cd642a4edbccc96c6458b70cbadd5b6589be9afc5280dc47`;
  retention 14 days (expires `2026-12-21T19:14:41Z`).
- Contains `app-debug.apk` (immediately installable, signed with the Android debug key; package
  `com.englishmaster.academy.debug`), `app-release-unsigned.apk` (R8-shrunk; requires your release keystore before
  install), R8 `missing_rules.txt` (if any), JUnit XML/HTML, `lint-results-debug.*`, exported `app/schemas/`, and
  `/tmp/gradle-*.log`.
- Install/upgrade a debug build on a device: `adb install -r app-debug.apk` (or tap the APK and allow install from
  that source). `versionCode = 2` upgrades an earlier `1.0.0-debug (1)` install in place; release and debug IDs differ
  by `.debug`, so switching between a self-signed release and the CI debug APK requires uninstalling the other first.

### Earlier baseline: v1.0.0

Run [`47858984057`](https://github.com/surafel5509-del/XLearning/actions/runs/47858984057) (`b3e749b`) — **ALL GREEN**
(`static-and-assets` 9s; `gradle-build-test-lint` 11m16s; 0 annotations): `assembleDebug`, 45/45 tests (37 domain + 6
`BackupManagerTest` + 2 `PackagedSeedIntegrationTest`), `lintDebug` 0 errors, R8 `assembleRelease`; artifact
`apks-schemas-and-reports` 106,523,844 bytes. Intermediate run
[`47856986440`](https://github.com/surafel5509-del/XLearning/actions/runs/47856986440) (`03513b8`) passed static,
`assembleDebug`, 45 tests, and `lintDebug` before `assembleRelease` was added.

### Real defects caught & fixed by executable tests/CI (not hypothetical)
- **v1.4.0 vibrant redesign (`89202e9` … `1bb8cc8`, green run `48134836382`):**
  - **Kotlin / Compose 1.7 compile contracts (run `48121088820`):** an import-trimming pass had dropped
    `androidx.compose.ui.graphics.Color` from `AcademyTheme.kt` (only `Color(0x…)` constructor calls remained),
    which broke `CefrLevel.badgeContentColor(): Color` and cascaded into `copy` errors in `CommonComponents`,
    `AcademyProComponents`, `CurriculumScreens` and `OnboardingScreen`; `AcademyBoldIcons` lacked
    `androidx.compose.ui.graphics.vector.path`; `FlowRow` on BOM `2024.12.01` has no `itemVerticalAlignment`;
    `Arrangement.spacedBy(…, Arrangement.Start)` needs an `Alignment`; and `OnboardingFeatureRow` mixed a named
    `tone =` argument before positional ones. Fixed in `6f88291`.
  - **Test-source compile (run `48122378587`):** `ThemeDesignSystemTest` used `dp` without
    `androidx.compose.ui.unit.dp` (`assembleDebug` passed, `compileDebugUnitTestKotlin` failed). Fixed in `c7b6f64`.
  - **Zero-width CTAs beside outlined buttons (run `48123564231`, caught by `MainActivityStartLearningTest`):**
    `OutlineChunkyButton` drew its face with `fillMaxWidth()`, so a wrap-content "Back" / "Undo" / "Clear" /
    "Reveal" / "Previous" sibling measured to the whole row and starved the weighted CTA to **0 px** — onboarding
    **"Continue"** and **"Start learning"** were invisible from step 2 onward, as were placement "Next", exam/quiz
    "Next" and the Sentence Builder "Continue". The face now uses `matchParentSize()` around centered
    wrap-content, so the button sizes to its own label (`17b2ea2`). `static_audit.py` does not model layout;
    only the real Compose test caught it.
  - **Test-harness corrections (`1bb8cc8`):** a second `setContent()` in one test is rejected by Compose (the
    marker test was split into a state-toggled light/dark test plus a tactile-controls test), and the Speaking
    expectation is now derived from the real scenario target: before recognition the first word is only
    *highlighted* (`word_token_0_active`), every other word stays neutral, and no matched/missed tag or score pill
    may appear.
- **v1.3.0 Picture Studio + tactile redesign (`951d263` … `9fe863f`, green run `48076045385`):**
  - **Illustration pipeline & planner:** shallow CI checkouts (`fetch-depth: 1`) broke `git diff-tree`-based upload
    discovery → `recorded_items` in `tools/illustrations/catalog_spec.py`; equal `bird_member` groups blocked valid
    distinct specific-bird distractors (`toucan` + `pigeon`) → `hypernymMemberGroups` allows distinct members while
    still blocking hypernym ↔ member (`bird`/`fish`) pairs; Python simulation over all 205 primaries verified full
    4-option grids (minimum compatible pool 7, `zero`).
  - **M3 / Foundation 1.7 compile contracts (runs `48029994202`, `48030856069`, `48047198659`):** BOM `2024.12.01`
    has no `material.ripple.ripple` or `sheetGesturesEnabled` → removed / `ModalBottomSheet(skipPartiallyExpanded = true)`
    with explicit `rememberModalBottomSheetState` import (guarded by `static_audit.py` `IMPORT_RULES`);
    `ElevatedCard(onClick…)` + non-composable `ListItemDefaults.colors` → `Card` + hoisted colors; Foundation 1.7
    `clickable(interactionSource = …)` requires `indication =` → `indication = null` + audit rule 9.
  - **Robolectric NATIVE + `autoAdvance=false` scroll & click pitfalls (`48034194155`…`48069329069`):** both
    `performScrollToNode` (lazy `picture_category_root`) and `performScrollTo` (regular `picture_result_root` &
    Settings) can park the main thread; replaced with single-shot `performScrollToIndex` + wall-bounded waits and
    `awaitDisplayedWithScroll` (clamped `ScrollBy` on the actual scroll-owner node at/under `rootTag`, touch-swipe
    fallback, step + 12s wall cap). `ChunkyButton` originally placed `testTag` on the spring-offset inner face (zero
    reported bounds off-screen) → sized outer `Box` now owns **both** `testTag` and `clickable(role = Role.Button)`.
    After manual scroll under NATIVE graphics, touch `performClick()` / root `click(offset)` did not deliver clicks
    despite valid in-window bounds + `OnClick` → `clickAtBoundsCenter` verifies `OnClick` + non-zero in-window center
    and invokes `SemanticsActions.OnClick` directly.
  - **Replay race in `PictureQuizViewModel`:** `startNewSession(false)` silently returned while `advancing` / save was
    active; now `finishSession` tracks `saveJob` and replay queues at most one continuation (`replayPending`) behind
    `saveJob.join()` via `launchJob`, so a quick **Play again** tap is never dropped.
  - **Robolectric runtime Maven Central HTTP 429 (`48053361574`, `48054431758`, `48055452462`, `48056666323`,
    `48067677955`):** `setup-gradle` does not cache Robolectric's own `~/.m2` downloads; `SdkPicker` requires **both**
    `14-robolectric-10818077-i7` (test SDK 34) and `15-robolectric-12650502-i7` (`compileSdk = 35`); one shared Gradle
    configuration silently dropped SDK 34 via single-version conflict resolution → split into two configurations,
    preserved raw JUnit bootstrap errors instead of masking them as `test failed`, and added the size-verified
    `actions/cache` offline directory so warm runs perform zero SDK-jar network calls.
  - **Android Lint (`48071261045`, `48073764268`):** 3 `ProduceStateDoesNotAssignValue` errors (including false
    positives on local-then-assign around suspend branches in Compose 1.7's detector) → quiz result reuses
    `rememberIllustrationSnapshot()`, and illustration snapshot/bitmap hooks use keyed
    `remember(mutableStateOf(peek(...)))` + `LaunchedEffect` (also swapping LRU-cached bitmaps synchronously when
    Lazy rows recycle) → **0 lint errors** on `48076045385`. `static_audit.py` rule 10 guards future `produceState`
    blocks locally.
- **v1.2.0 expansion (`e110b00` → `e2e9c70` → `f285f4b`, runs `47935248400` / `47936017773` / `47937132587`):**
  - `e110b00` (`47935248400`) failed `:app:compileDebugKotlin` in 2m39s with three root causes: inside `ProgressRing`'s
    `Canvas`, `size` resolved to `DrawScope.size` (`Size(size.width - strokePx, ...)` → disambiguated with `this.size` +
    named `width`/`height` and non-negative coercion); `LearnHubScreen` used `CefrLevel.entries` without importing
    `CefrLevel` (cascading `==` type error); and `StatsScreen` computed `isMaxRank` from `dash` one line above
    `val dash = s.dashboard` (moved below declaration). Fixed in `e2e9c70`.
  - Pre-CI audit also replaced `refreshJob = launchSafe(...)` with a new `Job`-returning `AcademyViewModel.launchJob`
    while keeping `launchSafe`: `Unit` so existing `vm::refresh` `() -> Unit` references stay valid; removed a shadowed
    `private val container` in `FocusSessionViewModel`; fixed `resumeRemaining` to no-op when all tasks are complete;
    aligned `DashboardSnapshot.todayStat` (`DailyActivityStat`) vs `today` (`LocalDate`), `WeaknessInsight.occurrences` /
    `errorRate`, max-rank `levelNumber >= 100`, and `safeIndex(tasks, requested)` argument order; and added a real
    `allLevels` flag to `SkillsHubViewModel` (previously `null` fell back to the profile level).
  - `e2e9c70` (`47936017773`) passed `assembleDebug` (3m19s) and 57/58 tests; the sole failure was `FocusAndHubsWorkflowTest`
    pre-seeding a synthetic `getOrGeneratePlan(profile, null, emptyList())` 4-task plan, which the first real
    `loadDashboard` then legitimately regenerated (non-`MANUAL`) into 3 tasks for the 20-minute A1 budget
    (`4 + 9 + 5 = 18` min; +5 min skill rotation exceeds `20 + 2`). Guarded completion itself behaved correctly
    (`+1` task, `MANUAL`). `f285f4b` lets the real dashboard generate the plan first, then asserts single-write guarded
    completion, unchanged task IDs, and `MANUAL` stability across Home reloads → **58/58 green**.
- **Start-learning crash & onboarding/shell hardening (`5b78235`…`5a27106`):**
  - Tapping **Start learning** left `OnboardingFlow` and mounted `AcademyAppShell` → `NavHost(startDestination = home)`;
    the first destination ViewModel factory previously read `AcademyViewModelKeys.CONTAINER` from
    `defaultViewModelCreationExtras`. Navigation Compose hosts destinations in `NavBackStackEntry`, which does **not**
    inherit `MainActivity`'s extras → `IllegalStateException("AppContainer missing from CreationExtras")` closed the
    app. All Activity factories and all `containerVm` sites in `AcademyNavHost` now capture `AppContainer` explicitly.
  - `AcademyViewModel.launchSafe` wrapped `runCatching`-style handling around suspending work and could turn
    `CancellationException` into an error/snackbar instead of cancelling cleanly → rethrows `CancellationException`.
  - `AppEntryViewModel` self-heals stale `activeProfileId` via `resolveActive`; `takingPlacement` uses
    `rememberSaveable`; `OnboardingViewModel.finishDirect` / `finishWithPlacement` and `PlacementViewModel.submit` /
    `applyResultToProfile` guard in-flight saves against double taps; `LinearMeter` clamps `NaN`/infinite fractions;
    Room destructive fallback is debug-only.
  - `MainActivity` initially updated `WindowInsetsControllerCompat` bar flags in an unconditional `SideEffect`;
    unconditional writes can re-dispatch window insets on every recomposition → moved to
    `DisposableEffect(effectiveDark, view)` writing only flags whose value differs.
- **Compose/Robolectric test-harness pitfalls fixed during CI verification:**
  - Under `@LooperMode(PAUSED)`, `SystemClock.elapsedRealtime()` / `SystemClock.sleep()` and Compose `waitUntil` use
    virtual time, burning a nominal 30–120s budget while real `Dispatchers.IO` seed import was still running →
    `ComposeRobolectricWait.kt` measures real deadlines with `System.nanoTime()` and yields with `Thread.sleep()`.
  - `waitForIdle()` with `mainClock.autoAdvance = true` while indeterminate progress indicators animate never becomes
    idle; JUnit `@Test(timeout = …)` also moves Robolectric work onto a worker thread → bounded frame stepping with
    `autoAdvance = false` (never swallowing frame exceptions) plus workflow step `timeout-minutes`.
  - Robolectric's default `320×470 px` window leaves lower `LazyColumn` items uncomposed → phone qualifiers
    (`w390dp-h844dp`), `home_root_list` + `performScrollToNode`, `performScrollTo()` for Settings `LazyColumn`
    controls, `top_nav_<route>` tags (avoiding nav-label vs content ambiguity), and wall-clock `awaitCondition` for
    asynchronous DataStore → `AcademyTheme` updates instead of fixed sleeps.
  - Compile checks also caught Material 3's separate `NavigationRailItemColors` vs `NavigationBarItemColors`,
    `Color.luminance` / `SemanticsProperties` import packages, and single-`setContent`-per-rule constraints.
- **Gradle / AGP configuration:**
  - `versionName = libs.versions.versionName.get().toInt()` crashed configuration on `"1.0.0"` → `.get()`.
  - `noCompress` was placed under `packaging.resources` (unresolved in AGP 8.7.3) → moved to `androidResources { noCompress += setOf("mp3", "gz") }`.
  - CI: replaced failing `android-actions/setup-android@v3` download with the runner's preinstalled SDK; upgraded actions to Node-24 majors.
- **Kotlin / Room / Android API compilation:**
  - `@file:OptIn(FlowPreview::class)` placed after `package` in `LexiconViewModels.kt` → moved before `package`.
  - Missing `)` on `EmptyStateCard(...)` in `GamesScreens.kt`.
  - Missing `LevelEntity` & `Skill` imports in `ContentRepository.kt`.
  - `RoomDatabase.JournalMode.WAL` → `RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING`.
  - `PackageManager.FEATURE_AUDIO_MICROPHONE` → `PackageManager.FEATURE_MICROPHONE`.
  - Public `branchingEnvelope()` exposed file-private `BranchingEnvelope` → made `private`.
  - `SeedImporter`: local `inline fun <reified T>` is unsupported in Kotlin 2.1 → member `decodeShardText`; `flatMap { decodeShard(...); tick(it) }` returned `Unit` from `tick` instead of the decoded rows → `.also { tick(name) }` with non-suspend `tick`.
  - `VocabularyRepository`: `?: return@runCatching` widened `Result` to `Any` breaking `it.map` → `if (singleTerm != null)` guard.
  - UI: `InfoPill` positional `Color` landed in `modifier: Modifier` → reordered `(icon, text, tint, modifier)`; `containerVm` needed `inline` + `reified VM` + `noinline create`; `LockOutline` → `Icons.Default.Lock`; `tr(...)` called inside non-composable `onClick`/share callbacks → hoisted (`ui.t(...)` / precomputed `shareBackupTitle`); `SpanStyle(lineHeight = ...)` removed (`lineHeight` belongs to `ParagraphStyle`); `WritingScreens` nullable `onSelect` adapter; `SkillsViewModels` `s.dictationMatches()` → VM `dictationMatches()`; missing `androidx.compose.runtime.setValue` import in `SkillsHubScreen`.
- **Offline packaging & integrity (caught by Robolectric against merged assets):**
  - AAPT asset merging exposed `.json.gz` shards as `.json` **and rewrote/decompressed the bytes**, which broke raw-gzip-only lookup & SHA-256 → added `AssetManager.openSeed(...)` plus **seedVersion 2** `jsonBytes` + `jsonSha256` canonical decoded-JSON verification in `SeedImporter`, `build_all.py`, and `verify_packaged_assets.py`. Integrity is never skipped: untouched gzip matches raw `sha256`; repackaged streams must match decoded `jsonSha256`.
  - `StudyPlan.tasksJson` and `TutorMessage.refsJson` called `SeedCodecs` directly on domain `PlanTask` / `TutorRef` (no serializer at runtime) → added `@Serializable` `PlanTaskDto` (enum stored by stable `name`) & `TutorRefDto` in `data/repository/PersistenceDtos.kt`, keeping `domain/` serialization-free and R8-safe.
- **Data correctness (caught by JVM & Room tests):**
  - `GameEngine.checkSpelling` now normalizes trailing `.!?` / whitespace and rejects blank answers.
  - `SpeakingScenarioEntity.turnAudio` resolves verified `_us.mp3` ↔ `_gb.mp3` twins when shards list only `US` in `audioPathsByAccent`.
  - `BackupManager` MERGE shared one `(profileId, id)` set across all 8 independent SQLite auto-increment tables, so `activities.id = 1` caused `notes.id = 1` to be treated as a duplicate and re-inserted (`id=2,3,...`) on every re-import → per-table `AutoIdSpace`, snapshotted **before** `db.withTransaction` (avoids collecting Room Flows inside a write transaction). `inspectUri` / `importFromUri` share a bounded 64 MB streaming reader; active profile ID clears on empty restore.
  - SRS: explicit `addWordToSrs` / lesson words created `NEW` rows excluded from both `getDueReviews` (`!= 'NEW'`) and `getNewWordsForSrs` (`p.wordId IS NULL`) → added `VocabProgressEntity.srsEnrolled` (`@ColumnInfo(defaultValue = "0")` in pre-release Room v1) so explicit enrollments are immediately due (even above current level) while favorites/notes do not enroll. Named-deck sessions now use deck-scoped SQL `LIMIT` and exclude unrelated global due vocab; `saveCustomCard` enforces deck/card profile ownership and dedups `(deckId, wordId)`; `deleteDeck` checks `getOwnedDeck` and scopes card deletion by `(deckId, profileId)`; `SrsSessionViewModel.rate` uses an `AtomicBoolean` in-flight guard against double-tap double-writes; `reviewCard` schedules `custom_flashcards` first and mirrors dictionary-linked deck study onto `vocab_progress`.
- **Manifest / Lint:** removed optional `android.software.leanback` TV feature declaration (no TV UI / `LEANBACK_LAUNCHER`).

## 2. Executed in the Arena sandbox (offline / allowlisted hosts only)

The sandbox has no `ANDROID_HOME` / `android.jar` / `~/.gradle` and blocks `dl.google.com`, `maven.google.com`,
`repo.maven.apache.org`, `repo1.maven.org`, `services.gradle.org`, `results-receiver.actions.githubusercontent.com`
(Actions log streaming), and `*.blob.core.windows.net` (Actions artifact zip download), so Gradle itself runs in CI above
and APKs/reports are downloaded from the GitHub Actions web UI or an unrestricted network; these checks ran locally in
`/home/user/XLearning`:

### 2.1 Packaged seed + audio + SQLite verification — **PASS**
```bash
PYTHONPATH=tools/content_pipeline tools/.venv/bin/python tools/verify_packaged_assets.py
# [verify] errors=0, warnings=1
# [packaged-assets] PASS shards=25 vocab=14615 questions=1294 mp3=2724 (42.23 MB) amharicLintNotes=323 errors=0
```
- All 25 `.json.gz` shards match `compressedBytes`, raw `sha256`, `jsonBytes`, and `jsonSha256` in `seed/manifest.json` (`seedVersion = 2`).
- Manifest counts match decoded rows: 7 levels, 42 units, 158 lessons (126 CORE + 32 track), 55 grammar topics +
  30 glossary terms, 31 readings, 36 listenings, 21 speakings, 119 pronunciation items, 3,775 phrases, 14,615 vocab
  (`CURATED` 618 / `AHUN` 11,235 / `PENDING` 2,762), 1,294 questions, 62 exams, 40 achievements, 896 translator phrases.
- `verify_seed.verify_all`: enum validity, unique IDs, cross-shard foreign keys, MCQ answer-in-options, Amharic lint,
  and DAO-equivalent SQLite + FTS4 queries.
- Every referenced MP3 (including speaking full-dialogue conventions and US/GB turn twins) exists, is ≥200 bytes,
  has an `ID3` or MPEG frame-sync header, with **0 missing and 0 orphan MP3s**.
- `app/build.gradle.kts` keeps `"mp3"` and `"gz"` in `noCompress`; comment-stripped `AndroidManifest.xml` has no `INTERNET`.
- The single warning groups 323 intentional Amharic lint notes (English target forms quoted inside Amharic teaching
  notes, e.g. `There is/There are`, `trousers, shoes, glasses`). JSON report: `tools/content_pipeline/output/packaged_assets_report.json`.

### 2.2 Pure-JVM domain tests — **PASS locally (55/55) and in CI**

`tools/run_jvm_tests.sh` compiles `core/common`, `domain` (zero `kotlinx.serialization` / Android imports), and
`app/src/test/.../domain/*Test.kt` with standalone `kotlinc` 2.1.10 (npm `kotlin-compiler` tarball cached under
`tools/content_pipeline/cache/tools/kotlinc`) + JDK 17 (`jdk4py` in `tools/.venv`) and runs them through
`tools/jvm_harness`. On the v1.4.0 tree it reports **`[jvm-tests] classes=9 passed=55 failed=0`** (49 earlier + 6
`LearningPathPlannerTest`). The same 55 tests also ran under real Gradle JUnit4 + Truth in
`:app:testDebugUnitTest` on run `48134836382`. `FocusSessionPlannerTest`, `PictureQuizPlannerTest` and
`LearningPathPlannerTest` are registered in `tools/jvm_harness/JvmTestRunner.kt` (`classNames`) and use only
assertions supported by both real Truth 1.4.4 and `MiniTruth`.
Suites: `SpacedRepetitionEngineTest` (7), `AnalyticsEngineTest` (6), `PlacementAndReadabilityTest` (7),
`GameEngineTest` (6), `SearchUtilsTest` (3), `TranslatorWritingTutorTest` (8), `FocusSessionPlannerTest` (6),
`PictureQuizPlannerTest` (6), `LearningPathPlannerTest` (6).

### 2.3 Static cross-check, illustration catalog, packaged assets & resource audits — **PASS (v1.4.0)**
```bash
python3 tools/static_audit.py
# [static_audit] files=132 enums=46 ctors=332 issues=0   (re-run at 1bb8cc8)

python3 tools/illustrations/organize_illustrations.py --verify
# Illustrations OK: 274 uploads = 269 shipped + 5 excluded | A-Z=26 | digits=0,2,4,5,6,7,8,9 | quiz concepts=205 | sense-checked dictionary words=132

python3 -m pip install --quiet --target /tmp/asset_verify_deps espeakng_loader==0.2.4
PYTHONPATH=/tmp/asset_verify_deps:tools/content_pipeline python3 tools/verify_packaged_assets.py
# [packaged-assets] PASS shards=25 vocab=14615 questions=1294 mp3=2724 (42.23 MB) amharicLintNotes=323 errors=0

bash -n tools/ci_run_gradle.sh
```
Also verified locally during v1.3.0: all **132/132** sense-checked `wordId` bindings resolve to packaged vocab rows
and all **58/58** primary items with `hasBundledAudioUs` resolve to packaged US MP3s; all **26** letters ship (X =
24th primary `ill_036_letter_x`, `wordId = null`, anchor `box` #239 `FINAL`); `AndroidManifest.xml` declares no
`INTERNET` permission; `git diff --check` clean; WCAG contrast across all 6 palettes × light/dark including
pastel/on-pastel pairs and all 8 vibrant tones (`≥ 4.5:1`) is enforced by `ThemeDesignSystemTest`;
`gradle/libs.versions.toml` = `versionCode = "5"`, `versionName = "1.4.0"`. AAPT2 + Kotlin + 82/82
JUnit/Robolectric + Android Lint (0 errors) + R8 all passed on
[`48134836382`](https://github.com/surafel5509-del/XLearning/actions/runs/48134836382) (`1bb8cc8`;
any later `docs/VERIFICATION.md`-only commit leaves app/build/CI sources unchanged from that verified tree).

## 3. Still NOT executed (require emulator / device / signing)

- `./gradlew :app:connectedDebugAndroidTest` (`OfflineBundleInstrumentedTest`: no-INTERNET permission check,
  `openFd` + gzip magic on packaged shards & MP3s, on-device in-memory seed import/search/decks).
- Manual device checks: Picture Studio scrolling / 24 MiB bitmap-cache memory behavior on low-RAM API 26–28 devices,
  letter-X & anchor-phrase TTS playback, tactile press springs with Reduce Motion ON vs OFF, and real touch taps
  after scrolling result/settings screens; Focus Session timer/background-resume behavior on physical devices;
  installed offline Android TTS voice playback & unavailable-voice snackbar; system TTS settings
  intent; on-device vs offline-unverified SpeechRecognizer fallback & mic-permission denial; boot/app-update reminder
  rescheduling; SAF export/import & `FileProvider` share sheet on OEM devices; signed release APK / Play App Bundle.
- Committing KSP-generated `app/schemas/1.json` into version control once exported from a local/CI build (currently
  archived in CI artifacts for future Room migration tests).

## 4. Commands on a developer machine

Prerequisites: **JDK 17**, **Android SDK Platform 35** (`ANDROID_HOME` or `local.properties`), `google()` + `mavenCentral()`.
```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:assembleRelease          # unsigned unless signingConfig is supplied
./gradlew :app:connectedDebugAndroidTest
```

## 5. Rebuilding content from upstream sources (optional)

Verified shards + MP3s are committed; rebuilding is not required to build the app. Raw corpora & ONNX voices live in
gitignored `tools/content_pipeline/cache/` (which may be absent on fresh checkouts):
```bash
python3 -m venv tools/.venv && tools/.venv/bin/pip install espeakng_loader==0.2.4 lameenc piper-tts
python3 tools/content_pipeline/fetch_sources.py --with-voices
PYTHONPATH=tools/content_pipeline tools/.venv/bin/python -m build_all --workers 2   # --skip-audio reuses cached MP3s
PYTHONPATH=tools/content_pipeline tools/.venv/bin/python tools/verify_packaged_assets.py
```
`build_all.py` writes both raw gzip `sha256` and canonical decoded `jsonSha256`/`jsonBytes`. Re-fetching upstream
`main` datasets can change upstream rows; always run `verify_packaged_assets.py` and `:app:testDebugUnitTest` afterwards.

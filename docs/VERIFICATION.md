# Build & Verification Guide

This document separates **checks executed on real Gradle + Android SDK 35 (GitHub Actions CI)**,
**checks executed inside the Arena sandbox**, and **checks that still require an emulator/device**.

## 1. Real Gradle + Android SDK verification (GitHub Actions CI)

Workflow: [`.github/workflows/android.yml`](../.github/workflows/android.yml) on `ubuntu-latest` (JDK 17 Temurin,
preinstalled Android SDK + `platforms;android-35` / `build-tools;35.0.0`, `gradle/actions/setup-gradle@v5`).
Each Gradle step runs through `tools/ci_run_gradle.sh`, which retries **only** transient Maven transport errors
(3 attempts, 60s connect / 120s socket timeout) and surfaces Kotlin/KSP, JUnit XML, Android Lint XML, and Gradle
root-cause diagnostics as escaped GitHub check-run annotations.

### Latest: v1.1.0 (versionCode 2) — Start-learning crash fix + professional UI/theme upgrade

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

### 2.2 Pure-JVM domain compile & unit tests — **PASS (37/37)**
```bash
tools/run_jvm_tests.sh
# [jvm-tests] classes=6 passed=37 failed=0 elapsedMs=~300
```
Compiles `core/common`, `domain` (zero `kotlinx.serialization` / Android imports), and `app/src/test/.../domain/*Test.kt`
with standalone Kotlin 2.1.10 (`tools/content_pipeline/cache/tools/kotlinc`, gitignored cache present in the earlier
sandbox session) on JDK 17 (`jdk4py`). Domain sources were unchanged by the v1.1.0 UI/crash work; the same 37 tests
also passed under real Gradle JUnit4 + Truth in run `47897565588` above.
Suites: `SpacedRepetitionEngineTest` (7), `AnalyticsEngineTest` (6), `PlacementAndReadabilityTest` (7),
`GameEngineTest` (6), `SearchUtilsTest` (3), `TranslatorWritingTutorTest` (8).
`tools/jvm_harness/` is a sandbox-only minimal `@Test` + `Truth` runner; CI runs the same sources against real JUnit4 + Truth.

### 2.3 Static cross-check & resource/catalog audits — **PASS**
```bash
python3 tools/static_audit.py
# [static_audit] files=108 enums=35 ctors=300 issues=0   (main + test + androidTest, re-run at 5a27106)
```
Also verified locally: all XML parses (re-checked after v1.1.0 `colors.xml`, day/night/v27 `themes.xml`,
`ic_launcher_foreground.xml` & `ic_splash_logo.xml` edits); `values` / `values-am` strings match 6/6;
all `Icons.Default.*` references (incl. `Apps`, `DarkMode`, `LightMode`, `BrightnessAuto`, `Palette`, etc.) exist in
Material Icons codepoints; every `libs.*` alias resolves in `gradle/libs.versions.toml` (`versionCode="2"`,
`versionName="1.1.0"`); `gradle/wrapper/gradle-wrapper.jar` present (Gradle 8.11.1). AAPT2 + Kotlin + Lint + R8 all
passed on `47897565588`.

## 3. Still NOT executed (require emulator / device / signing)

- `./gradlew :app:connectedDebugAndroidTest` (`OfflineBundleInstrumentedTest`: no-INTERNET permission check,
  `openFd` + gzip magic on packaged shards & MP3s, on-device in-memory seed import/search/decks).
- Manual device checks: installed offline Android TTS voice playback & unavailable-voice snackbar; system TTS settings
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

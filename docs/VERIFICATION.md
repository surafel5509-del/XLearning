# Build & Verification Guide

This document separates **checks executed on real Gradle + Android SDK 35 (GitHub Actions CI)**,
**checks executed inside the Arena sandbox**, and **checks that still require an emulator/device**.

## 1. Real Gradle + Android SDK verification (GitHub Actions CI)

Workflow: [`.github/workflows/android.yml`](../.github/workflows/android.yml) on `ubuntu-latest` (JDK 17 Temurin,
preinstalled Android SDK + `platforms;android-35` / `build-tools;35.0.0`, `gradle/actions/setup-gradle@v5`).
Each Gradle step runs through `tools/ci_run_gradle.sh`, which retries **only** transient Maven transport errors
(3 attempts, 60s connect / 120s socket timeout) and surfaces Kotlin/KSP, JUnit XML, Android Lint XML, and Gradle
root-cause diagnostics as escaped GitHub check-run annotations.

Run [`47858984057`](https://github.com/surafel5509-del/XLearning/actions/runs/47858984057) (`b3e749b`) — **ALL GREEN**
(`static-and-assets` 9s; `gradle-build-test-lint` 11m16s; **0 check-run annotations**):
| Step | Result | Scope |
|---|---|---|
| `static-and-assets` | **PASS (9s)** | `tools/static_audit.py` + `tools/verify_packaged_assets.py` |
| `:app:assembleDebug` | **PASS** | Manifest merger, AAPT2 resources, KSP Room v1 (36 entities + DAOs + schema export `app/schemas/`), Kotlin 2.1.10 + Compose compiler across all `src/main` sources, D8 dexing & APK packaging (`noCompress` MP3/gz) |
| `:app:testDebugUnitTest` | **PASS (45 tests)** | 37 pure-JVM domain tests + 6 `BackupManagerTest` + 2 `PackagedSeedIntegrationTest` (Robolectric SDK 34, in-memory Room, real bundled assets: full seed import/idempotency, counts, FTS search, translator, tutor + `TutorRefDto` chat persistence, study plan `PlanTaskDto` round-trip, SRS enrollment, deck scoping & cross-profile delete guards, speaking twins, placement, games) |
| `:app:lintDebug` | **PASS (0 errors)** | `abortOnError = true`, `warningsAsErrors = false`; non-fatal lint warnings remain reported in `lint-results-debug.*` |
| `:app:assembleRelease` | **PASS** | Unsigned release build with R8 full-mode + `shrinkResources` (includes `kotlinx.serialization` DTO/entity keep rules) |

(Intermediate run [`47856986440`](https://github.com/surafel5509-del/XLearning/actions/runs/47856986440) / `03513b8`
already passed static, `assembleDebug`, all 45 tests, and `lintDebug` in 5m18s before `assembleRelease` was added.)

Artifacts uploaded per run (`apks-schemas-and-reports`, 14-day retention; **106,523,844 bytes** zipped on `47858984057`):
`app-debug.apk`, unsigned `app-release-unsigned.apk`, R8 `missing_rules.txt` (if any), JUnit XML/HTML,
`lint-results-debug.*`, exported `app/schemas/`, and `/tmp/gradle-*.log`.

### Real defects caught & fixed by executable tests/CI (not hypothetical)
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
with standalone Kotlin 2.1.10 (`tools/content_pipeline/cache/tools/kotlinc`) on JDK 17 (`jdk4py`).
Suites: `SpacedRepetitionEngineTest` (7), `AnalyticsEngineTest` (6), `PlacementAndReadabilityTest` (7),
`GameEngineTest` (6), `SearchUtilsTest` (3), `TranslatorWritingTutorTest` (8).
`tools/jvm_harness/` is a sandbox-only minimal `@Test` + `Truth` runner; CI runs the same sources against real JUnit4 + Truth.

### 2.3 Static cross-check & resource/catalog audits — **PASS**
```bash
python3 tools/static_audit.py
# [static_audit] files=103 enums=34 ctors=298 issues=0   (main + test + androidTest)
```
Also verified locally: all XML parses with 0 unresolved `@type/name` refs; `values` / `values-am` strings match 6/6;
all 132 `Icons.Default.*` references exist in Material Icons/Symbols codepoints; every `libs.*` alias resolves in
`gradle/libs.versions.toml`; `gradle/wrapper/gradle-wrapper.jar` present (Gradle 8.11.1).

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

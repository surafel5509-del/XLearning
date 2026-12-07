# Build & Verification Guide

This document separates **checks executed in the Arena sandbox** from **checks that require an Android SDK + Gradle
dependency downloads**. No Gradle task is claimed as passing unless it actually ran.

## 1. Executed in this sandbox (offline / allowlisted hosts only)

### 1.1 Packaged seed + audio + SQLite verification — **PASS**
```bash
PYTHONPATH=tools/content_pipeline tools/.venv/bin/python tools/verify_packaged_assets.py
```
Result on the shipped `app/src/main/assets/` bundle:
```
[verify] errors=0, warnings=1
[packaged-assets] PASS shards=25 vocab=14615 questions=1294 mp3=2724 (42.23 MB) amharicLintNotes=323 errors=0
```
What it checks:
- All 25 `.json.gz` shards match `compressedBytes` and **SHA-256** in `seed/manifest.json`.
- Manifest counts match decoded rows: 7 levels, 42 units, 158 lessons (126 CORE + 32 track), 55 grammar topics +
  30 glossary terms, 31 readings, 36 listenings, 21 speakings, 119 pronunciation items, 3,775 phrases, 14,615 vocab
  (`CURATED` 618 / `AHUN` 11,235 / `PENDING` 2,762), 1,294 questions, 62 exams, 40 achievements, 896 translator phrases.
- `verify_seed.verify_all`: enum validity, unique IDs, cross-shard foreign keys (lesson→grammar/vocab/questions,
  exam→questions, unit→lessons), MCQ answer-in-options, Amharic lint, and DAO-equivalent SQLite + FTS4 queries.
- Every referenced audio path (including `SpeakingScenarioDto` full-dialogue conventions and US/GB turn twins) exists
  under `assets/audio/`, is ≥200 bytes, has an `ID3` or MPEG frame-sync header, with **0 missing and 0 orphan MP3s**.
- `app/build.gradle.kts` keeps `"mp3"` and `"gz"` in `noCompress`; `AndroidManifest.xml` (comments stripped) has no
  `android.permission.INTERNET`.
- The single warning groups 323 intentional Amharic lint notes (English target forms quoted inside Amharic teaching
  notes, e.g. `There is/There are`, `trousers, shoes, glasses`). Full JSON: `tools/content_pipeline/output/packaged_assets_report.json`.

### 1.2 Pure-JVM domain compile & unit tests — **PASS (37/37)**
```bash
tools/run_jvm_tests.sh
```
Compiles `core/common`, `domain`, and `app/src/test/.../domain/*Test.kt` with standalone **Kotlin 2.1.10** (restored
from the `kotlin-compiler@2.1.10` npm tarball into gitignored `tools/content_pipeline/cache/tools/`) on JDK 17
(`jdk4py`), then runs:
```
[jvm-tests] classes=6 passed=37 failed=0 elapsedMs=285
```
Suites: `SpacedRepetitionEngineTest` (7), `AnalyticsEngineTest` (6), `PlacementAndReadabilityTest` (7),
`GameEngineTest` (6), `SearchUtilsTest` (3), `TranslatorWritingTutorTest` (8).

**Scope note:** `tools/jvm_harness/` supplies a minimal `@Test` + `Truth` surface because Maven Central is blocked
here. The same test sources use standard JUnit4 + Truth imports and run unchanged under Gradle's real
`junit:junit:4.13.2` and `com.google.truth:truth:1.4.4`.

Running these tests caught and fixed two real issues:
- `GameEngine.checkSpelling` now uses `normalizeAnswer` (trailing `.!?` and whitespace no longer fail correct words;
  blank answers never match).
- `SpeakingScenarioEntity.turnAudio` now resolves bundled US/GB twin clips when a shard lists only `US` in
  `audioPathsByAccent` (found by the packaged-asset orphan audit).

### 1.3 Static cross-check & resource/XML audit — **PASS**
```bash
python3 tools/static_audit.py
# [static_audit] files=89 enums=34 ctors=296 issues=0
```
Checks internal imports, enum constants, constructor & project-function named arguments, common Compose imports,
`ExperimentalLayoutApi` opt-ins, and stale identifiers. Also verified:
- All XML files (`AndroidManifest.xml` + `res/**`) parse; all `@style/@color/@drawable/@mipmap/@string/@xml`
  references resolve; `values` and `values-am` define the same 6 strings.
- All 132 `Icons.Default.*` references exist in Material Icons / Material Symbols codepoints.
- `gradle/wrapper/gradle-wrapper.jar` is present (Gradle `8.11.1`, compatible with AGP `8.7.3`).

## 2. NOT executed in this sandbox (blocked environment)

The following **have not run here**:
- `./gradlew :app:compileDebugKotlin` / `:app:assembleDebug` / `:app:assembleRelease`
- `./gradlew :app:testDebugUnitTest` (includes Robolectric `BackupManagerTest` & `PackagedSeedIntegrationTest`)
- `./gradlew :app:lintDebug`
- `./gradlew :app:connectedDebugAndroidTest` (`OfflineBundleInstrumentedTest`)

**Why:** the sandbox has no Android SDK (`ANDROID_HOME` unset, no `android.jar`), no `~/.gradle` cache, and outbound
TLS to `dl.google.com`, `maven.google.com`, `repo.maven.apache.org`, `repo1.maven.org`, `services.gradle.org`, and
`release-assets.githubusercontent.com` is blocked. Compose, Room/KSP, Android resources/AAPT2, R8, and Robolectric
therefore could not be compiler-verified here; treat the Android/UI/data-layer code as statically audited but pending
first Gradle build. A GitHub Actions workflow (`.github/workflows/android.yml`) runs the real Gradle build, unit tests,
and lint on push/PR.

## 3. Full build & test on a developer machine or CI

Prerequisites: **JDK 17**, **Android SDK Platform 35** + Build-Tools (via Android Studio Ladybug+ or `cmdline-tools`),
and access to `google()` + `mavenCentral()`.

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=$HOME/Android/Sdk   # or set sdk.dir in local.properties (gitignored)

# Compile + package debug APK (app/build/outputs/apk/debug/app-debug.apk)
./gradlew :app:assembleDebug

# Pure-JVM + Robolectric/Room unit tests (first Robolectric run downloads android-all jars from Maven Central)
./gradlew :app:testDebugUnitTest

# Android Lint + Room schema export check
./gradlew :app:lintDebug

# Release build (unsigned unless signingConfig is supplied; R8 full-mode + resource shrinking)
./gradlew :app:assembleRelease

# Emulator / device checks (API 26+; verifies no INTERNET permission, openFd packaging, end-to-end seed import)
./gradlew :app:connectedDebugAndroidTest
```

### First-build checklist when Gradle runs
1. Fix any Compose Material3 / Kotlin compiler diagnostics surfaced by `:app:compileDebugKotlin` and KSP Room schema
   validation (`app/schemas/1.json`).
2. Confirm `:app:testDebugUnitTest` passes both Robolectric suites (`BackupManagerTest`,
   `PackagedSeedIntegrationTest` — the latter imports all 14,615 words into in-memory Room).
3. Inspect `:app:lintDebug` (`app/build/reports/lint-results-debug.html`), especially `VectorPath`, `UnusedResources`,
   `NotificationPermission`, `ScheduleExactAlarm`, and release R8 serializer rules.
4. On a device without Google Play Services / offline TTS voices, verify the TTS fallback snackbar and Settings →
   system TTS settings link; verify microphone permission denial leaves self-recording/comparison usable.

## 4. Rebuilding content from upstream sources (optional)

The verified seed shards and MP3s are already committed under `app/src/main/assets/`; rebuilding is **not** required to
build the app. To regenerate:
```bash
python3 tools/content_pipeline/fetch_sources.py --with-voices   # uses github.com / codeload.github.com + gh api
PYTHONPATH=tools/content_pipeline tools/.venv/bin/python -m build_all --workers 2   # add --skip-audio to reuse MP3 cache
PYTHONPATH=tools/content_pipeline tools/.venv/bin/python tools/verify_packaged_assets.py
```
Raw corpora, ONNX voices, MP3 caches, and reports live in gitignored `tools/content_pipeline/cache/` and `output/`.
Whenever shard contents change, `manifest.json` digests and `seedVersion` should be updated together so existing
installs re-import content cleanly without touching learner profiles.

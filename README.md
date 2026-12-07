# English Master Academy

**100% offline English learning Android app for Ethiopian learners — Pre-A1 → C2, with Amharic support.**

Native Kotlin + Jetpack Compose (Material 3), Room + FTS4, DataStore, `AlarmManager` reminders, and a reproducible
Python content + Piper TTS audio pipeline. The app **does not declare `android.permission.INTERNET`**: lessons,
dictionary, grammar, skills, exams, games, SRS, translator, MASTER Tutor, analytics, and backups all work on-device.

Current version: **`1.1.0` (`versionCode = 2`)** — Start-learning crash fix + professional design-system upgrade.

## Shipped offline bundle (`offline-seed-piper-audio-build-1256ffcf`)

| Area | Bundled content |
|---|---|
| Dictionary | **14,615** CEFR-tagged headwords, POS, US/GB IPA, definitions, examples, synonyms/antonyms; Amharic provenance: **618 `CURATED`**, **11,235 `AHUN`**, **2,762 `PENDING`** (English-only until reviewed) |
| Phrases & idioms | **3,775** phrasal verbs, idioms, proverbs, everyday expressions, collocations & confused-word pairs with source labels |
| Grammar | **55** CEFR grammar topics + **30** EN/AM glossary terms, formulae, Amharic transfer notes & common mistakes |
| Curriculum | **7 levels**, **42 units**, **126 CORE lessons** + **32 career-track lessons** (Business, Academic, University, Interview) |
| Questions & exams | **1,294** questions; **62 exams** (unit tests, level finals, grammar exams, multi-level placement, IELTS-style / TOEFL-style / university / interview packs with non-official disclaimers) |
| Reading | **31** passages (22 original CC-BY-4.0 + 9 attributed US public-domain passages) with WPM, FK readability & comprehension |
| Listening | **36** scripted tracks (conversations, stories, news, announcements, lectures), transcripts, speed control, A-B loop, glossary & dictation |
| Speaking | **21** scenarios with US/GB full-dialogue & per-turn audio + branching role-play (`BEST`/`ACCEPTABLE`/`POOR` choices) and honest recognizer/self-recording modes |
| Pronunciation | **119** items (alphabet, phonemes, minimal pairs, word/sentence stress, intonation) with US/GB clips |
| Bundled audio | **2,724 Piper MP3s (42.23 MB)** — 908 headwords + listening, speaking & pronunciation; `AssetManager.openFd`-compatible (`noCompress`) |
| Translator pack | **896** exact EN↔AM phrase pairs + inflection-aware dictionary glossing |

## Features

- **Professional design system (v1.1.0):** four curated palettes — **Royal Indigo**, **Emerald Scholar**, **Ocean
  Blue**, and **Terracotta** — each in Light/Dark/System modes, plus optional **Android 12+ dynamic color**; WCAG-AA
  checked schemes, hero gradients & CEFR badge contrast; scaled Material 3 typography; consistent cards, icon badges,
  chips, empty/error states, bottom action bars, refined quiz options/results, 4-step onboarding with live seed-import
  progress, a daily-focus Home hero, and edge-to-edge status/navigation bar icon contrast. Palette & dynamic-color
  choices back up and restore cleanly (including older v1 backups).
- **Adaptive UI:** `NavigationBar` on phones, `NavigationRail` on medium/expanded windows; adjustable text scale
  (0.85–1.4×), English or Amharic UI chrome, and `BILINGUAL` / `ENGLISH_ONLY` learning modes.
- **Onboarding & placement:** multi-profile setup, goals, interests, accent, and prerequisite-gated CEFR placement.
- **Home & daily planner:** deterministic Word of the Day, daily challenge, XP rank, streak (`streakAtRisk`), due SRS
  count, next lesson, weakness insights, and a budget-aware daily study plan whose task completions survive regeneration.
- **Skills studio:** Reading (WPM + vocab), Listening (0.5–1.5× speed, seek, ±10s, A-B loop, dictation), Speaking
  (role-play + recognizer word-match when available, self-recording otherwise), Writing (weighted 0–100 rubric,
  non-overlapping corrections, saved drafts/notebook).
- **Practice & 13 games:** custom/daily/weakness quizzes, timed exam runner with palette/flags/review; Word Matching,
  Memory Cards, Scramble, Spelling, Word Puzzle, Sentence Building, Crossword, Listening Challenge, Grammar Battle,
  Speed Quiz, Missing Word, Daily Challenge, and Local Rival (transparently disclosed probability simulation).
- **Study system:** SM-2-derived SRS with interval previews, custom decks & cards, mistakes notebook (auto-resolve on
  correct retry, reopen, weakness quiz), personal word notes, favorites, pinned notes, bookmarks, and global FTS search.
- **Offline assistants:** EN↔AM `LocalPhraseTranslator` (exact phrase bank + labeled word-by-word gloss, never claiming
  neural MT) and rule-based `MasterTutorEngine` grounded in the bundled knowledge base with deep-link `TutorRef`s.
- **Stats, achievements & settings:** 7/30/90-day activity charts, skill accuracy, monthly totals, 40 achievements,
  multi-profile manager, `AlarmManager` study reminders (deep-linking into the daily challenge), TTS test/settings.
- **User-owned backup:** SHA-256-verified JSON export/import via SAF & `FileProvider` share, streaming 64 MB guard,
  orphan filtering, **idempotent same-profile MERGE** + cross-profile auto-ID collision remap, and pre-`REPLACE_ALL`
  rolling safety snapshots.

## Quick start (Android Studio / Gradle)

Prerequisites: **JDK 17**, **Android SDK 35** (`ANDROID_HOME` or `local.properties`), internet access for first Gradle
dependency resolution (`google()` + `mavenCentral()`).

```bash
./gradlew :app:assembleDebug                 # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest             # 51 tests: domain + Robolectric backup/seed/Compose navigation/theme
./gradlew :app:lintDebug
./gradlew :app:assembleRelease               # unsigned R8 + shrinkResources APK (sign with your release keystore)
./gradlew :app:connectedDebugAndroidTest     # emulator/device: offline manifest, openFd packaging, end-to-end import
```

Or open the repository root in **Android Studio Ladybug or newer** and run `app` (min SDK 26 / Android 8.0+).

> **Build & test status (`1.1.0`, `versionCode = 2`):** the Arena authoring sandbox has no Android SDK and blocks
> Google/Maven downloads, so all SDK-dependent verification runs on [GitHub Actions](.github/workflows/android.yml).
> Run [`47897565588`](https://github.com/surafel5509-del/XLearning/actions/runs/47897565588) (`5a27106`) is **ALL GREEN**
> with **0 check-run annotations**: static/asset verification (14s), `:app:assembleDebug` (4m51s),
> `:app:testDebugUnitTest` (**51/51 tests in 1m30s**: 37 pure-JVM domain + 6 `BackupManagerTest` + 2 full-seed
> `PackagedSeedIntegrationTest` + 1 real-`MainActivity` cold-import → onboarding → double-tap **Start learning** →
> Home & all top tabs test + 2 all-routes / wide-`NavigationRail` smoke tests + 3 palette/contrast/live-Settings theme
> tests), `:app:lintDebug` (`abortOnError = true`, **0 errors**, 2m19s), and `:app:assembleRelease` (R8 + resource
> shrinking, 3m53s). `:app:connectedDebugAndroidTest` still requires an emulator or physical device. Full evidence,
> issues fixed along the way, and reproduction commands: [docs/VERIFICATION.md](docs/VERIFICATION.md).

### Install the verified CI APK

1. Open [Actions run `47897565588`](https://github.com/surafel5509-del/XLearning/actions/runs/47897565588) →
   **Artifacts** → download **`apks-schemas-and-reports`** (106,629,537 bytes zipped, 14-day retention) and unzip it.
2. Install **`app-debug.apk`** (already debug-signed): copy it to your Android 8.0+ phone and tap it (allow install
   from your file manager/browser when prompted), or run `adb install -r app-debug.apk`.
   `versionCode = 2` upgrades an earlier `1.0.0-debug` install in place. If you previously installed a release-signed
   build (without `.debug` in its application ID), Android requires uninstalling that build before installing the
   debug APK (or signing `app-release-unsigned.apk` with the same release key instead).

## Offline checks (no Android SDK required)

```bash
# 1. Verify all 25 shard SHA-256 digests, FK/SQLite/FTS integrity & all 2,724 MP3s
python3 -m venv tools/.venv && tools/.venv/bin/pip install espeakng_loader==0.2.4
PYTHONPATH=tools/content_pipeline tools/.venv/bin/python tools/verify_packaged_assets.py

# 2. Static Kotlin cross-check (imports, enums, named args, Compose import/opt-in guards)
python3 tools/static_audit.py

# 3. Compile core/common + domain and execute 37 pure-JVM tests (requires kotlinc + JDK 17;
#    set KOTLINC_HOME/KOTLIN_LIB_DIR or use the cached tools/content_pipeline/cache/tools/kotlinc)
tools/run_jvm_tests.sh
```

## Honest capability boundaries

- **Amharic coverage:** `PENDING` headwords deliberately show English rather than machine-hallucinated Amharic.
- **Translator:** exact-phrase match or labeled word-by-word gloss; Amharic SOV word order requires learner review.
- **Writing & Tutor:** transparent rule-based engines, not generative AI or a human examiner; out-of-scope requests
  (news, web search, image generation, cloud AI) are explicitly declined with study-relevant alternatives.
- **Speech:** Android's on-device recognizer availability varies by device/locale; when unverified offline, the app
  offers self-recording comparison and never invents a phoneme/pronunciation score.
- **Audio:** beyond the 908 bundled headword clips, headword playback uses an installed Android offline English TTS
  voice and tells the user when none is available.
- **Exams:** IELTS-style / TOEFL-style packs are unofficial practice and do not predict official scores.

## Repository layout

- `app/` — Android app (`core/`, `domain/`, `data/`, `di/`, `ui/`, `src/test/`, `src/androidTest/`, bundled `assets/`).
- `tools/content_pipeline/` — `fetch_sources.py`, `build_all.py`, `vocab_builder.py`, `audio_builder.py`,
  `verify_seed.py`, and curated bilingual/exam/curriculum modules (`curated/`).
- `tools/verify_packaged_assets.py`, `tools/static_audit.py`, `tools/run_jvm_tests.sh`, `tools/jvm_harness/` —
  SDK-independent verification tools.
- `docs/ARCHITECTURE.md` — layers, offline import, DI/lifecycle, audio fallback, engines, backup, reminders.
- `docs/VERIFICATION.md` — executed evidence, sandbox limits, full build/test & content-rebuild commands.
- `docs/THIRD_PARTY_LICENSES.md` — dataset/voice provenance, required CC BY / CC BY-SA / CEFR-J / LexiCore / MAGPIE
  attributions, Princeton WordNet notice, library licenses, and voice-model redistribution note.

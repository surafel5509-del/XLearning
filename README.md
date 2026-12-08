# English Master Academy

**100% offline English learning Android app for Ethiopian learners — Pre-A1 → C2, with Amharic support.**

Native Kotlin + Jetpack Compose (Material 3), Room + FTS4, DataStore, `AlarmManager` reminders, and a reproducible
Python content + Piper TTS audio pipeline. The app **does not declare `android.permission.INTERNET`**: lessons,
dictionary, grammar, skills, exams, games, SRS, translator, MASTER Tutor, analytics, and backups all work on-device.

Current version: **`1.4.0` (`versionCode = 5`)** — **vibrant learning path & duotone UI**: winding character-led Learn path with XP/streak popovers, marker-highlighted headlines, bold duotone icons and colourful chunky CTAs app-wide, honest word-level Speaking/Pronunciation feedback, and upgraded Quiz / Games / Home / Practice / Skills / Onboarding / Placement flows — on top of the v1.3.0 Picture Studio (274 audited uploads, 269 shipped), tactile press-depth controls, Reduce motion and WCAG-checked palettes.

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
| Picture Studio art | **274 audited uploads → 269 shipped / 5 excluded** across `abcd` (40), `animals` (68), `characters` (27), `fruits` (21), `numbers` (10), `objects` (70), `tools` (18), `vegetables` (15); **205** unambiguous quiz concepts & **132** sense-checked `wordId` bindings ([inventory](docs/illustrations/README.md)) |

## Features

- **Vibrant learning path & duotone UI (v1.4.0):** the Learn level map is a **winding, character-led path**
  (`LearningPathPlanner`: bounded sway, 3/2/1-star stops from real best scores, a chest every two lessons and a
  unit-exam trophy) with a live XP / streak / daily-goal strip and a **Start** popover per stop. API-26-safe
  **marker headlines**, bold duotone icons (`AcademyBoldIcons`) and colourful chunky CTAs
  (`ColorfulChunkyButton` / `OutlineChunkyButton`) in eight WCAG-verified tones replace flat buttons app-wide.
  Speaking & Pronunciation show **word-level match feedback** (`WordMatchPlanner`) only after a real recognizer
  run and never invent an acoustic score. Quiz, Games (13 toned modes, 3D match tiles, large memory board),
  Home, Practice, Skills, Onboarding (4 pastel steps) and Placement were upgraded in the same pass while keeping
  every test hook, EN/AM strings, six palettes, dark mode and Reduce Motion.
- **Picture Studio (v1.3.0, `Routes.PICTURES`):** every uploaded illustration organized in deterministic recorded order
  with zero-padded `globalOrder` filenames and a verified offline `manifest.json`. Explore all 8 folders with listen +
  detail sheets and sense-checked dictionary deep links, or play **8-round 2×2 quizzes** rotating **Name → Picture**,
  **Sound → Picture**, and **Picture → Name**. Distractors always come from the same category and never pair duplicate
  concepts/`wordId`s, `bird`/`fish` hypernyms with members, or lookalike beginner sets; `characters` stay coaches/rewards,
  never lookalike people options. A–Z primaries use one consistent set (**X is taught in final position: “X is the last
  sound in box”**); verified standalone digits are **0, 2, 4–9** (1 & 3 shown honestly on the real 1–2–3 podium).
  Rifle, radiation sign, Shutterstock-watermarked JPGs, and unicorn are kept out of shipped UI/MCQ; wrong-first-sense or
  absent headwords keep `wordId = null` with curated EN/AM + offline TTS and **never** guess SRS rows. Completed rounds
  persist real `PICTURE_QUIZ` activity, bounded XP (max 24 for 8/8), achievements, and missed-picture review.
- **Child-friendly, CEFR-serious Material 3 system (v1.3.0):** vibrant **Academy Blue** primary (`ROYAL_INDIGO`) alongside
  **Emerald Scholar**, **Ocean Blue**, **Terracotta**, **Violet Nova**, and **Crimson Rose**, each in Light/Dark/System
  plus optional **Android 12+ dynamic color**. Tactile `ChunkyButton` / sunny-yellow CTAs with ~4dp press depth,
  10/14/18/24/30dp shapes, ExtraBold display/headline type, finite `AcademyAnimatedProgress` meters, `CharacterCoachCard`
  mascot tips, green success / red try-again choice & feedback surfaces, non-dismissible Continue sheets, clear
  listen/record/stop/audio-transport states, tappable highlighted reading vocabulary, and single-pass 850ms bounded
  celebrations (no infinite animations). Every palette passes WCAG-AA checks including sunny (`#451A03` ink, never
  white), success/danger, warning/info, CEFR badges, and five light/dark pastel + `onPastel*` pairs. **Reduce motion &
  celebrations** (`Settings`) snaps press/progress motion and skips sparkle bursts; palette, dynamic-color & reduce-motion
  preferences back up and restore cleanly (older backups default `reduceMotion = false`).
- **Adaptive UI:** filled/outlined state-aware icons in the phone `NavigationBar` and medium/expanded `NavigationRail`;
  adjustable text scale (0.85–1.4×), English or Amharic UI chrome, and `BILINGUAL` / `ENGLISH_ONLY` learning modes.
- **Onboarding & placement:** multi-profile setup, goals, interests, accent, and prerequisite-gated CEFR placement.
- **Home command center:** streak-at-risk / goal-reached banners (same ≥10 XP rule as `StreakCalculator`), rank +
  daily-goal ring hero, one-tap **Focus Session**, clickable SRS/mastery/lesson metrics, this-week XP & activity strip,
  **Continue learning** with level ring, Picture Studio feature card & coach tip, 6-pastel Quick launch grid, Word of the Day with art + audio, interactive adaptive
  plan, and prioritized mistake-repair cards.
- **Guided Focus Sessions (`Routes.FOCUS`):** step-by-step runner over today's real `StudyPlan` from Home, More, or
  Stats — segmented step progress, 1s focus timer with pause/resume, bilingual per-task coaching hints, **Open activity**
  deep links for all 9 `PlanTaskType`s, skip, reorderable selection & check-off queue with undo, `ON_RESUME` refresh
  after returning from an activity, and an end-of-session summary. In-flight guards prevent double-tap double-writes,
  never toggle already-completed tasks off, and keep `MANUAL` plans stable across dashboard reloads (plan check-offs
  organize study; XP is earned honestly by completing activities).
- **Learn hub:** overall core-progress hero + **Resume lesson**, connected **Pre-A1 → C2 journey stepper** with current
  and goal levels, per-level progress rings & outcomes, per-track Business/Academic/University/Interview completion
  meters, and Dictionary / Grammar / Pronunciation / Exams reference tiles.
- **Skills studio:** level-scoped or **All levels** studio overview, live per-skill accuracy from Room `SkillAccuracyStat`,
  and direct **Up next → Resume** into the first unfinished Reading passage, Listening track, or Speaking scenario;
  Reading (WPM + vocab), Listening (0.5–1.5× speed, seek, ±10s, A-B loop, dictation), Speaking (role-play + recognizer
  word-match when available, self-recording otherwise), Writing (weighted 0–100 rubric, saved drafts/notebook),
  Pronunciation Lab, and a grouped 6-category Natural English Bank (3,775 expressions).
- **Practice & assessment center:** Daily Challenge hero with today-XP / due-SRS / open-mistake pills, **Exam readiness**
  ring (best score, pass rate, passed/total exams) + recommended next exam deep link, side-by-side SRS & mistake-repair
  cards, Custom Quiz / Exam Library / Placement rows, and quick-launch game tiles; timed exam runner with palette/flags/review;
  **13 games:** Word Matching,
  Memory Cards, Scramble, Spelling, Word Puzzle, Sentence Building, Crossword, Listening Challenge, Grammar Battle,
  Speed Quiz, Missing Word, Daily Challenge, and Local Rival (transparently disclosed probability simulation).
- **Study system:** SM-2-derived SRS with interval previews, custom decks & cards, mistakes notebook (auto-resolve on
  correct retry, reopen, weakness quiz), personal word notes, favorites, pinned notes, bookmarks, and global FTS search.
- **Offline assistants:** EN↔AM `LocalPhraseTranslator` (exact phrase bank + labeled word-by-word gloss, never claiming
  neural MT) and rule-based `MasterTutorEngine` grounded in the bundled knowledge base with deep-link `TutorRef`s.
- **Progress analytics, Badge Hall & settings:** learner-rank hero, weekly snapshot, **7 / 14 / 30 / 90-day** XP
  trends with range totals & goal-line chart, monthly totals + game record, 9-skill mastery meters, top focus areas,
  exam record, adaptive plan with Focus launch & double-tap-guarded regenerate/toggles, and a **Badge Hall** for all
  40 achievements with Bronze / Silver / Gold / Platinum tier tallies, bonus XP claimed, and All / Earned / In-progress /
  category filters; multi-profile manager, `AlarmManager` study reminders, TTS test/settings.
- **User-owned backup:** SHA-256-verified JSON export/import via SAF & `FileProvider` share, streaming 64 MB guard,
  orphan filtering, **idempotent same-profile MERGE** + cross-profile auto-ID collision remap, and pre-`REPLACE_ALL`
  rolling safety snapshots.

## Quick start (Android Studio / Gradle)

Prerequisites: **JDK 17**, **Android SDK 35** (`ANDROID_HOME` or `local.properties`), internet access for first Gradle
dependency resolution (`google()` + `mavenCentral()`).

```bash
./gradlew :app:assembleDebug                 # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest             # v1.4.0 adds LearningPathPlannerTest, VibrantWorkflowTest & vibrant tone/theme tests
./gradlew :app:lintDebug
./gradlew :app:assembleRelease               # unsigned R8 + shrinkResources APK (sign with your release keystore)
./gradlew :app:connectedDebugAndroidTest     # emulator/device: offline manifest, openFd packaging, end-to-end import
```

Or open the repository root in **Android Studio Ladybug or newer** and run `app` (min SDK 26 / Android 8.0+).

> **Build & test status (`1.4.0`, `versionCode = 5`):** the Arena authoring sandbox has no Android SDK and blocks
> Google/Maven downloads, so all SDK-dependent verification runs on [GitHub Actions](.github/workflows/android.yml).
> Run [`48134836382`](https://github.com/surafel5509-del/XLearning/actions/runs/48134836382) (`1bb8cc8`) is **ALL GREEN**
> with **0 error annotations**: static/asset verification, offline-cached Robolectric SDK staging +
> `:app:assembleDebug`, `:app:testDebugUnitTest` (**82/82 tests**: 55 pure-JVM domain incl. 6 new
> `LearningPathPlannerTest`; 27 Robolectric incl. 4 new `VibrantWorkflowTest`, the 6-palette × light/dark × 8-tone
> WCAG sweep, live Settings/Reduce Motion theme tests, the real-`MainActivity` cold-import → onboarding → double-tap
> **Start learning** test, all-routes smoke tests, and the Picture Studio / Focus workflow tests), `:app:lintDebug`
> (`abortOnError = true`, **0 errors**), and `:app:assembleRelease` (R8 + resource shrinking). The pure-JVM subset
> also passes locally through `tools/run_jvm_tests.sh` (**55/55**, standalone `kotlinc` 2.1.10 + JDK 17).
> `:app:connectedDebugAndroidTest` still requires an emulator or physical device. Full evidence, issues fixed along the
> way, and reproduction commands: [docs/VERIFICATION.md](docs/VERIFICATION.md). (Earlier green runs: v1.3.0
> [`48076045385`](https://github.com/surafel5509-del/XLearning/actions/runs/48076045385), v1.2.0
> [`47937132587`](https://github.com/surafel5509-del/XLearning/actions/runs/47937132587), v1.1.0
> [`47897565588`](https://github.com/surafel5509-del/XLearning/actions/runs/47897565588).)

### Install the verified CI APK

1. Open [Actions run `48134836382`](https://github.com/surafel5509-del/XLearning/actions/runs/48134836382) →
   **Artifacts** → download **`apks-schemas-and-reports`** (156,248,945 bytes zipped, 14-day retention, expires
   `2026-12-22T19:00:46Z`; the authoring sandbox cannot download artifacts, so check the size and run `sha256sum`
   after downloading) and unzip it (or run `gh run download 48134836382 -n apks-schemas-and-reports`).
2. Install **`app-debug.apk`** (already debug-signed): copy it to your Android 8.0+ phone and tap it (allow install
   from your file manager/browser when prompted), or run `adb install -r app-debug.apk`.
   `versionCode = 5` upgrades an earlier `1.3.0-debug (4)`, `1.2.0-debug (3)`, `1.1.0-debug (2)` or `1.0.0-debug (1)` install in place
   without touching Room data. If you previously installed a release-signed build (without `.debug` in its application
   ID), Android requires uninstalling that build before installing the debug APK (or signing
   `app-release-unsigned.apk` with the same release key instead).

## Offline checks (no Android SDK required)

```bash
# 1. Verify all 25 shard SHA-256 digests, FK/SQLite/FTS integrity, all 2,724 MP3s & the 274-upload illustration manifest
python3 -m venv tools/.venv && tools/.venv/bin/pip install espeakng_loader==0.2.4
PYTHONPATH=tools/content_pipeline tools/.venv/bin/python tools/verify_packaged_assets.py
python3 tools/illustrations/organize_illustrations.py --verify   # stdlib-only illustration audit

# 2. Static Kotlin cross-check (imports, enums, named args, Compose opt-in, LazyDSL composable reads)
python3 tools/static_audit.py

# 3. Compile core/common + domain and execute pure-JVM tests incl. LearningPathPlannerTest (requires kotlinc + JDK 17;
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
- `tools/illustrations/` — `catalog_spec.py` + `organize_illustrations.py` (`--apply` / `--rebuild` / `--verify`)
  for the 274-upload inventory; `docs/illustrations/` — generated provenance README + 5 excluded files.
- `tools/verify_packaged_assets.py`, `tools/static_audit.py`, `tools/run_jvm_tests.sh`, `tools/jvm_harness/` —
  SDK-independent verification tools.
- `docs/ARCHITECTURE.md` — layers, offline import, DI/lifecycle, audio fallback, engines, backup, reminders.
- `docs/VERIFICATION.md` — executed evidence, sandbox limits, full build/test & content-rebuild commands.
- `docs/THIRD_PARTY_LICENSES.md` — dataset/voice provenance, required CC BY / CC BY-SA / CEFR-J / LexiCore / MAGPIE
  attributions, Princeton WordNet notice, library licenses, and voice-model redistribution note.

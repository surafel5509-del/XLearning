# Architecture — English Master Academy

Single-module native Android app (`:app`, package `com.englishmaster.academy`) built around **offline-first,
profile-scoped local state**, deterministic domain engines, and zero runtime network access.

## 1. Layer map

```
app/src/main/java/com/englishmaster/academy/
├── EnglishMasterApp.kt          Application: creates AppContainer, reminder channel, DataStore→Alarm sync
├── MainActivity.kt              Splash gate, explicit-container factories, system-bar sync, onboarding gate, deep-link
├── di/AppContainer.kt           Manual dependency graph (no Hilt/reflection); injectable Clock/Dispatchers/DB
├── core/
│   ├── common/                  CefrLevel, Skill, enums, AppResult, ClockProvider, DispatcherProvider
│   ├── database/                AcademyDatabase (Room v1, WAL, 36 entities: 18 content/seed incl. FTS4 + 18 learner), DAOs, entities, FTS4 tables
│   ├── datastore/               PreferencesManager (DataStore: mode, palette, dynamic color, UI lang, learning mode, accent, reminders)
│   ├── audio/                   AudioPlaybackController, TtsManager, SpeechPracticeManager, AcademySpeaker
│   ├── backup/                  BackupManager (canonical JSON + SHA-256, MERGE id remap, REPLACE_ALL snapshot)
│   └── notifications/           ReminderScheduler, ReminderReceiver, BootCompletedReceiver
├── domain/                      Pure Kotlin — compiles & tests on plain JVM without Android
│   ├── model/                   ContentModels, LearnerModels, StudyModels, StatsModels
│   └── engine/                  srs/, analytics/, placement/, readability/, writing/, games/, search/,
│                                translator/ (LocalPhraseTranslator), tutor/ (MasterTutorEngine)
├── data/
│   ├── seed/                    SeedDtos, SeedImporter (manifest + per-shard SHA-256), BundledKnowledgeCache
│   ├── mapper/                  EntityMappers + SeedCodecs (accent-aware speaking audio resolution)
│   └── repository/              Content, Vocabulary, Learner, Study, Writing, Search, Assessment, Analytics, Game
└── ui/                          Jetpack Compose Material 3 + adaptive WindowSizeClass navigation
    ├── theme/                   AcademyPalettes (4 palettes × light/dark + brand tokens), AcademyTheme (S+ dynamic color, textScale type, CEFR badge contrast), LocalAcademyUi
    ├── util/                    AcademyViewModel (cancellation-safe launchSafe), explicit academyFactory(container), formatters
    ├── components/              Top bar, AcademyCard, IconBadge, AvatarInitials, bottom action bar, chips, meters, quiz & result cards
    ├── navigation/              Routes.kt + AcademyNavHost.kt (NavigationBar on compact, NavigationRail ≥ medium)
    ├── entry/                   Seed gate, onboarding, CEFR placement
    ├── home/, curriculum/, lexicon/, skills/, assistant/, practice/, games/, study/, more/
```

## 2. Offline content bootstrap

1. `AppEntryViewModel.startImport()` runs **off the main thread** (`launchSafe` → `SeedImporter.ensureImported`).
2. `SeedImporter` reads `assets/seed/manifest.json`, compares `MANIFEST_PACK` version + canonical manifest SHA-256
   in `seed_metadata`, and short-circuits when up to date (`countVocabulary > 0 && countQuestions > 0`).
3. On first install (or `force`), every shard's bytes are integrity-verified against `seed/manifest.json`
   (`seedVersion = 2`): untouched gzip streams match raw `sha256`; streams rewritten by AAPT (`.gz` suffix stripped
   and decompressed, or recompressed) are accepted **only** if decoded canonical JSON matches `jsonSha256` +
   `jsonBytes` before `kotlinx.serialization` runs.
4. Content tables + FTS4 rows are cleared and inserted **inside one `db.withTransaction`**, so a failed import never
   leaves half-loaded content. Learner profile/progress tables are untouched.
5. FTS4 tables (`vocabulary_fts`, `phrases_fts`, `grammar_fts`, `reading_fts`) use external-content IDs pointing at
   stable DTO IDs; user queries pass through `FtsQuerySanitizer` (quoted prefix terms, operators stripped).
6. `translator_pack.json.gz` (896 phrase pairs) is integrity-checked during import and decoded lazily by
   `VocabularyRepository.translator()` behind a `Mutex`. `BundledKnowledgeCache` lazily loads the 30-term grammar
   glossary and per-word CEFR lookup map for writing/tutor analysis.
7. MP3s and `.json.gz` files are listed in `androidResources.noCompress` (AGP 8.x DSL) so `AssetManager.openFd()`
   works for `MediaPlayer.setDataSource(fd, offset, length)`. AAPT asset merging may expose `.json.gz` shards under
   a stripped `.json` entry name; `AssetManager.openSeed(...)` resolves either spelling while `SeedImporter` still
   verifies raw bytes against the manifest's SHA-256 before gunzip.

## 3. Dependency injection & lifecycle

- `EnglishMasterApp` owns one `AppContainer`.
- **Navigation Compose never inherits Activity `defaultViewModelCreationExtras`:** each `composable` destination is
  hosted by a `NavBackStackEntry` `ViewModelStoreOwner` with its own extras. Relying on a custom `CONTAINER` extra
  there crashed the first dashboard ViewModel immediately after onboarding's **Start learning** tapped through to
  `AcademyAppShell`. Every Activity ViewModel and all `containerVm` call sites in `AcademyNavHost` now capture
  `AppContainer` explicitly: `academyFactory(container) { c -> SomeViewModel(c, arg) }`.
- `MainActivity` keeps `takingPlacement` in `rememberSaveable`; `OnboardingViewModel.finishDirect` /
  `finishWithPlacement` and `PlacementViewModel.submit` / `applyResultToProfile` guard in-flight saves so rapid
  double-taps cannot create duplicate profiles or duplicate placement attempts.
- `AppEntryViewModel` self-heals a stale `activeProfileId` via `resolveActive`; `launchSafe` rethrows
  `CancellationException` instead of swallowing coroutine cancellation into error/snackbar state; `LinearMeter`
  clamps non-finite progress; Room's destructive fallback is limited to `BuildConfig.DEBUG`.
- Every ViewModel extends `AcademyViewModel`, which lazily creates an `AcademySpeaker` per screen, tracks `accent` +
  `ttsSpeechRate` from DataStore, exposes `messages: SharedFlow<String>` (rendered via `rememberAcademySnackbar` or
  screen `SnackbarHost`), and stops audio in `onCleared()` **without** main-thread `runBlocking`.
- TTS / SpeechRecognizer instances live in `AppContainer` behind `lazy` delegates (created only when first used) and
  are shut down via `container.shutdown()` in tests.

## 4. Audio & speech honesty chain

`AcademySpeaker`:
- **Words:** `playWord(usAsset, gbAsset, fallbackText)` picks the preferred accent's bundled MP3 (falling back to the
  other accent), else calls `TtsManager.speak(...)`.
- **Sentences / custom text:** `playAssetOrSpeak(asset, text)`.
- **Speaking dialogues:** `SpeakingScenarioEntity.turnAudio(index, accent)` resolves explicit per-accent paths first,
  then verified `_us.mp3` ↔ `_gb.mp3` twin pairs; `fullDialogueAudio` and `nodeAudio` use per-accent maps/conventions.
- **Unavailable voice:** returns `SpeechOutcome.UNAVAILABLE_OFFLINE_VOICE` → user-visible snackbar explaining how to
  install an offline Android English voice (Settings also links to system TTS settings). No silent failure.
- **Pronunciation / role-play scoring:** `SpeechPracticeManager` reports `ON_DEVICE_RECOGNITION`,
  `RECOGNIZER_UNVERIFIED_OFFLINE`, or `SELF_RECORDING_ONLY`. Transcript word-match is shown only from a real
  recognizer result; self-recording playback never fabricates a pronunciation/phoneme score.

## 5. Domain engines (deterministic, offline)

| Engine | Responsibility | Key guarantees |
|---|---|---|
| `SpacedRepetitionEngine` (+ `StudyRepository`) | SM-2-derived scheduling | Explicit `srsEnrolled` separates dictionary/lesson Add-to-SRS from favorite/note rows; deck-scoped SQL & linked-card mirroring | 1m/10m learning steps, ease clamp `[1.3, 2.8]`, lapse relearning, deterministic ±8% fuzz ≥3d, mastery at ≥45d (non-HARD, ≤2 lapses), interleaved review/new queue |
| `XpCalculator` / `StreakCalculator` | Ranks, anti-farming XP, streaks | First-completion bonus vs 25% repeat XP; active yesterday keeps streak (`streakAtRisk`), gaps reset current streak while preserving longest |
| `WeaknessAnalyzer` / `StudyPlannerEngine` / `ProgressAggregator` | Diagnostics & daily plan | Severity from unresolved ratio + skill penalty + occurrences; plan fits daily minute budget (±2m) and targets SRS, next lesson, weakness, skills; `MANUAL` task toggles preserved on regeneration |
| `PlacementScorer` | Multi-level CEFR placement | Highest level with ≥60% level accuracy **and** ≥50% cumulative accuracy up to that level (blocks lucky advanced guesses); confidence 25–96%; EN/AM rationale |
| `ReadabilityAnalyzer` | FK grade, Reading Ease, WPM | Heuristic syllables, CEFR suggestion, level target WPM (60→200), WPM guard <3s and cap 600 |
| `WritingFeedbackEngine` | Rule-based writing rubric | SVA, articles, auxiliaries, countability, confused words, mechanics, cohesion, task completion; 5 weighted 0–100 subscores; conservative non-overlapping auto-corrections; explicit limitations |
| `GameEngine` / `GameRepository` | 13 game modes | Seeded scramble/sentence/memory/crossword builders; intersection-checked crosswords; speed + streak points (10–30); disclosed probability rivals (Sara, Dawit, Helen, Abel) |
| `LocalPhraseTranslator` | EN↔AM offline translation | Exact phrase bank → multi-word phrase match → inflection/contraction-aware dictionary gloss; unknown tokens bracketed `[...]`; SOV / non-neural notice |
| `MasterTutorEngine` | Rule-based study assistant | Intent classification over `TutorKnowledgeBase`; grounded `TutorRef` deep links; honest out-of-scope handling; never claims cloud/generative AI |
| `FtsQuerySanitizer` / `SearchRanker` / `DailyChallengeSelector` | Global search & daily picks | Injection-safe FTS4 prefix queries; exact > prefix > substring + level proximity; SHA-256 deterministic daily selection & coprime-step distinct sets |

## 6. Learner data, multi-profile isolation & backup

- All learner tables carry `profileId`; switching profiles updates DataStore `activeProfileId` (and preferred accent).
- Deleting a profile removes all its child rows across learner, study, and notebook DAOs inside one transaction, then
  points `activeProfileId` at the first remaining profile (or `null` → onboarding).
- `BackupManager` exports all 18 learner-owned tables (profiles + 17 child tables) + preferences as `BackupEnvelope`:
  - Canonical payload JSON → SHA-256 `payloadSha256`; format & version checked before any write.
  - `inspectUri` / `importFromUri` stream with a **64 MB cap** before materializing text.
  - **MERGE:** child rows filtered by valid `profileId`s and `deckId`s; each of the 8 auto-increment tables has an
    independent `AutoIdSpace` (`used` / `owned` / `seenIncoming`, snapshotted **before** `withTransaction` so Room
    Flow collection never hops outside the transaction context). Same-profile re-imports keep their IDs (idempotent);
    same-table IDs colliding with **another** profile's rows remap to `0L` so `REPLACE` allocates fresh IDs instead
    of overwriting another learner's history.
  - **REPLACE_ALL:** writes a rolling internal safety snapshot (`files/backups/auto_pre_restore_*.json`, keeps 2)
    before wiping existing profiles, then restores in one transaction.
  - Sharing writes `cache/exports/` (keeps 3) and exposes a `FileProvider` URI using `${context.packageName}.fileprovider`
    (compatible with `.debug` `applicationIdSuffix`).
- JSON Room columns on domain value objects (`study_plans.tasksJson`, `tutor_messages.refsJson`) persist through
  `@Serializable` `PlanTaskDto` / `TutorRefDto` in `data/repository/PersistenceDtos.kt` (enums by stable `name`),
  keeping `domain/` free of `kotlinx.serialization` and covered by R8 `data.repository.**` serializer keep rules.
- Deck deletion verifies `getOwnedDeck(deckId, profileId)` first and deletes cards scoped by `(deckId, profileId)`;
  `SrsSessionViewModel.rate` guards in-flight ratings with `AtomicBoolean` so rapid double-taps cannot double-write.
- **Room schema versioning:** `AcademyDatabase` is **v1 (pre-release)**; `vocab_progress.srsEnrolled` ships in v1 with
  `@ColumnInfo(defaultValue = "0")`. No shipped v1 database exists yet, so no `Migration(1, 2)` is added. After first
  public release, commit exported `app/schemas/<n>.json` and add an explicit `Migration` for every subsequent change.
- Cloud backup & device-transfer extraction are disabled (`allowBackup="false"` + `data_extraction_rules.xml`).

## 7. Reminders & adaptive UI

- `ReminderScheduler` uses `AlarmManager.setAndAllowWhileIdle(RTC_WAKEUP, ...)` with `DayOfWeek` bit mask
  (`1 shl (day.value - 1)`, Monday = bit 0) and falls back cleanly when exact alarms are unavailable.
- Tapping a reminder fires `com.englishmaster.academy.action.OPEN_DAILY_PLAN` → `MainActivity` increments a Compose
  signal → `AcademyAppShell` opens `Routes.quiz("daily")` once a profile is active.
- `AcademyAppShell` shows a 5-destination `NavigationBar` on `WindowWidthSizeClass.Compact` and a `NavigationRail`
  on `Medium`/`Expanded`, only while on top-level hub routes; detail screens manage their own `Scaffold` + back stack.
  Bar and rail items use their respective Material 3 item color types, hairline dividers, single-top guarded top
  navigation, and stable `top_nav_<route>` semantics tags; Home's `LazyColumn` exposes `home_root_list`.
- `AcademyTheme` honors `ThemeMode` (`SYSTEM` / `LIGHT` / `DARK`), `AppThemePalette` (`ROYAL_INDIGO`,
  `EMERALD_SCHOLAR`, `OCEAN_BLUE`, `TERRACOTTA`), optional Android 12+ wallpaper `dynamicColor`, `UiLanguage`
  (English / Amharic chrome), `LearningMode` (`BILINGUAL` vs `ENGLISH_ONLY`), and user `textScale` (0.85–1.4×).
  `AcademyBrandColors` supplies palette-matched hero gradients, `onHero` / `onHeroMuted`, highlight & success tokens;
  `CefrLevel.badgeContentColor()` keeps CEFR chips ≥ 4.5:1 on light/dark surfaces (tested alongside WCAG AA scheme
  pairs in `ThemeDesignSystemTest`). Palette & dynamic-color preferences also round-trip through `BackupManager`
  with defaults compatible with older v1 backups.
- `MainActivity` syncs light/dark status- and navigation-bar icon appearance from effective `ThemeMode` inside a
  `DisposableEffect(effectiveDark, view)` that writes only changed flags, avoiding window-inset re-dispatch loops.

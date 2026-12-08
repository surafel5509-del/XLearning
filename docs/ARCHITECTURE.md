# Architecture — English Master Academy

Single-module native Android app (`:app`, package `com.englishmaster.academy`) built around **offline-first,
profile-scoped local state**, deterministic domain engines, and zero runtime network access.

## 1. Layer map

```
app/src/main/java/com/englishmaster/academy/
├── EnglishMasterApp.kt          Application: creates AppContainer, preloads illustration manifest, reminder sync, onTrimMemory→bitmap LRU
├── MainActivity.kt              Splash gate, explicit-container factories, system-bar sync, onboarding gate, deep-link
├── di/AppContainer.kt           Manual dependency graph (no Hilt/reflection); injectable Clock/Dispatchers/DB
├── core/
│   ├── common/                  CefrLevel, Skill, enums, AppResult, ClockProvider, DispatcherProvider
│   ├── database/                AcademyDatabase (Room v1, WAL, 36 entities: 18 content/seed incl. FTS4 + 18 learner), DAOs, entities, FTS4 tables
│   ├── datastore/               PreferencesManager (DataStore: mode, palette, dynamic color, reduceMotion, UI lang, learning mode, accent, reminders)
│   ├── audio/                   AudioPlaybackController, TtsManager, SpeechPracticeManager, AcademySpeaker
│   ├── backup/                  BackupManager (canonical JSON + SHA-256, MERGE id remap, REPLACE_ALL snapshot)
│   ├── illustrations/           IllustrationBitmapCache (sanitized assets/illustrations paths, ImageDecoder API 28+ / BitmapFactory 26–27, 24 MB LRU)
│   └── notifications/           ReminderScheduler, ReminderReceiver, BootCompletedReceiver
├── domain/                      Pure Kotlin — compiles & tests on plain JVM without Android
│   ├── model/                   ContentModels, LearnerModels, StudyModels, StatsModels
│   └── engine/                  srs/, analytics/ (incl. FocusSessionPlanner), illustrations/ (PictureQuizModels + PictureQuizPlanner),
│                                placement/, readability/, writing/, games/, search/, translator/ (LocalPhraseTranslator), tutor/ (MasterTutorEngine)
├── data/
│   ├── seed/                    SeedDtos, SeedImporter (manifest + per-shard SHA-256), BundledKnowledgeCache
│   ├── illustrations/           IllustrationCatalog (camelCase manifest DTOs, validated 269-item snapshot, sense-checked wordId index)
│   ├── mapper/                  EntityMappers + SeedCodecs (accent-aware speaking audio resolution)
│   └── repository/              Content, Vocabulary, Learner, Study, Writing, Search, Assessment, Analytics, Game
└── ui/                          Jetpack Compose Material 3 + adaptive WindowSizeClass navigation
    ├── theme/                   AcademyPalettes (6 palettes × light/dark + success/danger/sunny/tangerine & 5 pastel+ink pairs),
    │                            AcademyTheme (10/14/18/24/30dp shapes, ExtraBold display/headline, reduceMotion, textScale, CEFR contrast)
    ├── util/                    AcademyViewModel (cancellation-safe launchSafe + Job-returning launchJob), explicit academyFactory(container)
    ├── components/              CommonComponents + AcademyProComponents (HeroCard, ProgressRing, SegmentedSteps,
    │                            WeeklyActivityStrip, CefrJourneyStepper, QuickActionTile, StatusBanner), QuizComponents
    ├── illustrations/           IllustrationImage/Art, TactileComponents (ChunkyButton, PictureChoiceCard, AcademyAnimatedProgress, XP/Streak/Stars),
    │                            CoachAndFeedbackComponents (CharacterCoachCard, AnswerFeedbackBottomSheet, MicPracticeButton, MiniAudioTransport, BoundedCelebrationCard)
    ├── pictures/                PictureStudioHome/Category/Quiz screens + PictureBrowseViewModel / PictureQuizViewModel
    ├── navigation/              Routes.kt (+ FOCUS, PICTURES, pictureCategory, pictureQuiz) + AcademyNavHost.kt (LocalIllustrationServices + adaptive nav)
    ├── entry/                   Seed gate, onboarding, CEFR placement
    ├── home/                    HomeScreen/ViewModel + FocusSessionScreen/FocusSessionViewModel
    ├── curriculum/, lexicon/, skills/, assistant/, practice/, games/, study/, more/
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
  `CancellationException` instead of swallowing coroutine cancellation into error/snackbar state; `launchJob` exposes
  the same semantics with a `Job` handle when a screen supersedes in-flight loads (`FocusSessionViewModel.refresh`),
  while `launchSafe` keeps its `Unit` return so `vm::refresh` references remain `() -> Unit`; `LinearMeter` and
  `ProgressRing` clamp non-finite progress; Room's destructive fallback is limited to `BuildConfig.DEBUG`.
- Every ViewModel extends `AcademyViewModel`, which lazily creates an `AcademySpeaker` per screen, tracks `accent` +
  `ttsSpeechRate` from DataStore, exposes `messages: SharedFlow<String>` (rendered via `rememberAcademySnackbar` or
  screen `SnackbarHost`), and stops audio in `onCleared()` **without** main-thread `runBlocking`.
- TTS / SpeechRecognizer instances live in `AppContainer` behind `lazy` delegates (created only when first used) and
  are shut down via `container.shutdown()` in tests, which also cancels `IllustrationCatalog`'s load scope and clears
  `IllustrationBitmapCache`.
- **Illustration services in Compose:** `AcademyAppShell` wraps `AcademyNavGraph` in `LocalIllustrationServices`
  (`IllustrationUiServices(catalog, bitmaps)`) and preloads the manifest once per container. Standalone/test
  compositions without the CompositionLocal fall back to `EnglishMasterApp.isContainerReady` (avoiding illegal
  cross-class `lateinit` backing-field access) or a single process-level fallback using `DefaultDispatcherProvider`.
  `rememberIllustrationSnapshot()` reads the preloaded snapshot immediately; `rememberIllustrationBitmap(path, targetPx)`
  checks the LRU synchronously first and decodes off-main with a static placeholder (never an infinite spinner).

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
| `PictureQuizPlanner` | Picture Studio ordering, 2×2 distractors & scoring | Pure JVM (no Android/serialization); 205 primary quiz concepts in recorded `globalOrder` (A→Z / verified digit `conceptOrder` for ABCD/Numbers); unmastered-first (`mastery < 3`) targets without repeating `usedConcepts`; same-category 4-option grids blocking duplicate concept/`wordId`/`choiceGroup`, `bird`/`fish` hypernym-member pairs and beginner lookalikes; `characters` excluded from MCQ; bounded XP `4 + 2×correct + 4` perfect bonus (max 24 for 8/8); deterministic mascot & `star`/`boy` reward picks |
| `LearningPathPlanner` / `WordMatchPlanner` (`domain/engine/path/`) | Winding Learn path layout & word-level speech feedback | Pure JVM; `Math.floorMod` sway `[0,.48,.72,.48,0,-.48,-.72,-.48]` is centered, alternating and bounded for any step index; stars 3 ≥90% / 2 ≥70% / 1 completed / 0 unfinished from real best scores; chest after every two non-final lessons plus a trailing unit exam; tokenizer uses `Locale.ROOT`, keeps punctuation, prefers MISSED over MATCHED, and `formatPercent` clamps NaN / out-of-range input to `0.0%`–`100.0%` and prints exactly one decimal (`32.26` → `32.3%`) |
| `FocusSessionPlanner` | Guided Focus Session progression | Pure task/minute/XP progress (separate `taskFraction` vs clamped `minuteFraction`); first-open / wrap-once next-incomplete / skip / safe-index rules; streak-risk check using `StreakCalculator.MIN_DAILY_XP` (≥10 XP) |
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

## 7. Daily workflow, Focus Sessions & dashboard data flow

- `AnalyticsRepository.loadDashboard(profile)` returns one `DashboardSnapshot` shared by Home, Focus, and Stats: rank,
  `todayStat`, `today: LocalDate` (from injected `ClockProvider`), current-week `weekSeries` (`ProgressAggregator` Monday→Sunday),
  `skillSummaries`, `unresolvedMistakeCount` (`StudyDao.getUnresolvedMistakes`), due/mastered counts, level core totals,
  `nextLesson`, Word of the Day, `studyPlan`, `weaknesses`, and recent activity, plus `goalFraction`, `levelFraction`,
  `weekXp`, and `weekSeconds` derived properties.
- **Plan lifecycle:** `getOrGeneratePlan` keeps a stored plan untouched only when `generatedBy == "MANUAL"`; otherwise it
  regenerates within the learner's daily minute budget (±2m) from SRS due count, next lesson, weaknesses, and weekday skill
  rotation, carrying forward completed task IDs/refs. `togglePlanTask` flips `completed`, sets `generatedBy = "MANUAL"`,
  and recomputes `completedMinutes`.
- **Focus Session runner (`FocusSessionViewModel` / `FocusSessionScreen`):**
  - Enters from Home (`home_start_focus` hero & plan card), More (`Study & Review → Guided Focus Session`), or Stats (`Focus`).
  - `refresh(initial)` supersedes prior loads via `launchJob`; `OnResumeRefresh` reloads plan + today XP after returning from
    a linked activity. A 1s `viewModelScope` ticker advances `elapsedSeconds` only while `started && running && !finished`
    and a current task exists.
  - `completeCurrentAndAdvance` sets `updatingTask = true` synchronously before launching persistence (rejecting rapid
    double taps), calls `togglePlanTask` **only when `!task.completed`** (so an already-done task is never accidentally
    toggled back off), advances via `FocusSessionPlanner.nextIncompleteIndex` (wrapping once), and shows the summary when
    no open tasks remain. Queue checkboxes support undo via the same guard; `skipCurrent` / `selectTask` never mutate Room.
  - The summary clearly separates plan check-offs from XP: XP comes from finished lessons, reviews, quizzes, games, etc.,
    with a Daily Challenge CTA when today's XP goal is still open.
- **Hub ViewModels:** `LearnHubViewModel` aggregates all-level core totals, target level, next lesson, and per-track
  `Pair(completed, total)` from `observeAllLessonProgress`; `SkillsHubViewModel` combines level-scoped or all-level content
  counts, completion maps, per-skill `SkillSummary` accuracy, and first-unfinished Reading/Listening/Speaking IDs;
  `PracticeHubViewModel` (refreshed `ON_RESUME`) computes non-placement exam pass/best/attempt metrics, recommended next
  exam (current-level unit test → level final → other open exam), unresolved mistakes, game record, and today XP;
  `StatsViewModel` supports 7/14/30/90-day ranges, monthly navigation, and `mutatingPlan`-guarded plan actions.

## 8. Reminders & adaptive UI

- `ReminderScheduler` uses `AlarmManager.setAndAllowWhileIdle(RTC_WAKEUP, ...)` with `DayOfWeek` bit mask
  (`1 shl (day.value - 1)`, Monday = bit 0) and falls back cleanly when exact alarms are unavailable.
- Tapping a reminder fires `com.englishmaster.academy.action.OPEN_DAILY_PLAN` → `MainActivity` increments a Compose
  signal → `AcademyAppShell` opens `Routes.quiz("daily")` once a profile is active.
- `AcademyAppShell` shows a 5-destination `NavigationBar` on `WindowWidthSizeClass.Compact` and a `NavigationRail`
  on `Medium`/`Expanded`, only while on top-level hub routes; detail screens (including `Routes.FOCUS`) manage their own
  `Scaffold` + back stack. Each destination pairs an `Icons.Outlined.*` resting glyph with its `Icons.Default.*` selected
  glyph. Bar and rail items use their respective Material 3 item color types, hairline dividers, single-top guarded top
  navigation, and stable `top_nav_<route>` semantics tags; Home's `LazyColumn` exposes `home_root_list` and Focus exposes
  `focus_session_root` plus `home_start_focus` / `focus_pause_toggle` / `focus_complete_next` / `focus_open_activity` /
  `focus_skip` / `focus_finish_back`.
- `AcademyTheme` honors `ThemeMode` (`SYSTEM` / `LIGHT` / `DARK`), all six `AppThemePalette`s (`ROYAL_INDIGO` (labeled **Academy Blue**),
  `EMERALD_SCHOLAR`, `OCEAN_BLUE`, `TERRACOTTA`, `VIOLET_NOVA`, `CRIMSON_ROSE`), optional Android 12+ wallpaper
  `dynamicColor`, `UiLanguage` (English / Amharic chrome), `LearningMode` (`BILINGUAL` vs `ENGLISH_ONLY`), and user
  `textScale` (0.85–1.4×). `AcademyShapes` uses 10 / 14 / 18 / 24 / 30 dp corners and `@Immutable AcademySpacing`
  standardizes the 4 dp layout grid. `AcademyBrandColors` supplies palette-matched hero gradients, `onHero` /
  `onHeroMuted`, highlight, success, `warningContainer` / `onWarningContainer`, and `info` / `infoContainer` /
  `onInfoContainer` tokens; `CefrLevel.badgeContentColor()` keeps CEFR chips ≥ 4.5:1 on light/dark surfaces (tested
  alongside WCAG AA scheme & brand pairs across all 6 palettes × light/dark in `ThemeDesignSystemTest`). Palette,
  dynamic-color, and `reduceMotion` preferences round-trip through `BackupManager` with defaults compatible with older
  v1/v1.2 backups (`reduceMotion` defaults to `false`). Pastel surfaces (`pastelBlue/Mint/Peach/Lemon/Lavender`) flip
  between soft light tints and deep dark tints and are always paired with their explicit `onPastel*` ink (including
  `QuickActionTile.contentColor`, active profile `ListItem` colors, and Dictionary/Games/Reading/Listening pastel cards)
  so dark mode never inherits mismatched `onSurface` or `primary` text on a custom container.
- `MainActivity` syncs light/dark status- and navigation-bar icon appearance from effective `ThemeMode` inside a
  `DisposableEffect(effectiveDark, view)` that writes only changed flags, avoiding window-inset re-dispatch loops.

## 9. Picture Studio, illustration safety & tactile learning UI (v1.3.0)

- **Deterministic catalog (`tools/illustrations/`):** `catalog_spec.py` records one audited entry per upload in batch
  order (`c691c2a` → `20d201b` → `bca6d4b` → `a7b4783` → `07d214c`, filename-sorted inside each batch because web upload
  does not preserve picker order). `organize_illustrations.py` writes zero-padded `NNN_slug.ext` names into the eight
  category folders and emits camelCase `assets/illustrations/manifest.json` (`schemaVersion = 1`, 274 records =
  **269 shipped + 5 excluded**). `organize_illustrations.py --verify` (stdlib-only) re-derives every record from
  `catalog_spec.py` + the packaged seed + image bytes using the manifest's recorded `(batch, batchIndex, originalFile)`
  order — **no `git diff-tree` on historical batch commits**, so shallow `actions/checkout` (`fetch-depth: 1`) works —
  and is called by `tools/verify_packaged_assets.py` in both local checks and CI. `git diff-tree` is needed only for a
  first-time `--apply` from unorganized root uploads.
- **Exclusions & honest labels:** rifle (#85), radiation sign (#237), three Shutterstock-watermarked JPGs (#267, #268,
  #272) live only in `docs/illustrations/excluded/`; `unicorn` is additionally barred from catalog quiz/mascot/reward/UI
  roles. Primary A–Z letters come from one consistent doodle set; **X** is anchored to **final** position in `box`.
  Standalone verified digits are `0, 2, 4, 5, 6, 7, 8, 9`; 1 and 3 are never fabricated from other art and appear only
  on the real 1–2–3 podium (#147). Visually misnamed uploads (teddy bear, two toads, rain cloud, white hen, coffee-bean
  light bulb) follow what the pixels actually show, not the original filename.
- **Sense-checked dictionary bridge:** `wordId` is populated only for **132** verified lexicon senses. Polysemous rows
  whose seed first sense differs from the picture (`turtle`, `sloth`, `peacock`, `lettuce`, `hammer`, `wrench`, …) and
  absent/trap headwords (`watermelon`, `avocado`, `panda`, `hot dog`, …) keep `wordId = null` and display curated EN/AM
  glosses + offline TTS. `PictureQuizViewModel.choose` calls `StudyRepository.recordQuickWordAnswer` **only** when both
  `profileId` and `wordId` are non-null; custom-deck flashcard art lookup by concept is display-only. Bundled US MP3
  playback for an illustration likewise requires `hasBundledAudioUs && wordId != null` and resolves the real lexicon row.
- **Picture Studio routes & state:** `Routes.PICTURES` (8-category hub), `Routes.pictureCategory(key)` (A→Z / digit /
  recorded-order gallery + detail bottom sheet + sense-checked dictionary deep link), and
  `Routes.pictureQuiz(category)` (8 unique-concept rounds rotating `NAME_TO_PICTURE` → `SOUND_TO_PICTURE` →
  `PICTURE_TO_NAME`, with letters always named rather than sound-guessed). Choice reveal locks further taps;
  `continueRound` / `startNewSession` / `finishSession` use an `advancing` / `saving` guard against double taps.
  Completing a session records one `PICTURE_QUIZ` activity (`Skill.VOCABULARY`, elapsed clamped 15–1800s,
  `correctCount`/`totalCount`, bounded XP) inside `LearnerRepository.recordActivity` and then runs
  `evaluateAchievements`; the result screen shows `BoundedCelebrationCard`, unlocked badges, and missed-picture review.
- **Shared tactile & feedback kit (`ui/illustrations/`):**
  - `ChunkyButton` / `SunnyChunkyButton`: real bottom lip compressing ~4dp while pressed (`spring` normally, `tween(0)`
    under `reduceMotion`), ≥52dp face + depth, ≥4.5:1 ink on every fill (sunny `#FBBF24`/`#FCD34D` always uses
    `#451A03` ink and `#D97706` lip, never white text). `AcademyPrimaryButton` and primary `HeroButton` delegate here.
  - `PictureChoiceCard` / `TextChoiceCard`: `ChoiceVisualState.{IDLE, SELECTED, CORRECT, WRONG, DIMMED}` with brand
    `success`/`danger` borders, containers, icons, and slot-number pastel chips; shared text `QuestionCard` adopts the
    same green/red feedback language while keeping existing correctness copy and test hooks.
  - `AcademyAnimatedProgress`: finite 420ms rounded meter with `ProgressBarRangeInfo` semantics (also backs
    `LinearMeter`, Home rank bar, Word Detail mastery, SRS queue, and Picture Studio step bar).
  - `CharacterCoachCard`: verified mascot art + pastel tone (`TIP` / `ENCOURAGE` / `THINK` / `CELEBRATE`) across Home,
    Picture Studio, Practice, Learn/Games, Reading, Speaking, and Grammar Amharic-transfer mistakes.
  - `AnswerFeedbackPanel` / `AnswerFeedbackBottomSheet`: non-dismissible correct / try-again bottom sheet with answer,
    bilingual explanation, hear-answer action, and sunny Continue (`feedback_correct`, `feedback_try_again`,
    `feedback_continue`).
  - `ListenPromptButton`, `MicPracticeButton`, `MiniAudioTransport`: explicit play/listen, record/stop/recording banner,
    and seek/±10s/play-pause/speed controls (wired into Listening and Speaking) with truthful recognizer/self-record
    messaging and no invented phoneme scores.
  - `BoundedCelebrationCard`: single 850ms sparkle `Canvas` pass (guarded for tiny canvases, skipped under
    `reduceMotion`) + reward art + 1–3 `StarRatingRow` stars + XP; **no `rememberInfiniteTransition`**, so Compose tests
    and accessibility idle checks settle.
- **Rollout surface:** Onboarding welcome mascot; Home Picture Studio card + coach + pastel quick grid + WOTD art;
  Practice / Learn / Games / More Picture Studio entry points; Dictionary list thumbnails & Word Detail hero/art;
  SRS flip-card back art & sunny reveal CTA; Quiz options & result stars/reward art; Reading highlighted tappable vocab
  spans + pastel lookup card with audio; Speaking shadow coach + tactile record/stop; Listening `MiniAudioTransport` +
  active transcript highlight; Grammar ✗/✓ transfer cards; Badge Hall star header; Settings **Reduce motion &
  celebrations** switch (`reduce_motion_switch`) persisted in DataStore and `BackupManager`.
- **R8:** `app/proguard-rules.pro` keeps `Companion` + `serializer(...)` for `data.illustrations.**` alongside seed,
  repository, mapper, backup, and entity DTOs.

## 10. Vibrant design system, winding Learn path & honest word feedback (v1.4.0)

- **Design tokens (`ui/components/VibrantDesignSystem.kt`):** `VibrantTone { BLUE, GREEN, LIME, SUNNY, TANGERINE, VIOLET,
  CORAL, SKY }` → `VibrantToneSpec(fill, onFill, lip, soft, onSoft, strongInk, lightInk, page)` from the pure
  `vibrantSpecFor(tone, brand, dark)`; every fill/on-fill, soft/on-soft, strong-ink and page pair is asserted ≥ 4.5:1
  (strong ink ≥ 5.0:1 on soft wells) across all six palettes × light/dark in `ThemeDesignSystemTest`. Components:
  `ColorfulChunkyButton`, `OutlineChunkyButton` (wrap-content face via `matchParentSize()` so weighted siblings keep
  their width), `StepArrowHeader`, `MarkerHighlightText` / `MarkerHeadline` (API-26-safe box-drawing highlight),
  `TonePill`, `VibrantIconBadge`, `ScoreFeedbackPill`, `WordMatchHighlight`, `WaveformRoundButton`,
  `CharacterShowcaseCard`; `AcademyBoldIcons` supplies duotone `ImageVector`s built without `material-icons-extended`.
- **Learn path (`ui/components/LearningPathComponents.kt`, `ui/curriculum/CurriculumScreens.kt`):** `LevelMapScreen`
  renders `LearningPathPlanner` stops (`PathNodeButton`, `WindingPathStopRow`, `SectionRibbonBanner`) with a live
  XP / streak / daily-goal strip (`LevelMapViewModel` re-reads the active profile inside the progress `collect`) and a
  `LessonPopoverCard` whose primary CTA launches the lesson or unit exam.
- **Speech honesty:** Speaking and Pronunciation tokenize the target line with `WordMatchPlanner` and colour words only
  after a real `SpeechAssessmentResult`; before recognition the first word is highlighted as the shadowing cue and no
  score pill is rendered. `SpeechCapability` distinguishes on-device recognition, unverified-offline recognizers and
  self-recording-only devices, and the app never invents an acoustic phoneme score.
- **Shell:** `TopDestination.tone` tints the bottom bar / navigation rail icons; Onboarding uses four pastel steps with
  tone-matched CTAs; Placement ends on `Start at <level>`.

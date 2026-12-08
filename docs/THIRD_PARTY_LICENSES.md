# Third-Party Notices, Data Provenance & Licenses

English Master Academy is a fully offline Android application. It bundles:
1. **Original content** authored for English Master Academy (curriculum units/lessons, career-track lessons,
   Amharic explanations & transfer notes, grammar glossary, speaking scenarios, listening scripts, 22 original
   reading passages, curated glosses, exam items, achievements).
2. **Open-licensed / public-domain linguistic data** merged, normalized, sense-filtered, and translated by the
   reproducible Python pipeline in `tools/content_pipeline/`.
3. **Synthetic speech audio** rendered offline at build time (2,724 mono 40 kbps MP3s) using Rhasspy Piper voice models.
4. **Owner-supplied illustrations** (269 of 274 uploaded images shipped under `assets/illustrations/`; see §1.8).
5. **Android / Kotlin libraries** declared in `gradle/libs.versions.toml` (downloaded by Gradle at build time; not vendored).

Nothing in `app/src/main/assets/` contacts a network at runtime; `AndroidManifest.xml` does **not** declare
`android.permission.INTERNET`. This document is engineering attribution, not legal advice.

---

## 1. Shipped linguistic datasets

### 1.1 EnglishCue — English teaching datasets (CC BY 4.0)
- **Upstream:** <https://github.com/agnremote-code/english-teaching-datasets> · <https://englishcue.app/datasets>
- **License:** [Creative Commons Attribution 4.0 International (CC BY 4.0)](https://creativecommons.org/licenses/by/4.0/).
- **Required credit:**
  > Data: [English teaching datasets](https://englishcue.app/datasets) by [EnglishCue](https://englishcue.app/), licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
  > Citation: EnglishCue (2026). *English teaching datasets*. https://englishcue.app/datasets. Licensed under CC BY 4.0.
- **How it is used:** English definitions/CEFR cues for vocabulary entries; phrasal-verb senses, collocations,
  commonly-confused word pairs, idioms, and everyday expressions (`curated/phrases.py`, `vocab_builder.py`).
- **Changes made:** multi-sense phrasal verbs merged into learner-friendly entries; part-of-speech tags normalized;
  Amharic translations/contrasts added and labeled in `curated/*_am.py`; entries filtered for level, duplicates,
  and sense quality. Per-entry provenance is preserved in `meaningSource` / `translationSource` where applicable.

### 1.2 Ahun Amharic–English dictionary database (CC0 1.0)
- **Upstream:** <https://github.com/hileamlakB/amharic-dictionary-database> (`ahun.sqlite`)
- **License:** [CC0 1.0 Universal Public Domain Dedication](https://creativecommons.org/publicdomain/zero/1.0/)
  (`LICENSE` SPDX `CC0-1.0`).
- **How it is used:** Amharic gloss candidates labeled `AHUN` (11,235 shipped vocabulary entries), plus supporting
  English notes where higher-precedence curated definitions are absent.
- **Precedence & honesty:** `CURATED` (618 authored/reviewed entries) → `AHUN` (11,235) → `PENDING` (2,762 entries
  intentionally left without an invented Amharic translation).

### 1.3 Princeton WordNet (NLTK `wordnet` 3.0 corpus package)
- **Upstream:** Princeton University WordNet, distributed via <https://github.com/nltk/nltk_data>
  (`packages/corpora/wordnet.zip`, WordNet 3.0) · <https://wordnet.princeton.edu/>
- **License:** Princeton WordNet License (permissive; full text in §4 below).
- **How it is used:** English definitions/senses, lemma normalization support, polysemy/sense-count signals,
  idiom sense glosses, and printer-hyphen rejoining validation for public-domain texts.
- **Changes made:** function-word and high-frequency senses re-ranked for learners; multi-word/unidiomatic senses
  filtered; Amharic translations are **not** from WordNet (they are `CURATED` or `AHUN`).

### 1.4 CEFR-J Wordlist v1.5 & Octanove C1/C2 Vocabulary Profile
- **Upstream:** <https://github.com/openlanguageprofiles/olp-en-cefrj>
  - `cefrj-vocabulary-profile-1.5.csv` — © Tono Laboratory, Tokyo University of Foreign Studies (TUFS) (Prof. Yukio Tono).
  - `octanove-vocabulary-profile-c1c2-1.0.csv` — Octanove Labs / Open Language Profiles.
- **Terms:**
  - **CEFR-J v1.5:** free for research and commercial use with proper citation; copyright Tono Laboratory, TUFS.
    Reference: Tono, Y. (CEFR-J Wordlist / Tokyo University of Foreign Studies), via Open Language Profiles.
  - **Octanove C1/C2 profile:** [CC BY-SA 4.0 International](https://creativecommons.org/licenses/by-sa/4.0/).
- **How it is used & changes:** CEFR level evidence only (Pre-A1–C2 mapping and calibration precedence in
  `vocab_builder.py`). No sentences or definitions are copied from these lists. C1/C2 level-tag adaptations derived
  from the Octanove profile retain CC BY-SA 4.0 terms for those adapted level annotations.

### 1.5 LexiCore-5000 v1.0.0 (CC BY 4.0)
- **Upstream:** <https://github.com/X-Trivle/LexiCore> (`data/LexiCore_5000.csv`, `NOTICE.md`, `CITATION.cff`)
- **License:** [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), © 2026 The LexiCore maintainers.
- **Required attribution (per upstream `NOTICE.md`):**
  > LexiCore-5000 (v1.0.0), https://github.com/X-Trivle/LexiCore — CC BY 4.0.
  > Frequency evidence derived from FineWeb, FineWeb-Edu, Wikipedia (20231101.en),
  > OPUS-OpenSubtitles 2024 and Common Crawl CC-MAIN-2026-34.
  > Upstream notice: https://github.com/X-Trivle/LexiCore/blob/main/NOTICE.md
- **Changes made:** used as CEFR/frequency-rank evidence (ranks 1..5000 and level corroboration); merged with
  curated, EnglishCue, CEFR-J, WordNet, and Ahun records; entries re-filtered for part of speech and sense quality.
  Only aggregate rank/level fields are used — no underlying corpus text is redistributed.

### 1.6 MAGPIE Corpus (CC BY 4.0)
- **Upstream:** <https://github.com/hslh/magpie-corpus> (`MAGPIE_filtered_split_random.jsonl`)
- **License:** [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) (repository `LICENSE` SPDX `CC-BY-4.0`).
- **Citation:** Haagsma, H., Bos, J., & Nissim, M. (2020). *MAGPIE: A Large Corpus of Potentially Idiomatic
  Expressions*. In Proceedings of LREC 2020 (<http://www.lrec-conf.org/proceedings/lrec2020/pdf/2020.lrec-1.35.pdf>),
  based on the British National Corpus (BNC).
- **How it is used & changes:** high-confidence sense-annotated idiom examples paired with WordNet idiom glosses in
  `curated/phrases.py`; shortened/cleaned for study cards and combined with curated Amharic explanations where
  available. Provenance is recorded in phrase metadata.

### 1.7 Project Gutenberg / public-domain reading passages (US Public Domain)
Shipped reading passages carry their own `sourceAttribution` inside `reading.json.gz` and in the Reading UI:
- **22 original passages:** `Original — English Master Academy (CC-BY-4.0)`.
- **8 adapted-format passages:** James Baldwin, *Fifty Famous Stories Retold* (1896), Project Gutenberg eBook #18442
  (<https://github.com/GITenberg/Fifty-Famous-Stories-Retold_18442>) — US Public Domain.
  *Changes:* printer syllable hyphens rejoined (WordNet-validated), illustration tags removed, archaic `said,--`
  punctuation regularized, split into screen-sized paragraphs; Amharic summaries & comprehension questions added.
- **1 historical informational passage:** Henry Chase Hill (ed.), *The Wonder Book of Knowledge* (1921), Project
  Gutenberg eBook #41111
  (<https://github.com/GITenberg/The-Wonder-Book-of-KnowledgeSimply-Explained_41111>) — US Public Domain
  (labeled in-app as a historical 1921 account).
- Project Gutenberg trademark terms apply only to verbatim Project Gutenberg-branded redistribution inside the US;
  these texts are public-domain works with Project Gutenberg headers/trailer boilerplate stripped and no Project
  Gutenberg branding used in the app.
- **Candidate corpora fetched by `fetch_sources.py` but not shipped in v1.0.0:** Aesop for Children (#19994),
  Aesop's Fables / Jones (#11339), Grimm's Fairy Tales (#2591), and Indian Fairy Tales (#7128) (all US Public Domain).

### 1.8 Owner-supplied Picture Studio illustrations (269 shipped / 5 excluded)
- **Source:** 274 raster images (`.png`, `.webp`, `.jpg`) uploaded directly to this repository by the project owner across
  five upload batches (`c691c2a` → `20d201b` → `bca6d4b` → `a7b4783` → `07d214c`). Many original filenames carry
  `…-free-png` / `…-ai-generated-free-png` / `…-clipart` labels typical of PNG/sticker download sites and AI clipart tools;
  upstream per-file author URLs or license texts were **not** included with the uploads.
- **Rights assumption & release gate:** treated as **owner-supplied project assets** with no third-party license text
  redistributed. Before public/commercial store distribution, the owner should confirm redistribution rights for each
  source image (or replace unverified downloads with original/CC0/CC-BY art recorded in `tools/illustrations/catalog_spec.py`).
- **Excluded from the APK (retained only in `docs/illustrations/excluded/` for audit provenance):**
  - `#267` & `#268` (`…-shutterstock-watermark-2650299219.jpg` / `…-2650299225.jpg`) — visible Shutterstock watermarks;
  - `#272` (`retro-groovy-unicorn-clipart-cute-260nw-2600439393.jpg`) — Shutterstock preview filename; the unicorn concept
    is additionally blocked from every UI surface and MCQ pool;
  - `#85` (black rifle prop) and `#237` (radiation caution sign) — excluded from child-facing beginner vocabulary.
- **No runtime image loading:** `IllustrationBitmapCache` decodes only sanitized `assets/illustrations/<category>/…`
  paths offline (no Coil/Glide/network fetch); `organize_illustrations.py --verify` (invoked by
  `tools/verify_packaged_assets.py`) and `IllustrationCatalogIntegrationTest` enforce the 269-file manifest, folder
  boundaries, exclusions, A–Z / verified-digit ordering, and sense-checked `wordId` bindings. Full inventory:
  [`docs/illustrations/README.md`](illustrations/README.md).

---

## 2. Bundled audio & build-time speech tooling

### 2.1 Rhasspy Piper voice models used for the 2,724 bundled MP3s
- **Models:** `en_US-amy-low` (US English) and `en_GB-alan-low` (British English), low quality / small footprint.
- **Canonical upstream catalog:** Rhasspy Piper `VOICES.md` (<https://github.com/rhasspy/piper/blob/master/VOICES.md>)
  and `rhasspy/piper-voices` v1.0.0:
  - `en/en_US/amy/low/en_US-amy-low.onnx` (+ `.onnx.json`)
  - `en/en_GB/alan/low/en_GB-alan-low.onnx` (+ `.onnx.json`)
- **Mirror paths used by `tools/content_pipeline/fetch_sources.py` (ONNX model + config only — no app code):**
  - `en_US-amy-low.*` mirrored in `siva-sub/NekoSpeak` (`app/src/main/assets/piper/`; NekoSpeak code is MIT).
  - `en_GB-alan-low.*` mirrored in `electronicengine/kufibot.cpp` (`ai.models/engSpeechModel/`). Kufibot's C++ code is
    GPL-3.0; **no Kufibot or NekoSpeak source code is included, linked, or derived from** — only the upstream Piper
    voice model artifacts are used at build time.
- **License distinction:** Piper's **inference code** is MIT; **voice weights/datasets** have their own upstream
  dataset provenance and `MODEL_CARD` terms in `rhasspy/piper-voices`. Before commercial redistribution or Play
  Store publication, re-check the current `MODEL_CARD` / dataset license for `en_US-amy` and `en_GB-alan`, or swap in
  a permissively documented voice (e.g. `en_US-lessac` / `en_GB-cori` / `en_GB-jenny_dioco` after checking their cards)
  and re-run `build_all.py`. No human voice actor's identity is claimed in-app; audio is described as synthetic Piper TTS.

### 2.2 Build-time Python tools (not shipped in the APK)
| Tool | Purpose | License |
|---|---|---|
| `piper-tts` / `piper-phonemize` / ONNX Runtime | Offline neural TTS rendering | MIT / MIT-style (see package metadata) |
| `espeakng_loader` + eSpeak NG | US (`en-us`) & GB (`en-gb-x-rp`) IPA generation; Piper phonemization | eSpeak NG: GPL-3.0+ (executed as a build tool; generated IPA phoneme strings are linguistic data) |
| `lameenc` (LAME) | 16 kHz mono 40 kbps MP3 encoding at build time | LGPL-2.0 / LAME license (build tool only; LAME is not linked into the Android app) |
| `jdk4py` | Optional sandbox JDK 17 runtime for JVM checks | MIT (packaging) / OpenJDK GPLv2+CE |

---

## 3. Android & Kotlin build dependencies (`gradle/libs.versions.toml`)

Resolved by Gradle from Google Maven / Maven Central at build time:
- **AndroidX** (Core KTX, SplashScreen, Activity Compose, Lifecycle, Navigation Compose, DataStore Preferences,
  WorkManager, WindowManager, Room, Test / Espresso / UIAutomator / Arch Core): **Apache License 2.0**.
- **Jetpack Compose** (UI, Foundation, Material3, Material3 WindowSizeClass, Material Icons Extended, Animation):
  **Apache License 2.0**.
- **Kotlin** stdlib & Gradle plugins (JetBrains): **Apache License 2.0**.
- **Kotlinx** Coroutines, Serialization JSON, DateTime: **Apache License 2.0**.
- **Android Gradle Plugin** & `desugar_jdk_libs`: **Apache License 2.0** (desugar includes ICU-derived data notices in AOSP).
- **JUnit 4**: **EPL 1.0**; **Truth**: **Apache 2.0**; **Turbine**: **Apache 2.0**; **Robolectric**: **MIT**
  (test-only dependencies; not packaged into release runtime logic).

Standard license texts: Apache 2.0 <https://www.apache.org/licenses/LICENSE-2.0>, MIT <https://opensource.org/license/mit>,
EPL 1.0 <https://www.eclipse.org/legal/epl-v10.html>.

---

## 4. Princeton WordNet License (verbatim notice)

> WordNet Release 3.0
>
> This software and database is being provided to you, the LICENSEE, by Princeton University under the following
> license. By obtaining, using and/or copying this software and database, you agree that you have read, understood,
> and will comply with these terms and conditions.:
>
> Permission to use, copy, modify and distribute this software and database and its documentation for any purpose and
> without fee or royalty is hereby granted, provided that you agree to comply with the following copyright notice and
> statements, including the disclaimer, and that the same appear on ALL copies of the software, database and
> documentation, including modifications that you make for internal use or for distribution.
>
> WordNet 3.0 Copyright 2006 by Princeton University. All rights reserved.
>
> THIS SOFTWARE AND DATABASE IS PROVIDED "AS IS" AND PRINCETON UNIVERSITY MAKES NO REPRESENTATIONS OR WARRANTIES,
> EXPRESS OR IMPLIED. BY WAY OF EXAMPLE, BUT NOT LIMITATION, PRINCETON UNIVERSITY MAKES NO REPRESENTATIONS OR
> WARRANTIES OF MERCHANTABILITY OR FITNESS FOR ANY PARTICULAR PURPOSE OR THAT THE USE OF THE LICENSED SOFTWARE,
> DATABASE OR DOCUMENTATION WILL NOT INFRINGE ANY THIRD PARTY PATENTS, COPYRIGHTS, TRADEMARKS OR OTHER RIGHTS.
>
> The name of Princeton University or Princeton may not be used in advertising or publicity pertaining to distribution
> of the software and/or database. Title to copyright in this software, database and any associated documentation
> shall at all times remain with Princeton University and LICENSEE agrees to preserve same.

---

## 5. Exam disclaimers

IELTS-style and TOEFL-style practice packs in `exams.json.gz` are **original practice materials** carrying an explicit
in-app `disclaimer`: they are **not** official IELTS (British Council / IDP / Cambridge) or ETS TOEFL products, are not
endorsed by those organizations, and do not predict official band/score results.

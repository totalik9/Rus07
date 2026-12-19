# Changelog

All notable changes to **Rus07** are documented in this file.

## [2.3] — 2026-12-19

### Added
- **BulTreeBank / CLASSLA Offline Bulgarian Intelligence (100% offline):**
  - **100% Bulgarian Dictionary Coverage (`3,000 / 3,000` words):** Backfilled all 2,651 missing A1–C1 Bulgarian definitions using BulTreeBank WordNet (`BTB-WN`, CC BY 3.0), Princeton WordNet 3.0, POS-filtered Russian Wiktionary, and `BTB-FreqList100000`, verified and auto-repaired via CLASSLA BulTreeBank POS + lemmatizer (94.9% POS agreement).
  - **Russian↔Bulgarian False-Friend & Cognate Engine:** Annotated **54 false friends** (`стол`, `гора`, `живот`, `майка`, `неделя`, `направо`, `друг`, `искать`, `врач`, `думать`, `банка`, `закуска`, `тормоз`, `рейс`, `портфель`, …) and **1,058 Slavic cognates** with `⚠ Traps` / `Cognates` dictionary filters, warning badges, contrast cards, and deliberate false-friend trap distractors + instant feedback in Quizzes and Exams.
  - **Automated BG→RU Grammar Contrast Hints:** Parsed all lessons, dialogues, and graded stories through CLASSLA's BulTreeBank dependency + morphology parser to attach **234 token-anchored structural hints** (`да`-clauses → infinitive/`чтобы`, `на + NOUN` → Gen/Dat, postposed definite articles `-ът/-та/-то/-те`, future `ще`, reflexive `се` → `-ся/-сь`, `с` → Instrumental) across Lessons, Dialogues, Graded Reading, Flashcards, and Word Lookup — plus Bulgarian analytic preposition bridges in Case Lab.
  - **Inflection-Aware Bulgarian Search & WordNet Semantic Distractors:** Stored BulTreeBank lemmas on 2,994 words and added Bulgarian definite-article/plural/verb stemming (`книгите → книга`, `четат → чета`, `масата → маса`), plus **2,552** QTLeap/WordNet 3.0 `semantic_neighbors` lists powering sharper same-POS MCQ distractors and clickable Related Words in the Word Inspector.
  - **Build-Time Enrichment Scripts:** Added reproducible offline pipeline under `tools/bulgarian_nlp/` with BulTreeBank / BTB-WN / CLASSLA attribution in Settings and README.
- **Settings SAF Backup & Feedback:** Added native Android Storage Access Framework `.json` file export/restore and Snackbar feedback alongside clipboard backup.
- **Reboot-Safe Smart Reminders:** Added `StudyReminderBootReceiver` (`RECEIVE_BOOT_COMPLETED`), monochrome notification icon `ic_stat_rus07`, daily-goal suppression, and due-card counts.
- **Back Navigation Guards:** Added `BackHandler` across Exam, Crossroad, Reader, Lesson, Vocab, and Dictionary screens with confirmation dialogs on active Exam/Crossroad sessions.
- **Unit Tests:** Expanded test suite to **43 passing unit tests** covering BulTreeBank asset integrity, Bulgarian inflected search, false-friend traps, WordNet semantic distractors, ExamGenerator Bulgarian mode, Russian noun morphology, SRS enqueue, and audio/streak helpers.

### Changed
- **91% Smaller Release APK (`42.28 MB → 3.69 MB`):** Enabled R8 minification (`isMinifyEnabled = true`) and resource shrinking (`isShrinkResources = true`) with kotlinx.serialization & enum ProGuard rules.
- **Performance & Responsiveness:** Precomputed dictionary search indexes + 120 ms debounced background filtering, cached GIF bytes with off-UI `ImageDecoder` decoding respecting `ANIMATOR_DURATION_SCALE`, lazy `words.json` loading, compact diffed `SharedPreferences` writes, and hoisted regex/lookup caches.
- **Curriculum & Quiz Polish:** Fixed `Add to SRS` enqueue + disabled "In SRS Queue" state, CEFR unlocked-level gating in Review/Home/Quiz, example-sentence Cloze for single-word dictionary quizzes, full `NativeLanguageMode.BULGARIAN` support across Quizzes & Exams, accurate animate-masculine Accusative & sibilant Instrumental noun declensions, dark-mode semantic color contrast (`RusColors`), transient-duck Audio Focus, and TTS voice status refresh on `onResume()`.
- Bumped Android version to `versionCode = 5`, `versionName = "2.3"`.

## [2.2] — 2026-12-09

### Added
- **Guided Next-Lesson Rail (A1 → C1 + Crossroads):**
  - **Home Hero Card:** Elevated the learner's next lesson to a prominent primary card directly below the top header with a full-width **Start next lesson → / Continue lesson →** CTA, auto-advancing past completed lessons and pointing straight to the next Crossroad Pit Stop once all 6 topics in a level are mastered.
  - **In-Lesson Completion Banner & Footer:** Added a green **Lesson complete · Next →** banner when all phrases in a topic are mastered, plus an **Up Next** footer card (`Next lesson →`, `Quiz this lesson first`, `← Previous`) that seamlessly transitions to the Crossroad Pit Stop after the final topic of each CEFR level.
  - **Flashcard & Lesson Quiz Handoff:** Added a primary **Next lesson →** (or **Take Crossroad →**) button to both the Flashcard Deck and Lesson Quiz completion screens, and renamed the lesson quiz return button from "Back to Home" to **Back to lesson**.
  - **Topics Tab `NEXT UP` Highlight:** Highlighted the learner's active next topic (or next Crossroad Pit Stop) with a **`NEXT UP`** badge and primary accent border.
- **Unit Tests:** Added `LessonProgressionTest` covering first-time start, partial-lesson resume, auto-advance past completed lessons, level-end Crossroad handoff, previous-lesson navigation, and C1 Summit completion (`35` unit tests total).

### Changed
- Bumped Android version to `versionCode = 4`, `versionName = "2.2"`.

## [2.1] — 2026-12-09

### Added
- **Mandatory Crossroads (Перекрёстки) Progression System:** 5 sequential level-gating pit stops (`A1 → A2`, `A2 → B1`, `B1 → B2`, `B2 → C1`, and `C1 Mastery Summit`) with 60 curated, stress-marked essential Russian words, phrases, sentences, and listening checks (`80%` pass bar). Beginners progress level-by-level while advanced students can test straight through each Crossroad in order (~2 min each) without grinding beginner cards.
- **Interactive Grammar Trainer (36 A1–C1 Guides):** Enriched every grammar section with a **Key Pattern** cheat-sheet formula, **Watch Out · Common Mistake** callout (EN + БГ), bundled animated GIF cues, an inline **Quick Check** 4-option micro-drill with TTS audio & auto-mastery, Grammar Mastery progress bar, and 1-tap links to the Alphabet Trainer and Case & Verb Lab.
- **Gold-Standard Dictionary Upgrades (3,000 CEFR A1–C1 Words):**
  - `ё/е`-tolerant and stress-insensitive Russian search (`еще` finds `ещё`).
  - CEFR vocabulary mastery progress bar (`X / Y known`).
  - **To Learn**, **Known**, and **Root Families** filters plus **Freq # / А–Я** sort toggle.
  - 1-tap **Known ✓** toggle and **377 clickable verb aspect partner links** (`impf ↔ pf`).
  - **Rich Word Inspector Bottom Sheet** with frequency rank, normal + `0.65×` slow audio, **Add to SRS Queue**, 6-case singular noun declension quick guide, clickable root-family siblings, and live contextual sentences pulled from Rus07's lessons, dialogues, and graded stories.
- **Backup v3:** Persists `passedCrossroads` in JSON backup/restore (backwards-compatible with v2 backups).

### Changed
- Bumped Android version to `versionCode = 3`, `versionName = "2.1"`.
- Gated Home CEFR level tiles, Topics/Lessons, Graded Reading, and CEFR Mastery Exams behind sequential Crossroads while keeping reference tools (Dictionary, Grammar, Alphabet, Case Lab) freely accessible.

## [2.0] — 2026-12-08

### Added
- Full **CEFR A1 → C1** curriculum (30 topics, 300 phrases, 26 custom native GIF89a illustrations).
- **3,000-word CEFR A1–C1 dictionary** sourced from OpenRussian (CC BY-SA 4.0) with 689 root-family links and one-tap Flashcard & Quiz drills.
- **CEFR Mastery Mock Exams (A1–C1):** 5 ТРКИ-style 16-question exams (Vocabulary, Listening, Grammar, Reading) with live timer, 75% pass threshold, section breakdown, and Home mastery badges.
- **CEFR- and morphology-aware quiz distractors** across 6 quiz modes (RU→EN, EN→RU, Listening, Cloze Fill-Blank, Word Builder, Cyrillic Typing).
- **Graded Reading & Listening (10 stories A1–C1)**, **Case & Verb Conjugation Lab**, **Cyrillic Alphabet Trainer**, Leitner **Spaced Repetition (SRS)**, on-device **Speaking Practice**, and **Android 13+ (API 33+)** native `ImageDecoder` GIF support.

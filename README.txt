Rus07 — Russian A1 → C1 Mastery Android App
===========================================

Offline-first Russian A1 through C1 learning app for Android 13+ (API 33+)
built with Jetpack Compose, Material 3, Hilt, Android on-device Text-to-Speech
(`ru-RU`), on-device SpeechRecognizer, and native `ImageDecoder` animated GIFs.

Quick start
-----------

1. Build the signed release APK (requires JDK 17, Android SDK Platform 35, and local keystore.properties or RUS07_KEYSTORE_* env vars):
       gradlew :app:assembleRelease
2. Run unit tests (43 tests covering A1-C1 assets/GIFs, Bulgarian NLP, lesson progression, Crossroads, morphology, SRS, quizzes):
       gradlew :app:testDebugUnitTest
3. The APKs land at:
       app/build/outputs/apk/release/rus07-<versionName>-release.apk
       app/build/outputs/apk/debug/rus07-<versionName>-debug.apk
4. Sideload onto an Android 13+ device with a Russian (`ru-RU`) TTS voice
   installed (Settings -> Russian speech -> TTS settings).

Highlights
----------

* **Complete A1 → C1 CEFR Curriculum**: 30 topics, 300 curated Russian phrases
  with stress marks (ударе́ние), Latin transliteration, EN + БГ translations,
  and stylistic register tags (Colloquial, Formal, Idiom, Literary, Proverb).
* **26 Native Animated GIFs**: lightweight custom GIF89a illustrations decoded
  natively on Android 13+ with zero external image libraries.
* **Graded Reading & Listening (A1–C1)**: 10 original stories (2 per CEFR
  level) with sequential TTS playback, Immersion hide-translation mode,
  tap-a-word dictionary lookup, and comprehension checks.
* **Case & Verb Conjugation Lab**: 6-case Singular/Plural declension explorer,
  Imperfective/Perfective verb conjugation tables, and an A2–C1 contextual
  grammar drill.
* **Cyrillic Alphabet & Sound Trainer**: all 33 letters with printed + italic
  previews, 7 false-friend alerts, and an interactive Sound Drill.
* **3,000 CEFR-Graded Dictionary Words (A1–C1)**: frequency-ranked vocabulary
  (500 A1 · 500 A2 · 600 B1 · 700 B2 · 700 C1) sourced from OpenRussian
  (CC BY-SA 4.0) with `ё/е`-tolerant search, CEFR mastery tracking, To-Learn/
  Known/Saved/Root filters, Frequency vs. А–Я sorting, 1-tap Known & SRS queue
  controls, clickable verb aspect partners (`impf ↔ pf`), clickable root
  families, and a Rich Word Inspector Sheet with 6-case noun declension
  previews and live contextual sentences from Rus07's lessons, dialogues &
  stories.
* **Interactive Bilingual Grammar Trainer (36 A1–C1 Guides)**: every rule
  includes a Key Pattern cheat-sheet formula, Watch-Out common mistake callout,
  normal + slow audio examples, an inline interactive Quick Check micro-drill,
  and 1-tap links to the Alphabet Trainer and Case & Verb Lab.
* **CEFR Mastery Mock Exams (A1–C1)**: 5 ТРКИ-style 16-question exams
  (Vocabulary, Listening, Grammar, Reading) with 75% pass threshold, section
  breakdown, and earned mastery badges on Home.
* **Mandatory Crossroads (Pit Stops) Progression (A1 → C1)**: 5 sequential
  checkpoints (60 curated essential Russian words, phrases, sentences &
  listening checks, 80% pass bar) gating A2, B1, B2, and C1 topics, graded
  reading, and mastery exams. Beginners build up level by level; advanced
  learners can test straight through each Crossroad in sequence (~2 min each)
  without grinding beginner lessons, while still proving zero foundational gaps.
* **Spaced Repetition (SRS), Speaking & Smart 6-Mode Quiz**: Leitner review
  deck, on-device Russian speaking matcher, 2.4s Shadowing playback, 12
  roleplay dialogue scenes (A1–C1), 36 bilingual grammar guides (A1–C1),
  CEFR-calibrated distractors across 6 quiz modes (RU->EN, EN->RU, Listening,
  Cloze Fill-Blank, Word Builder, Cyrillic Typing), daily goals, local
  reminders, and JSON progress backup/restore.

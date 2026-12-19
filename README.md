# Rus07 — Offline Russian A1 → C1 Mastery for Android

[![Android CI](https://github.com/totalik9/Rus07/actions/workflows/android-ci.yml/badge.svg)](https://github.com/totalik9/Rus07/actions/workflows/android-ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/totalik9/Rus07?color=0078D7&label=Release)](https://github.com/totalik9/Rus07/releases/latest)
[![Android 13+](https://img.shields.io/badge/Android-13%2B%20(API%2033)-1E7E34.svg)](https://developer.android.com/about/versions/13)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose%20%2B%20Material%203-5B3EA8.svg)](https://kotlinlang.org)
[![CEFR](https://img.shields.io/badge/CEFR-A1%20%E2%86%92%20C1-B45309.svg)](#cefr-a1--c1-curriculum--mandatory-crossroads)
[![License: MIT](https://img.shields.io/badge/License-MIT-008272.svg)](LICENSE)

**Rus07** is a 100% offline-first Russian language mastery app for Android 13+ built with **Jetpack Compose**, **Material 3**, **Hilt**, on-device **Russian TTS (`ru-RU`)**, on-device **SpeechRecognizer**, and native **`ImageDecoder` animated GIFs**. No accounts, no subscriptions, no tracking, and zero network requirement.

> **[Download the latest APK (v2.3) from GitHub Releases →](https://github.com/totalik9/Rus07/releases/latest)**

---

## Screenshots

<p align="center">
  <img src="docs/screenshots/home.png" alt="Home Dashboard" width="31%" />
  <img src="docs/screenshots/dictionary.png" alt="3,000-Word CEFR Dictionary" width="31%" />
  <img src="docs/screenshots/exam_hub.png" alt="CEFR Mastery Exams Hub" width="31%" />
</p>
<p align="center">
  <img src="docs/screenshots/reader_c1.png" alt="Graded Reading C1" width="31%" />
  <img src="docs/screenshots/caselab.png" alt="Case and Verb Lab" width="31%" />
  <img src="docs/screenshots/exam_result.png" alt="C1 Exam Result Breakdown" width="31%" />
</p>

---

## CEFR A1 → C1 Curriculum & Mandatory Crossroads

Rus07 solves the two biggest flaws in self-study language apps — beginners skipping essential foundations, and advanced learners stuck grinding beginner flashcards — with **5 mandatory Crossroads (Перекрёстки)**:

1. **Crossroad 1 · `A1 → A2` (Survival Essentials):** Cyrillic false friends, greetings, introductions, prices, directions, time, core gender & present tense. *Unlocks A2.*
2. **Crossroad 2 · `A2 → B1` (Everyday Russian & Six Cases):** Genitive of absence, Dative needs, Prepositional vs. Accusative, Instrumental, past/future tense & basic verb aspect. *Unlocks B1.*
3. **Crossroad 3 · `B1 → B2` (Independent Speaker Gate):** Verbs of motion (`идти/ходить`, `ехать/ездить`), conditionals (`если бы`), subjunctive (`чтобы`), relative `который`, reflexives & debate connectors. *Unlocks B2.*
4. **Crossroad 4 · `B2 → C1` (Fluency, Nuance & Idioms):** Verbal adverbs (`деепричастия`), active/passive participles, impersonal dative (`пришлось`, `удалось`), annulled-result aspect & everyday idioms. *Unlocks C1.*
5. **Crossroad 5 · `C1 Summit` (Mastery Seal):** Academic connectors (`тем не менее`), Dative prepositions (`вопреки`, `согласно`), official governance (`подлежать`), modal particles (`ведь`, `неужели`), `недо-` prefixes & proverbs.

- **Beginners** study unlocked topics and pass each Crossroad (`80%+`) to advance.
- **Advanced students** can challenge Crossroads sequentially (~2 min each) from day 1 to prove zero foundational gaps and immediately unlock their real CEFR level.
- Missed essentials link directly to their exact **Lesson** and **Grammar Rule**.

---

## Core Features

- **30 Core Topics (300 Stress-Marked Phrases, A1–C1):** Stress marks (`ударе́ние`), Latin transliteration, bilingual **EN + БГ** glosses (switchable to English-only, Bulgarian-only, or Both), register tags (`Colloquial`, `Formal`, `Idiom`, `Literary`, `Proverb`), and **26 custom native GIF89a illustrations**.
- **3,000-Word CEFR Dictionary (`A1: 500 · A2: 500 · B1: 600 · B2: 700 · C1: 700`, 100% EN + БГ):**
  - `ё/е`-tolerant Russian search + **inflection-aware Bulgarian search** (`книгите → книга`, `четат → чета`, `масата → маса`) backed by BulTreeBank/CLASSLA lemmas.
  - **54 Russian↔Bulgarian False-Friend Traps (`⚠ Traps`)** and **1,058 Slavic Cognates** with contrast callouts, trap quiz distractors, and clickable WordNet **Related Words**.
  - CEFR vocabulary mastery progress bar, **To Learn / Known / Saved / Root Families** filters, and **Freq # / А–Я** sorting.
  - **377 clickable verb aspect partners (`impf ↔ pf`)** and **689 root-family linked words**.
  - **Word Inspector Sheet** with frequency rank, normal + `0.65×` slow audio, 1-tap **Known / Add to SRS**, 6-case singular noun declension preview, root-family siblings, and live contextual sentences from Rus07's lessons, dialogues & stories.
- **36 Interactive Bilingual Grammar Guides (A1–C1):** Every guide includes a **Key Pattern** cheat-sheet formula, **Watch Out · Common Mistake** callout, audio examples (normal + slow), an inline **Quick Check** micro-drill that auto-masters the rule, and 1-tap links to the **Alphabet Trainer** and **Case & Verb Lab**.
- **ТРКИ-Style CEFR Mastery Mock Exams (A1–C1):** 5 full 16-question exams (4 Vocabulary + 4 Listening + 4 Grammar + 4 Reading), live timer, 75% pass bar, section score breakdown, missed-item audio review, and earned badges on Home.
- **Graded Reading & Listening (10 Original Stories, A1–C1):** Sequential TTS playback, Immersion hide-translation mode, tap-any-word dictionary lookup, and comprehension checks.
- **Case & Verb Conjugation Lab:** 6-case Singular/Plural declension tables, Imperfective/Perfective verb conjugation pairs, and an interactive A2–C1 contextual drill.
- **Spaced Repetition (SRS), Speaking & Smart 6-Mode Quiz:** Leitner review queue, on-device Russian speaking pronunciation matcher, 2.4 s Shadowing playback, 12 roleplay dialogues (60 lines), CEFR- and morphology-aware quiz distractors (RU→EN, EN→RU, Listening, Cloze Fill-Blank, Word Builder, Cyrillic Typing), daily goals, study streaks, local reminders, and v3 JSON progress backup/restore.

---

## Installation (Android 13+)

1. Open the **[Latest Release](https://github.com/totalik9/Rus07/releases/latest)**.
2. Download **`rus07-2.3-release.apk`** (signed with APK Signature Schemes v2 + v3, ready to install directly on Android 13+ / API 33+).
3. Allow installation from your browser or file manager if prompted.
4. For the best Russian pronunciation, verify a Russian (`ru-RU`) offline voice is installed under **Settings → Russian speech → TTS settings**.

**Release Signing Certificate SHA-256:**
```text
10:5D:C5:C5:AA:10:4A:34:63:BE:0E:BC:99:55:81:F5:37:C4:81:4C:A0:97:51:6F:DD:8A:5A:CB:01:0B:73:55
```

### Release Signing (Developers)

`app/build.gradle.kts` automatically signs `assembleRelease` when either a gitignored local `keystore.properties` file or `RUS07_KEYSTORE_PATH` / `RUS07_KEYSTORE_PASSWORD` / `RUS07_KEY_ALIAS` / `RUS07_KEY_PASSWORD` environment variables are provided. Without them, release builds stay unsigned so contributors and PR CI runs build cleanly out of the box.

---

## Building from Source

### Prerequisites
- **JDK 17**
- **Android SDK Platform 35** (`compileSdk = 35`, `minSdk = 33`, `targetSdk = 35`)

### Commands
```bash
# Run all 43 unit tests (asset integrity, Crossroads progression, morphology, SRS, quizzes, Bulgarian NLP)
./gradlew testDebugUnitTest

# Run release vital lint
./gradlew lintVitalRelease

# Build Debug APK -> app/build/outputs/apk/debug/rus07-2.3-debug.apk
./gradlew assembleDebug

# Build Release APK -> app/build/outputs/apk/release/rus07-2.3-release.apk
./gradlew assembleRelease
```

---

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose (BOM `2024.11.00`), Material 3, Navigation Compose
- **Architecture & DI:** MVVM + `StateFlow`, Dagger Hilt (`2.51.1`), KSP, Kotlinx Serialization
- **Audio & Media:** Android `TextToSpeech` (`ru-RU`), `SpeechRecognizer`, Android 13+ native `ImageDecoder` / `AnimatedImageDrawable`
- **Persistence:** Offline `SharedPreferences` + versioned JSON export/import (`ProgressBackupPayload` v3)

---

## Data Attribution & License

- Application source code is licensed under the **[MIT License](LICENSE)**.
- The 3,000-word CEFR-graded dictionary (`app/src/main/assets/content/expansion/words.json`) incorporates frequency, stress, and grammatical data derived from **[OpenRussian](https://openrussian.org)** under **[CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/)**.
- Bulgarian definitions, lemmatized search metadata, Russian↔Bulgarian false-friend/cognate annotations, BG→RU grammar contrast hints, and WordNet semantic relations were compiled offline using **[BulTreeBank](https://bultreebank.org/)** / **[CLASSLA](https://github.com/clarinsi/classla)** (Institute of Information and Communication Technologies, Bulgarian Academy of Sciences — **non-commercial license**) and **BulTreeBank WordNet (BTB-WN)** (**CC BY 3.0**). Commercial redistribution of BulTreeBank-derived linguistic data requires a separate license from IICT-BAS / ИИКТ-БАН.

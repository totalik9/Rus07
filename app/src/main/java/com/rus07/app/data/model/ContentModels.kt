package com.rus07.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class CefrLevel(val code: String, val displayName: String) {
    @SerialName("A1") A1("A1", "Starter"),
    @SerialName("A2") A2("A2", "Elementary"),
    @SerialName("B1") B1("B1", "Intermediate"),
    @SerialName("B2") B2("B2", "Upper-Int"),
    @SerialName("C1") C1("C1", "Advanced");

    companion object {
        fun fromCode(code: String): CefrLevel = entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: A1
    }
}

/**
 * One core curriculum phrase. `target` is the Russian Cyrillic text that TTS speaks;
 * `stressed` optionally marks ударение with combining acute accents (`\u0301`);
 * `register` labels stylistic register (`Colloquial`, `Formal`, `Idiom`, `Literary`, `Proverb`);
 * `gif` optionally points to a bundled animated asset under `assets/gifs/`.
 */
@Serializable
data class Phrase(
    val en: String,
    val target: String,
    val stressed: String = "",
    val transliteration: String = "",
    val mp3: String = "",
    val audio: String = "",
    val bg: String = "",
    @SerialName("bg_contrast") val bgContrast: String = "",
    val register: String = "",
    val gif: String = ""
)

@Serializable
data class Lesson(
    val id: String,
    val title: String,
    val level: String = "A1",
    @SerialName("description_en") val descriptionEn: String = "",
    @SerialName("english_vocab") val englishVocab: List<String> = emptyList(),
    val gif: String = "",
    @SerialName("related_grammar_ids") val relatedGrammarIds: List<String> = emptyList(),
    val phrases: List<Phrase> = emptyList()
) {
    val cefr: CefrLevel get() = CefrLevel.fromCode(level)
}

@Serializable
data class LanguagePack(
    val version: Int = 1,
    val language: String,
    @SerialName("native_language") val nativeLanguage: String = "en",
    val source: String = "",
    @SerialName("lesson_count") val lessonCount: Int = 0,
    @SerialName("audio_base_url") val audioBaseUrl: String = "",
    val lessons: List<Lesson> = emptyList()
) {
    fun byLevel(): Map<CefrLevel, List<Lesson>> =
        CefrLevel.entries.associateWith { level -> lessons.filter { it.cefr == level } }

    fun allPhrases(): List<Phrase> = lessons.flatMap { it.phrases }
}

/**
 * One high-frequency CEFR-graded Russian dictionary word (3,000 words A1-C1)
 * from assets/content/expansion/words.json.
 */
@Serializable
data class WordEntry(
    val en: String,
    val target: String,
    val stressed: String = "",
    val transliteration: String = "",
    val ipa: String = "",
    val pos: String = "",
    val level: Int = 0,
    val cefr: String = "A1",
    @SerialName("grammar_note") val grammarNote: String = "",
    @SerialName("root_family") val rootFamily: String = "",
    @SerialName("definition_bg") val definitionBg: String = "",
    val example: String = "",
    @SerialName("bg_lemmas") val bgLemmas: List<String> = emptyList(),
    @SerialName("cognate_kind") val cognateKind: String = "",
    @SerialName("bg_trap_en") val bgTrapEn: String = "",
    @SerialName("bg_trap_bg") val bgTrapBg: String = "",
    @SerialName("bg_contrast_note") val bgContrastNote: String = "",
    @SerialName("semantic_neighbors") val semanticNeighbors: List<String> = emptyList()
) {
    val cefrLevel: CefrLevel get() = CefrLevel.fromCode(cefr)
    val isFalseFriend: Boolean get() = cognateKind == "false_friend"
    val isCognate: Boolean get() = cognateKind == "cognate"
}

/**
 * One everyday or advanced dialogue line from assets/content/expansion/phrases.json.
 */
@Serializable
data class PhraseEntry(
    val en: String,
    val target: String,
    val stressed: String = "",
    val transliteration: String = "",
    val bg: String = "",
    @SerialName("bg_contrast") val bgContrast: String = "",
    val speaker: String = "",
    val level: String = "A1",
    val lesson: Int = 0
) {
    val cefr: CefrLevel get() = CefrLevel.fromCode(level)
}

@Serializable
data class GrammarExample(
    val ru: String,
    val stressed: String = "",
    val ipa: String,
    val bg: String,
    val en: String = ""
)

@Serializable
data class GrammarQuickCheck(
    @SerialName("prompt_en") val promptEn: String,
    @SerialName("prompt_bg") val promptBg: String = "",
    @SerialName("sentence_ru") val sentenceRu: String,
    @SerialName("sentence_stressed") val sentenceStressed: String = "",
    @SerialName("audio_text") val audioText: String = "",
    val options: List<String> = emptyList(),
    @SerialName("correct_option") val correctOption: String,
    @SerialName("explanation_en") val explanationEn: String = "",
    @SerialName("explanation_bg") val explanationBg: String = ""
)

@Serializable
data class GrammarSection(
    val id: String,
    val title: String,
    @SerialName("title_en") val titleEn: String = "",
    val level: String = "A1",
    val body: String,
    @SerialName("body_en") val bodyEn: String = "",
    val gif: String = "",
    val pattern: String = "",
    @SerialName("pitfall_en") val pitfallEn: String = "",
    @SerialName("pitfall_bg") val pitfallBg: String = "",
    @SerialName("quick_check") val quickCheck: GrammarQuickCheck? = null,
    val examples: List<GrammarExample> = emptyList()
) {
    val cefr: CefrLevel get() = CefrLevel.fromCode(level)
}

@Serializable
data class GrammarPack(
    val version: Int = 1,
    val language: String = "Russian",
    @SerialName("native_language") val nativeLanguage: String = "bg",
    val level: String = "A1-C1",
    val title: String = "Руска граматика A1–C1",
    val source: String = "",
    val sections: List<GrammarSection> = emptyList()
)

@Serializable
data class ReadingSentence(
    val ru: String,
    val stressed: String = "",
    val en: String,
    val bg: String = "",
    @SerialName("bg_contrast") val bgContrast: String = ""
)

@Serializable
data class ReadingQuestion(
    val question: String,
    val options: List<String> = emptyList(),
    @SerialName("correct_index") val correctIndex: Int = 0
)

@Serializable
data class GradedReading(
    val id: String,
    val level: String = "A1",
    val title: String,
    @SerialName("title_en") val titleEn: String = "",
    @SerialName("summary_en") val summaryEn: String = "",
    @SerialName("summary_bg") val summaryBg: String = "",
    val gif: String = "",
    val sentences: List<ReadingSentence> = emptyList(),
    val questions: List<ReadingQuestion> = emptyList()
) {
    val cefr: CefrLevel get() = CefrLevel.fromCode(level)
}

@Serializable
enum class CrossroadChallengeKind(val label: String) {
    @SerialName("WORD") WORD("Essential Word"),
    @SerialName("PHRASE") PHRASE("Essential Phrase"),
    @SerialName("SENTENCE") SENTENCE("Essential Sentence"),
    @SerialName("LISTENING") LISTENING("Listening Check")
}

/**
 * One mandatory essential Russian item inside a CEFR Crossroad pit stop.
 */
@Serializable
data class CrossroadChallenge(
    val id: String,
    val kind: CrossroadChallengeKind,
    @SerialName("prompt_ru") val promptRu: String = "",
    @SerialName("prompt_stressed") val promptStressed: String = "",
    @SerialName("prompt_en") val promptEn: String = "",
    @SerialName("prompt_bg") val promptBg: String = "",
    @SerialName("audio_text") val audioText: String,
    val options: List<String>,
    @SerialName("correct_option") val correctOption: String,
    @SerialName("essential_note_en") val essentialNoteEn: String,
    @SerialName("essential_note_bg") val essentialNoteBg: String,
    @SerialName("related_lesson_id") val relatedLessonId: String,
    @SerialName("related_grammar_id") val relatedGrammarId: String
)

/**
 * A mandatory pit stop ("Crossroad") between two CEFR levels.
 * Learners (including advanced students testing up) must pass each Crossroad sequentially
 * to unlock the next CEFR level.
 */
@Serializable
data class CrossroadCheckpoint(
    val id: String,
    val order: Int,
    @SerialName("from_level") val fromLevel: String,
    @SerialName("unlocks_level") val unlocksLevel: String? = null,
    val title: String,
    @SerialName("title_ru") val titleRu: String,
    @SerialName("subtitle_en") val subtitleEn: String,
    @SerialName("subtitle_bg") val subtitleBg: String,
    @SerialName("pass_threshold_percent") val passThresholdPercent: Int = 80,
    val essentials: List<String> = emptyList(),
    val challenges: List<CrossroadChallenge> = emptyList()
) {
    val sourceCefr: CefrLevel get() = CefrLevel.fromCode(fromLevel)
    val unlocksCefr: CefrLevel? get() = unlocksLevel?.takeIf { it.isNotBlank() }?.let { CefrLevel.fromCode(it) }
}

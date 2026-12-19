package com.rus07.app.ui.screens.quiz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rus07.app.audio.AudioEngine
import com.rus07.app.data.ContentRepository
import com.rus07.app.data.CrossroadProgression
import com.rus07.app.data.ExpansionRepository
import com.rus07.app.data.LessonProgression
import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.NextLessonStep
import com.rus07.app.data.SpeechSpeed
import com.rus07.app.data.UserProgressRepository
import com.rus07.app.data.model.CefrLevel
import com.rus07.app.data.model.Lesson
import com.rus07.app.data.model.Phrase
import com.rus07.app.ui.util.RussianText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.abs
import kotlin.random.Random

enum class QuizMode(val label: String, val description: String) {
    RU_TO_EN("RU → EN", "Read & hear Russian, pick English"),
    EN_TO_RU("EN → RU", "Read English, pick Russian Cyrillic"),
    LISTENING("Listening", "Hear Russian audio first, pick English"),
    CLOZE("Fill Blank", "Complete the missing Russian word in context"),
    WORD_BUILDER("Word Builder", "Tap scrambled Russian tiles in order"),
    TYPING("Typing", "Type the Russian Cyrillic answer")
}

enum class QuizScope(val label: String) {
    ALL("All"),
    A1("A1"),
    A2("A2"),
    B1("B1"),
    B2("B2"),
    C1("C1"),
    SAVED("Saved")
}

data class TaggedQuizItem(
    val phrase: Phrase,
    val level: CefrLevel,
    val pos: String = "",
    val exampleSentence: String = "",
    val bgTrapEn: String = "",
    val bgTrapBg: String = "",
    val bgContrastNote: String = "",
    val semanticNeighbors: List<String> = emptyList()
)

data class QuizQuestion(
    val phrase: Phrase,
    val prompt: String,
    val correctOption: String,
    val options: List<String>,
    val mode: QuizMode,
    val expectedTiles: List<String> = emptyList(),
    val scrambledTiles: List<String> = emptyList(),
    val audioTarget: String = phrase.target,
    val trapOption: String? = null,
    val trapExplanation: String = ""
)

data class QuizMistake(
    val phrase: Phrase,
    val chosen: String,
    val expected: String
)

data class QuizState(
    val isLoading: Boolean = true,
    val mode: QuizMode = QuizMode.RU_TO_EN,
    val scope: QuizScope = QuizScope.ALL,
    val lessonId: String? = null,
    val lessonTitle: String? = null,
    val nextStep: NextLessonStep? = null,
    val questions: List<QuizQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val correctCount: Int = 0,
    val currentStreak: Int = 0,
    val selectedAnswer: String? = null,
    val selectedAnswerCorrect: Boolean? = null,
    val finished: Boolean = false,
    val mistakes: List<QuizMistake> = emptyList(),
    val showTransliteration: Boolean = true,
    val showStressMarks: Boolean = true,
    val nativeLanguageMode: NativeLanguageMode = NativeLanguageMode.BOTH,
    val bestQuizPercent: Int = 0,
    val playingText: String? = null
) {
    val currentQuestion: QuizQuestion? get() = questions.getOrNull(currentIndex)
    val totalQuestions: Int get() = questions.size
    val scorePercent: Int get() = if (totalQuestions > 0) (correctCount * 100 / totalQuestions) else 0
}

/**
 * Smart CEFR-calibrated quiz generator:
 * - Pulls distractors from the SAME CEFR level (and same POS / morphological ending for Cloze!)
 * - Prevents A1 words like "снег" or "Открыто" from showing up as dead-giveaway distractors in B2/C1 quizzes.
 */
object QuizGenerator {
    fun buildTiles(target: String, distractorPool: List<Phrase>, random: Random): Pair<List<String>, List<String>> {
        val cleaned = RussianText.stripStress(target)
            .replace("…", "")
            .replace("?", "")
            .replace("!", "")
            .replace(".", "")
            .replace(",", "")
            .trim()
        val words = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }

        val expected = if (words.size >= 2) {
            words
        } else {
            val w = words.firstOrNull().orEmpty()
            if (w.length <= 3) {
                listOf(w)
            } else {
                val chunkSize = if (w.length >= 7) 3 else 2
                w.chunked(chunkSize)
            }
        }

        val extraTiles = if (words.size >= 2) {
            distractorPool
                .flatMap { p ->
                    RussianText.stripStress(p.target)
                        .replace(Regex("[…?!.,]"), "")
                        .split(Regex("\\s+"))
                }
                .filter { it.length >= 2 && it !in expected }
                .distinct()
                .shuffled(random)
                .take(2)
        } else {
            distractorPool
                .map { RussianText.stripStress(it.target).take(2) }
                .filter { it.length == 2 && it !in expected }
                .distinct()
                .shuffled(random)
                .take(2)
        }

        val combined = (expected + extraTiles).shuffled(random)
        return expected to combined
    }

    fun isTypedAnswerCorrect(expectedTarget: String, typedInput: String): Boolean {
        val exp = RussianText.normalizeForMatch(expectedTarget)
        val got = RussianText.normalizeForMatch(typedInput)
        return exp.isNotEmpty() && exp == got
    }

    /**
     * Backward-compatible untagged entry point.
     */
    fun generate(
        sourcePhrases: List<Phrase>,
        distractorPool: List<Phrase>,
        mode: QuizMode,
        count: Int = 10,
        random: Random = Random.Default,
        nativeLanguageMode: NativeLanguageMode = NativeLanguageMode.BOTH
    ): List<QuizQuestion> {
        val taggedSource = sourcePhrases.map { TaggedQuizItem(it, CefrLevel.A1) }
        val taggedPool = distractorPool.map { TaggedQuizItem(it, CefrLevel.A1) }
        return generateTagged(taggedSource, taggedPool, mode, count, random, nativeLanguageMode)
    }

    /**
     * CEFR- and morphology-aware generator: prioritizes same-level, same-POS, and
     * same-ending Russian distractors so difficulty matches the learner's CEFR level.
     */
    fun generateTagged(
        sourceItems: List<TaggedQuizItem>,
        distractorPool: List<TaggedQuizItem>,
        mode: QuizMode,
        count: Int = 10,
        random: Random = Random.Default,
        nativeLanguageMode: NativeLanguageMode = NativeLanguageMode.BOTH
    ): List<QuizQuestion> {
        fun meaningOf(p: Phrase): String =
            RussianText.primaryTranslation(p.en, p.bg, nativeLanguageMode)

        val validSource = sourceItems
            .filter { meaningOf(it.phrase).isNotBlank() && it.phrase.target.isNotBlank() }
            .distinctBy { it.phrase.target }
        if (validSource.isEmpty()) return emptyList()

        val validPool = (distractorPool + validSource)
            .filter { meaningOf(it.phrase).isNotBlank() && it.phrase.target.isNotBlank() }
        val poolByTarget = validPool.associateBy { it.phrase.target.lowercase() }

        val chosen = validSource.shuffled(random).take(count)
        return chosen.map { item ->
            val phrase = item.phrase
            // Prioritize same CEFR level -> adjacent CEFR level -> full pool
            val sameLevelPool = validPool.filter { it.level == item.level }
            val nearLevelPool = validPool.filter { abs(it.level.ordinal - item.level.ordinal) == 1 }
            val prioritizedItems = sameLevelPool.shuffled(random) +
                nearLevelPool.shuffled(random) +
                validPool.filter { abs(it.level.ordinal - item.level.ordinal) > 1 }.shuffled(random)

            if (mode == QuizMode.CLOZE) {
                val targetTokens = RussianText.extractCyrillicWords(phrase.target)
                val exampleTokens = RussianText.extractCyrillicWords(item.exampleSentence)
                val useExample = targetTokens.size < 2 && exampleTokens.size >= 2
                val clozeSource = if (useExample) item.exampleSentence else phrase.target
                val words = if (useExample) exampleTokens else targetTokens
                val targetWord = if (useExample) {
                    val normLemma = RussianText.normalizeForMatch(phrase.target)
                    val stem = if (normLemma.length >= 4) normLemma.dropLast(1) else normLemma
                    words.firstOrNull { RussianText.normalizeForMatch(it).startsWith(stem) }
                        ?: words.maxByOrNull { it.length }
                        ?: clozeSource
                } else {
                    words.maxByOrNull { it.length } ?: phrase.target
                }
                val targetLow = targetWord.lowercase()
                val suffix2 = targetLow.takeLast(2)
                val blanked = RussianText.stripStress(clozeSource).replaceFirst(targetWord, "_____")

                // Rank same-level candidate words by Russian morphological ending & length match
                fun extractCandidates(pool: List<TaggedQuizItem>): List<String> {
                    return pool
                        .flatMap { cand ->
                            val text = if (cand.exampleSentence.isNotBlank()) cand.exampleSentence else cand.phrase.target
                            RussianText.extractCyrillicWords(text)
                        }
                        .filter { w ->
                            w.length >= 3 && !w.equals(targetWord, ignoreCase = true)
                        }
                        .distinctBy { it.lowercase() }
                        .sortedWith(
                            compareByDescending<String> { it.lowercase().endsWith(suffix2) }
                                .thenBy { abs(it.length - targetWord.length) }
                        )
                }

                val sameLevelWords = extractCandidates(sameLevelPool)
                val nearLevelWords = extractCandidates(nearLevelPool)
                val fallbackWords = extractCandidates(validPool)

                // Pick from top morphological matches in the same CEFR tier (with slight randomness among top 12)
                val distractors = mutableListOf<String>()
                for (tier in listOf(sameLevelWords, nearLevelWords, fallbackWords)) {
                    val topSlice = tier.take(12).shuffled(random) + tier.drop(12).shuffled(random)
                    for (cand in topSlice) {
                        if (distractors.size >= 3) break
                        if (cand.lowercase() != targetLow && distractors.none { it.equals(cand, ignoreCase = true) }) {
                            distractors.add(cand)
                        }
                    }
                    if (distractors.size >= 3) break
                }

                val opts = (distractors + targetWord).shuffled(random)
                QuizQuestion(
                    phrase = phrase,
                    prompt = blanked,
                    correctOption = targetWord,
                    options = opts,
                    mode = mode,
                    audioTarget = clozeSource,
                    trapExplanation = if (nativeLanguageMode != NativeLanguageMode.ENGLISH) item.bgContrastNote else ""
                )
            } else {
                val meaning = meaningOf(phrase)
                val correct = when (mode) {
                    QuizMode.RU_TO_EN, QuizMode.LISTENING -> meaning
                    QuizMode.EN_TO_RU, QuizMode.WORD_BUILDER, QuizMode.TYPING, QuizMode.CLOZE -> phrase.target
                }
                val prompt = when (mode) {
                    QuizMode.RU_TO_EN, QuizMode.LISTENING -> phrase.target
                    QuizMode.EN_TO_RU, QuizMode.WORD_BUILDER, QuizMode.TYPING, QuizMode.CLOZE -> meaning
                }

                // 1. False-friend trap distractor (deliberately tests RU<->BG lookalike traps)
                val trapCandidate: String? = if (
                    nativeLanguageMode != NativeLanguageMode.ENGLISH &&
                    item.bgContrastNote.isNotBlank() &&
                    (mode == QuizMode.RU_TO_EN || mode == QuizMode.LISTENING)
                ) {
                    val rawTrap = if (nativeLanguageMode == NativeLanguageMode.BULGARIAN) {
                        item.bgTrapBg.ifBlank { item.bgTrapEn }
                    } else {
                        item.bgTrapEn.ifBlank { item.bgTrapBg }
                    }
                    rawTrap.takeIf { it.isNotBlank() && !it.equals(correct, ignoreCase = true) }
                } else {
                    null
                }

                // 2. BulTreeBank / WordNet 3.0 semantic neighbors first, then same POS + CEFR, then fallback
                val semanticItems = item.semanticNeighbors
                    .mapNotNull { nb -> poolByTarget[nb.lowercase()] }
                    .shuffled(random)
                val posFirstPool = if (item.pos.isNotBlank()) {
                    semanticItems + sameLevelPool.filter { it.pos == item.pos }.shuffled(random) + prioritizedItems
                } else {
                    semanticItems + prioritizedItems
                }

                val distractors = buildList {
                    if (trapCandidate != null) add(trapCandidate)
                    for (candidate in posFirstPool) {
                        if (size >= 3) break
                        val value = when (mode) {
                            QuizMode.RU_TO_EN, QuizMode.LISTENING -> meaningOf(candidate.phrase)
                            QuizMode.EN_TO_RU, QuizMode.WORD_BUILDER, QuizMode.TYPING, QuizMode.CLOZE -> candidate.phrase.target
                        }
                        if (value != correct && none { it.equals(value, ignoreCase = true) }) {
                            add(value)
                        }
                    }
                }

                val options = (distractors + correct).shuffled(random)
                val (expectedTiles, scrambledTiles) = if (mode == QuizMode.WORD_BUILDER) {
                    val sameLevelPhrases = (sameLevelPool.ifEmpty { validPool }).map { it.phrase }
                    buildTiles(phrase.target, sameLevelPhrases, random)
                } else {
                    emptyList<String>() to emptyList()
                }

                QuizQuestion(
                    phrase = phrase,
                    prompt = prompt,
                    correctOption = correct,
                    options = options,
                    mode = mode,
                    expectedTiles = expectedTiles,
                    scrambledTiles = scrambledTiles,
                    trapOption = trapCandidate,
                    trapExplanation = if (nativeLanguageMode != NativeLanguageMode.ENGLISH) {
                        item.bgContrastNote.ifBlank { phrase.bgContrast }
                    } else {
                        ""
                    }
                )
            }
        }
    }
}

@HiltViewModel
class QuizViewModel @Inject constructor(
    private val repo: ContentRepository,
    private val expansionRepo: ExpansionRepository,
    private val progressRepo: UserProgressRepository,
    private val audio: AudioEngine
) : ViewModel() {

    private val internalState = MutableStateFlow(QuizState())
    private val loadedLessons = MutableStateFlow<List<Lesson>>(emptyList())
    private val correctTargets = mutableListOf<String>()
    private val missedTargets = mutableListOf<String>()
    private var activeLessonId: String? = null
    private var activeDictLevel: String? = null

    val state: StateFlow<QuizState> = combine(
        internalState,
        loadedLessons,
        progressRepo.progress,
        audio.playingText
    ) { quiz, lessons, progress, playingText ->
        val nextStep = quiz.lessonId?.let { id ->
            LessonProgression.nextStepAfter(
                allLessons = lessons,
                currentLessonId = id,
                masteredPhrases = progress.masteredPhrases,
                passedCrossroads = progress.passedCrossroads
            )
        }
        quiz.copy(
            nextStep = nextStep,
            showTransliteration = progress.showTransliteration,
            showStressMarks = progress.showStressMarks,
            nativeLanguageMode = progress.nativeLanguageMode,
            bestQuizPercent = progress.bestQuizPercent,
            playingText = playingText
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = QuizState()
    )

    fun initialize(lessonId: String?, dictLevel: String? = null) {
        if (!internalState.value.isLoading && activeLessonId == lessonId && activeDictLevel == dictLevel) return
        activeLessonId = lessonId
        activeDictLevel = dictLevel
        val initialScope = dictLevel?.let { code ->
            QuizScope.entries.firstOrNull { it.name.equals(code, ignoreCase = true) }
        } ?: internalState.value.scope
        startNewQuiz(
            mode = internalState.value.mode,
            scope = initialScope,
            lessonId = lessonId,
            dictLevel = dictLevel
        )
    }

    fun selectMode(mode: QuizMode) {
        if (mode == internalState.value.mode && !internalState.value.finished) return
        startNewQuiz(mode = mode, scope = internalState.value.scope, lessonId = activeLessonId, dictLevel = activeDictLevel)
    }

    fun selectScope(scope: QuizScope) {
        activeLessonId = null
        activeDictLevel = null
        startNewQuiz(mode = internalState.value.mode, scope = scope, lessonId = null, dictLevel = null)
    }

    fun startNewQuiz(
        mode: QuizMode = internalState.value.mode,
        scope: QuizScope = internalState.value.scope,
        lessonId: String? = activeLessonId,
        dictLevel: String? = activeDictLevel,
        customItems: List<TaggedQuizItem>? = null,
        customTitle: String? = null
    ) {
        audio.stop()
        correctTargets.clear()
        missedTargets.clear()
        viewModelScope.launch {
            val pack = repo.packAsync()
            loadedLessons.value = pack.lessons
            val allLessonTagged = pack.lessons.flatMap { l ->
                l.phrases.map { p -> TaggedQuizItem(phrase = p, level = l.cefr) }
            }
            val lesson = lessonId?.let { id -> pack.lessons.firstOrNull { it.id == id } }
            val progress = progressRepo.progress.value
            val bookmarks = progress.bookmarkedItems
            val needsDictionary = customItems != null ||
                dictLevel != null ||
                (scope == QuizScope.SAVED && lesson == null)

            val dictTagged = if (needsDictionary) {
                runCatching { expansionRepo.wordsAsync() }.getOrDefault(emptyList()).map { w ->
                    TaggedQuizItem(
                        phrase = Phrase(
                            en = w.en,
                            target = w.target,
                            stressed = w.stressed,
                            transliteration = w.transliteration,
                            bg = w.definitionBg,
                            bgContrast = w.bgContrastNote,
                            register = w.cefr
                        ),
                        level = w.cefrLevel,
                        pos = w.pos,
                        exampleSentence = w.example,
                        bgTrapEn = w.bgTrapEn,
                        bgTrapBg = w.bgTrapBg,
                        bgContrastNote = w.bgContrastNote,
                        semanticNeighbors = w.semanticNeighbors
                    )
                }
            } else {
                emptyList()
            }

            val savedExpandedPool = if (scope == QuizScope.SAVED && customItems == null && lesson == null && dictLevel == null) {
                val dialogueTagged = runCatching { expansionRepo.phrasesAsync() }.getOrDefault(emptyList())
                    .filter { it.target in bookmarks }
                    .map {
                        TaggedQuizItem(
                            phrase = Phrase(
                                en = it.en,
                                target = it.target,
                                stressed = it.stressed,
                                transliteration = it.transliteration,
                                bg = it.bg
                            ),
                            level = it.cefr
                        )
                    }
                (allLessonTagged.filter { it.phrase.target in bookmarks } +
                    dialogueTagged +
                    dictTagged.filter { it.phrase.target in bookmarks })
                    .distinctBy { it.phrase.target }
            } else {
                emptyList()
            }

            val unlockedLessonTagged = allLessonTagged
                .filter { CrossroadProgression.isLevelUnlocked(it.level, progress.passedCrossroads) }
                .ifEmpty { allLessonTagged }

            val (source, distractorPool, title) = when {
                customItems != null -> Triple(customItems, allLessonTagged + dictTagged, customTitle)
                dictLevel != null -> {
                    val filteredDict = if (dictLevel.equals("ALL", ignoreCase = true)) {
                        dictTagged
                    } else {
                        dictTagged.filter { it.level.code.equals(dictLevel, ignoreCase = true) }
                    }
                    // For Cloze mode on single-word dictionary items, prefer entries with real example
                    // sentences (or fall back to same-level curriculum phrases) so prompts have context.
                    val clozeSource = if (mode == QuizMode.CLOZE) {
                        val withExamples = filteredDict.filter {
                            RussianText.extractCyrillicWords(it.exampleSentence).size >= 2
                        }
                        when {
                            withExamples.isNotEmpty() -> withExamples
                            dictLevel.equals("ALL", ignoreCase = true) -> unlockedLessonTagged
                            else -> allLessonTagged.filter { it.level.code.equals(dictLevel, ignoreCase = true) }
                                .ifEmpty { filteredDict }
                        }
                    } else {
                        filteredDict
                    }
                    val pool = if (mode == QuizMode.CLOZE && clozeSource !== filteredDict) {
                        allLessonTagged + filteredDict
                    } else {
                        filteredDict.ifEmpty { dictTagged }
                    }
                    Triple(
                        clozeSource,
                        pool,
                        "Dictionary · ${if (dictLevel.equals("ALL", true)) "A1–C1" else dictLevel}"
                    )
                }
                lesson != null -> Triple(
                    lesson.phrases.map { TaggedQuizItem(it, lesson.cefr) },
                    allLessonTagged,
                    lesson.title
                )
                scope == QuizScope.A1 -> Triple(allLessonTagged.filter { it.level == CefrLevel.A1 }, allLessonTagged, null)
                scope == QuizScope.A2 -> Triple(allLessonTagged.filter { it.level == CefrLevel.A2 }, allLessonTagged, null)
                scope == QuizScope.B1 -> Triple(allLessonTagged.filter { it.level == CefrLevel.B1 }, allLessonTagged, null)
                scope == QuizScope.B2 -> Triple(allLessonTagged.filter { it.level == CefrLevel.B2 }, allLessonTagged, null)
                scope == QuizScope.C1 -> Triple(allLessonTagged.filter { it.level == CefrLevel.C1 }, allLessonTagged, null)
                scope == QuizScope.SAVED -> Triple(savedExpandedPool, allLessonTagged + savedExpandedPool, null)
                else -> Triple(unlockedLessonTagged, allLessonTagged, null)
            }

            val questions = QuizGenerator.generateTagged(
                sourceItems = source,
                distractorPool = distractorPool,
                mode = mode,
                count = if (customItems != null) customItems.size else 10,
                nativeLanguageMode = progress.nativeLanguageMode
            )
            internalState.value = QuizState(
                isLoading = false,
                mode = mode,
                scope = scope,
                lessonId = lesson?.id ?: activeLessonId,
                lessonTitle = title,
                questions = questions
            )
            if (mode == QuizMode.LISTENING) {
                questions.firstOrNull()?.let { audio.playTargetLanguage(it.phrase.target) }
            }
        }
    }

    fun retryMissed() {
        val missedItems = internalState.value.mistakes
            .map { it.phrase }
            .distinctBy { it.target }
            .map { TaggedQuizItem(it, CefrLevel.fromCode(it.register.ifBlank { "A1" })) }
        if (missedItems.isEmpty()) {
            startNewQuiz()
        } else {
            startNewQuiz(
                mode = internalState.value.mode,
                scope = internalState.value.scope,
                lessonId = null,
                dictLevel = null,
                customItems = missedItems,
                customTitle = "Retry missed (${missedItems.size})"
            )
        }
    }

    fun answer(option: String) {
        val s = internalState.value
        val q = s.currentQuestion ?: return
        if (s.finished || s.selectedAnswer != null) return
        val correct = option == q.correctOption
        recordOutcome(s, q, chosen = option, correct = correct)
    }

    fun submitWordBuilder(selectedTiles: List<String>) {
        val s = internalState.value
        val q = s.currentQuestion ?: return
        if (s.finished || s.selectedAnswer != null) return
        val joined = if (q.phrase.target.contains(" ")) {
            selectedTiles.joinToString(" ")
        } else {
            selectedTiles.joinToString("")
        }
        val correct = selectedTiles == q.expectedTiles ||
            QuizGenerator.isTypedAnswerCorrect(q.phrase.target, joined)
        recordOutcome(s, q, chosen = joined.ifBlank { "(empty)" }, correct = correct)
    }

    fun submitTypedAnswer(typed: String) {
        val s = internalState.value
        val q = s.currentQuestion ?: return
        if (s.finished || s.selectedAnswer != null) return
        val correct = QuizGenerator.isTypedAnswerCorrect(q.phrase.target, typed)
        recordOutcome(s, q, chosen = typed.trim().ifBlank { "(empty)" }, correct = correct)
    }

    private fun recordOutcome(s: QuizState, q: QuizQuestion, chosen: String, correct: Boolean) {
        if (correct) {
            correctTargets.add(q.phrase.target)
        } else {
            missedTargets.add(q.phrase.target)
        }
        val nextMistakes = if (correct) {
            s.mistakes
        } else {
            s.mistakes + QuizMistake(phrase = q.phrase, chosen = chosen, expected = q.correctOption)
        }
        internalState.value = s.copy(
            selectedAnswer = chosen,
            selectedAnswerCorrect = correct,
            correctCount = s.correctCount + if (correct) 1 else 0,
            currentStreak = if (correct) s.currentStreak + 1 else 0,
            mistakes = nextMistakes
        )
    }

    fun next() {
        val s = internalState.value
        val nextIdx = s.currentIndex + 1
        if (nextIdx >= s.questions.size) {
            val pct = if (s.questions.isNotEmpty()) (s.correctCount * 100 / s.questions.size) else 0
            progressRepo.recordQuizCompleted(
                scorePercent = pct,
                correctlyAnsweredTargets = correctTargets.toList(),
                missedTargets = missedTargets.toList()
            )
            audio.stop()
            internalState.value = s.copy(finished = true, selectedAnswer = null, selectedAnswerCorrect = null)
        } else {
            val nextQuestion = s.questions[nextIdx]
            internalState.value = s.copy(
                currentIndex = nextIdx,
                selectedAnswer = null,
                selectedAnswerCorrect = null
            )
            if (s.mode == QuizMode.LISTENING) {
                audio.playTargetLanguage(nextQuestion.phrase.target)
            }
        }
    }

    fun speak(text: String) = audio.togglePlay(text)
    fun speakSlow(text: String) = audio.playTargetLanguage(text, rateOverride = SpeechSpeed.SLOW.rate)
    fun stopAudio() = audio.stop()
}

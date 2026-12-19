package com.rus07.app.ui.screens.exam

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rus07.app.audio.AudioEngine
import com.rus07.app.data.ContentRepository
import com.rus07.app.data.CrossroadProgression
import com.rus07.app.data.ExpansionRepository
import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.SpeechSpeed
import com.rus07.app.data.UserProgressRepository
import com.rus07.app.data.model.CefrLevel
import com.rus07.app.data.model.GradedReading
import com.rus07.app.data.model.Lesson
import com.rus07.app.data.model.WordEntry
import com.rus07.app.ui.components.AnimatedGifView
import com.rus07.app.ui.components.LevelBadge
import com.rus07.app.ui.components.TileShape
import com.rus07.app.ui.theme.RusColors
import com.rus07.app.ui.theme.RusRoyalGold
import com.rus07.app.ui.theme.RusTealAccent
import com.rus07.app.ui.theme.RusViolet
import com.rus07.app.ui.util.LangType
import com.rus07.app.ui.util.RussianText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.random.Random

enum class ExamSection(val label: String) {
    VOCABULARY("Vocabulary"),
    LISTENING("Listening"),
    GRAMMAR("Grammar"),
    READING("Reading")
}

data class ExamQuestion(
    val id: String,
    val section: ExamSection,
    val prompt: String,
    val subtitle: String = "",
    val passageTitle: String = "",
    val passageText: String = "",
    val audioText: String = "",
    val options: List<String>,
    val correctOption: String,
    val explanation: String = ""
)

data class ExamMistake(
    val question: ExamQuestion,
    val chosen: String
)

/**
 * Pure TRKI/CEFR exam builder (16 questions per level across 4 sections:
 * 4 Vocabulary + 4 Listening + 4 Grammar + 4 Reading). 75% (12/16) required to pass.
 */
object ExamGenerator {
    const val PASS_THRESHOLD_PERCENT = 75

    private val grammarBank: Map<CefrLevel, List<ExamQuestion>> = mapOf(
        CefrLevel.A1 to listOf(
            ExamQuestion("g_a1_1", ExamSection.GRAMMAR, "Э́то ___ кни́га.", "Choose the right possessive pronoun", audioText = "Это моя книга.", options = listOf("мой", "моя́", "моё", "мои́"), correctOption = "моя́", explanation = "«Кни́га» — женский род (feminine) → моя́."),
            ExamQuestion("g_a1_2", ExamSection.GRAMMAR, "___ зову́т Ива́н.", "Introducing your name", audioText = "Меня зовут Иван.", options = listOf("Я", "Меня́", "Мне", "Мной"), correctOption = "Меня́", explanation = "Конструкция «Меня́ зову́т…» использует винительный падеж."),
            ExamQuestion("g_a1_3", ExamSection.GRAMMAR, "Одна́ кни́га, две ___.", "Plural / Genitive after 2", audioText = "Одна книга, две книги.", options = listOf("кни́га", "кни́ги", "книг", "кни́гу"), correctOption = "кни́ги", explanation = "После 2, 3, 4 идёт родительный падеж ед.ч.: две кни́ги."),
            ExamQuestion("g_a1_4", ExamSection.GRAMMAR, "Я ___ по-ру́сски.", "Present tense 1st person singular", audioText = "Я говорю по-русски.", options = listOf("говори́ть", "говорю́", "говори́шь", "говоря́т"), correctOption = "говорю́", explanation = "Для «я» глагол говори́ть имеет форму «говорю́».")
        ),
        CefrLevel.A2 to listOf(
            ExamQuestion("g_a2_1", ExamSection.GRAMMAR, "У меня́ нет ___ (вода́).", "Genitive after нет", audioText = "У меня нет воды.", options = listOf("вода́", "во́ду", "воды́", "водо́й"), correctOption = "воды́", explanation = "После «нет» всегда́ идёт родительный падеж: вода́ → воды́."),
            ExamQuestion("g_a2_2", ExamSection.GRAMMAR, "Я живу́ в ___ (Москва́).", "Prepositional case for location", audioText = "Я живу в Москве.", options = listOf("Москва́", "Москву́", "Москве́", "Москво́й"), correctOption = "Москве́", explanation = "Местоположение (где?) требует предложного падежа: в Москве́."),
            ExamQuestion("g_a2_3", ExamSection.GRAMMAR, "Я иду́ в кино́ с ___ (друг).", "Instrumental after с", audioText = "Я иду в кино с другом.", options = listOf("друг", "дру́га", "дру́гу", "дру́гом"), correctOption = "дру́гом", explanation = "Предлог «с» (with) требует творительного падежа: с дру́гом."),
            ExamQuestion("g_a2_4", ExamSection.GRAMMAR, "Вчера́ она́ ___ до́ма.", "Past tense feminine", audioText = "Вчера она была дома.", options = listOf("был", "была́", "бы́ло", "бы́ли"), correctOption = "была́", explanation = "В прошедшем времени глагол согласуется по роду: она́ была́.")
        ),
        CefrLevel.B1 to listOf(
            ExamQuestion("g_b1_1", ExamSection.GRAMMAR, "Я хожу́ на рабо́ту ка́ждый день, а сейча́с я ___ в парк.", "Unidirectional vs. multidirectional motion", audioText = "Сейчас я иду в парк.", options = listOf("хожу́", "иду́", "ходи́л", "е́зжу"), correctOption = "иду́", explanation = "Движение в одном направлении прямо сейчас → иду́."),
            ExamQuestion("g_b1_2", ExamSection.GRAMMAR, "Е́сли бы у меня́ ___ вре́мя, я бы пришёл.", "Conditional mood with бы", audioText = "Если бы у меня было время, я бы пришёл.", options = listOf("есть", "бу́дет", "бы́ло", "быть"), correctOption = "бы́ло", explanation = "Условное наклонение: е́сли бы + прошедшее время (бы́ло)."),
            ExamQuestion("g_b1_3", ExamSection.GRAMMAR, "Вот кни́га, ___ я давно́ иска́л.", "Relative pronoun который", audioText = "Вот книга, которую я давно искал.", options = listOf("кото́рый", "кото́рая", "кото́рую", "кото́рой"), correctOption = "кото́рую", explanation = "Ж.р. от «кни́га» + винительный падеж от «иска́л» → кото́рую."),
            ExamQuestion("g_b1_4", ExamSection.GRAMMAR, "Я хочу́, что́бы ты ___ во́время.", "Subjunctive after чтобы (different subjects)", audioText = "Я хочу, чтобы ты пришёл вовремя.", options = listOf("прийти́", "придёшь", "пришёл", "приходя́"), correctOption = "пришёл", explanation = "При разных подлежащих после «что́бы» ставится прошедшее время.")
        ),
        CefrLevel.B2 to listOf(
            ExamQuestion("g_b2_1", ExamSection.GRAMMAR, "___ рабо́ту, мы пошли́ гуля́ть.", "Perfective verbal adverb (деепричастие)", audioText = "Закончив работу, мы пошли гулять.", options = listOf("Зака́нчивая", "Зако́нчив", "Зако́нченный", "Зака́нчивать"), correctOption = "Зако́нчив", explanation = "Завершённое предшествующее действие → деепричастие сов. вида: зако́нчив."),
            ExamQuestion("g_b2_2", ExamSection.GRAMMAR, "Бюдже́т уже́ ___ руково́дством.", "Short past passive participle", audioText = "Бюджет уже утверждён руководством.", options = listOf("утверди́л", "утверждён", "утвержда́я", "утверди́вший"), correctOption = "утверждён", explanation = "Краткое страдательное причастие м.р. (бюдже́т) → утверждён."),
            ExamQuestion("g_b2_3", ExamSection.GRAMMAR, "Нам ___ отложи́ть встре́чу из-за дождя́.", "Impersonal dative construction", audioText = "Нам пришлось отложить встречу из-за дождя.", options = listOf("пришёл", "пришла́", "пришло́сь", "пришли́"), correctOption = "пришло́сь", explanation = "Безличная конструкция в прошедшем времени всегда среднего рода: пришло́сь."),
            ExamQuestion("g_b2_4", ExamSection.GRAMMAR, "Лю́ди, ___ издалека́, бы́стро уста́ли.", "Past active participle (plural)", audioText = "Люди, приехавшие издалека, быстро устали.", options = listOf("прие́хав", "прие́хавшие", "прие́ханный", "приезжа́я"), correctOption = "прие́хавшие", explanation = "Действительное причастие прош. вр. мн.ч. → прие́хавшие.")
        ),
        CefrLevel.C1 to listOf(
            ExamQuestion("g_c1_1", ExamSection.GRAMMAR, "Вопреки́ ___ (ожида́ния), прое́кт окупи́лся за год.", "C1 preposition вопреки + Dative", audioText = "Вопреки ожиданиям, проект окупился за год.", options = listOf("ожида́ний", "ожида́ниям", "ожида́ниями", "ожида́ниях"), correctOption = "ожида́ниям", explanation = "Предлог «вопреки́» всегда управляет дательным падежом: ожида́ниям."),
            ExamQuestion("g_c1_2", ExamSection.GRAMMAR, "Заявле́ние подлежи́т ___ в десятидне́вный срок.", "Official/legal verb подлежать + Dative", audioText = "Заявление подлежит рассмотрению в десятидневный срок.", options = listOf("рассмотре́ния", "рассмотре́нию", "рассмотре́нием", "рассмотре́нии"), correctOption = "рассмотре́нию", explanation = "Глагол «подлежа́ть» требует дательного падежа: рассмотре́нию."),
            ExamQuestion("g_c1_3", ExamSection.GRAMMAR, "___ не всё так однозна́чно, как ка́жется.", "Literary negation particle", audioText = "Отнюдь не всё так однозначно, как кажется.", options = listOf("Отню́дь", "Вряд", "Разве", "Неуже́ли"), correctOption = "Отнюдь".let { "Отню́дь" }, explanation = "Устойчивое книжное отрицание «отню́дь не» (by no means)."),
            ExamQuestion("g_c1_4", ExamSection.GRAMMAR, "Мы ___ масшта́б зада́чи и опозда́ли со сро́ком.", "Prefix недо- (insufficiently)", audioText = "Мы недооценили масштаб задачи и опоздали со сроком.", options = listOf("переоцени́ли", "недооцени́ли", "оцени́в", "оце́нивая"), correctOption = "недооцени́ли", explanation = "Приставка недо- выражает неполноту действия (underestimate): недооцени́ли.")
        )
    )

    fun generate(
        level: CefrLevel,
        lessons: List<Lesson>,
        words: List<WordEntry>,
        readings: List<GradedReading>,
        random: Random = Random.Default,
        nativeLanguageMode: NativeLanguageMode = NativeLanguageMode.BOTH
    ): List<ExamQuestion> {
        val result = mutableListOf<ExamQuestion>()
        fun wordGloss(w: WordEntry): String =
            RussianText.primaryTranslation(w.en, w.definitionBg, nativeLanguageMode)
        fun phraseGloss(en: String, bg: String): String =
            RussianText.primaryTranslation(en, bg, nativeLanguageMode)

        // 1. Vocabulary (4 questions from the same CEFR tier of the 3,000-word dictionary)
        val levelWords = words.filter { wordGloss(it).isNotBlank() && it.target.isNotBlank() && it.cefrLevel == level }
        val wordsByTarget = words.associateBy { it.target.lowercase() }
        val vocabSource = levelWords.ifEmpty { words }.shuffled(random).take(4)
        vocabSource.forEachIndexed { idx, w ->
            val useBgForWord = nativeLanguageMode == NativeLanguageMode.BULGARIAN && w.definitionBg.isNotBlank()
            val effectiveMode = if (useBgForWord) NativeLanguageMode.BULGARIAN else NativeLanguageMode.ENGLISH
            fun optionGloss(entry: WordEntry): String =
                RussianText.primaryTranslation(entry.en, entry.definitionBg, effectiveMode)

            val correctGloss = optionGloss(w)
            val trapGloss: String? = if (nativeLanguageMode != NativeLanguageMode.ENGLISH && w.isFalseFriend) {
                val raw = if (useBgForWord) w.bgTrapBg.ifBlank { w.bgTrapEn } else w.bgTrapEn.ifBlank { w.bgTrapBg }
                raw.takeIf { it.isNotBlank() && !it.equals(correctGloss, ignoreCase = true) }
            } else {
                null
            }
            val bgCompatiblePool = if (useBgForWord) {
                levelWords.filter { it.definitionBg.isNotBlank() && it.target != w.target }
            } else {
                levelWords.filter { it.target != w.target }
            }
            val semanticPool = w.semanticNeighbors
                .mapNotNull { nb -> wordsByTarget[nb.lowercase()] }
                .filter { (!useBgForWord || it.definitionBg.isNotBlank()) && it.target != w.target }
                .shuffled(random)
            val samePosPool = bgCompatiblePool.filter { it.pos == w.pos }
            val fallbackPool = if (useBgForWord) {
                words.filter { it.definitionBg.isNotBlank() && it.target != w.target }
            } else {
                bgCompatiblePool
            }
            val distractors = buildList {
                if (trapGloss != null) add(trapGloss)
                val candidates = semanticPool + samePosPool.shuffled(random) + bgCompatiblePool.shuffled(random) + fallbackPool.shuffled(random)
                for (cand in candidates) {
                    if (size >= 3) break
                    val g = optionGloss(cand)
                    if (g != correctGloss && none { it.equals(g, ignoreCase = true) }) {
                        add(g)
                    }
                }
            }
            val opts = (distractors + correctGloss).shuffled(random)
            val langName = if (useBgForWord) "Bulgarian" else "English"
            val contrastSuffix = if (nativeLanguageMode != NativeLanguageMode.ENGLISH && w.bgContrastNote.isNotBlank()) {
                " · ⚠ ${w.bgContrastNote}"
            } else {
                ""
            }
            result.add(
                ExamQuestion(
                    id = "v_${level.code}_$idx",
                    section = ExamSection.VOCABULARY,
                    prompt = w.stressed.ifBlank { w.target },
                    subtitle = "${level.code} Vocabulary · ${w.pos.ifBlank { "word" }} · Pick the $langName meaning",
                    audioText = w.target,
                    options = opts,
                    correctOption = correctGloss,
                    explanation = "${w.stressed.ifBlank { w.target }} = $correctGloss" +
                        (if (w.grammarNote.isNotBlank()) " (${w.grammarNote})" else "") +
                        contrastSuffix
                )
            )
        }

        // 2. Listening (4 audio-first questions from same CEFR level lessons)
        val levelPhrases = lessons.filter { it.cefr == level }.flatMap { it.phrases }
        val listeningSource = levelPhrases.shuffled(random).take(4)
        listeningSource.forEachIndexed { idx, p ->
            val correctGloss = phraseGloss(p.en, p.bg)
            val distractors = levelPhrases
                .filter { it.target != p.target && phraseGloss(it.en, it.bg) != correctGloss }
                .map { phraseGloss(it.en, it.bg) }
                .distinct()
                .shuffled(random)
                .take(3)
            val opts = (distractors + correctGloss).shuffled(random)
            result.add(
                ExamQuestion(
                    id = "l_${level.code}_$idx",
                    section = ExamSection.LISTENING,
                    prompt = if (nativeLanguageMode == NativeLanguageMode.BULGARIAN && p.bg.isNotBlank()) {
                        "Чуйте руското аудио и изберете верния превод"
                    } else {
                        "Listen to the Russian audio and pick the matching meaning"
                    },
                    subtitle = "${level.code} Listening comprehension",
                    audioText = p.target,
                    options = opts,
                    correctOption = correctGloss,
                    explanation = "${p.stressed.ifBlank { p.target }} — $correctGloss"
                )
            )
        }

        // 3. Grammar & Cases (4 level-matched questions)
        result.addAll(grammarBank[level].orEmpty())

        // 4. Reading Comprehension (4 questions drawn from the level's 2 graded readings)
        val levelReadings = readings.filter { it.cefr == level }
        levelReadings.forEach { story ->
            val fullPassage = story.sentences.joinToString(" ") { it.stressed.ifBlank { it.ru } }
            val fullAudio = story.sentences.joinToString(" ") { it.ru }
            story.questions.take(2).forEachIndexed { qIdx, q ->
                val correct = q.options.getOrNull(q.correctIndex).orEmpty()
                if (correct.isNotBlank()) {
                    result.add(
                        ExamQuestion(
                            id = "r_${story.id}_$qIdx",
                            section = ExamSection.READING,
                            prompt = q.question,
                            subtitle = "${level.code} Reading comprehension",
                            passageTitle = story.title,
                            passageText = fullPassage,
                            audioText = fullAudio,
                            options = q.options,
                            correctOption = correct,
                            explanation = "From «${story.titleEn}»: $correct"
                        )
                    )
                }
            }
        }

        return result
    }
}

data class ExamUiState(
    val isLoading: Boolean = true,
    val passedExams: Map<String, Int> = emptyMap(),
    val passedCrossroads: Map<String, Int> = emptyMap(),
    val activeLevel: CefrLevel? = null,
    val questions: List<ExamQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val selectedOption: String? = null,
    val sectionCorrect: Map<ExamSection, Int> = emptyMap(),
    val sectionTotals: Map<ExamSection, Int> = emptyMap(),
    val mistakes: List<ExamMistake> = emptyList(),
    val finished: Boolean = false,
    val showStressMarks: Boolean = true,
    val playingText: String? = null
) {
    val currentQuestion: ExamQuestion? get() = questions.getOrNull(currentIndex)
    val totalCorrect: Int get() = sectionCorrect.values.sum()
    val totalQuestions: Int get() = questions.size
    val scorePercent: Int get() = if (totalQuestions > 0) (totalCorrect * 100 / totalQuestions) else 0
    val didPass: Boolean get() = scorePercent >= ExamGenerator.PASS_THRESHOLD_PERCENT
}

@HiltViewModel
class ExamViewModel @Inject constructor(
    private val contentRepo: ContentRepository,
    private val expansionRepo: ExpansionRepository,
    private val progressRepo: UserProgressRepository,
    private val audio: AudioEngine
) : ViewModel() {

    private var cachedLessons: List<Lesson> = emptyList()
    private var cachedWords: List<WordEntry> = emptyList()
    private var cachedReadings: List<GradedReading> = emptyList()

    private val internal = MutableStateFlow(ExamUiState())

    val state: StateFlow<ExamUiState> = combine(
        internal,
        progressRepo.progress,
        audio.playingText
    ) { exam, progress, playing ->
        exam.copy(
            passedExams = progress.passedExams,
            passedCrossroads = progress.passedCrossroads,
            showStressMarks = progress.showStressMarks,
            playingText = playing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ExamUiState()
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            cachedLessons = contentRepo.pack().lessons
            cachedWords = runCatching { expansionRepo.words() }.getOrDefault(emptyList())
            cachedReadings = runCatching { expansionRepo.readings() }.getOrDefault(emptyList())
            internal.value = internal.value.copy(isLoading = false)
        }
    }

    fun startExam(level: CefrLevel) {
        audio.stop()
        val qs = ExamGenerator.generate(
            level = level,
            lessons = cachedLessons,
            words = cachedWords,
            readings = cachedReadings,
            nativeLanguageMode = progressRepo.progress.value.nativeLanguageMode
        )
        val totals = qs.groupingBy { it.section }.eachCount()
        internal.value = ExamUiState(
            isLoading = false,
            activeLevel = level,
            questions = qs,
            currentIndex = 0,
            sectionCorrect = ExamSection.entries.associateWith { 0 },
            sectionTotals = totals,
            mistakes = emptyList(),
            finished = false
        )
    }

    fun answer(option: String) {
        val s = internal.value
        val q = s.currentQuestion ?: return
        if (s.selectedOption != null || s.finished) return
        val correct = option == q.correctOption
        val nextSectionCorrect = if (correct) {
            s.sectionCorrect + (q.section to ((s.sectionCorrect[q.section] ?: 0) + 1))
        } else {
            s.sectionCorrect
        }
        val nextMistakes = if (correct) s.mistakes else s.mistakes + ExamMistake(q, option)
        internal.value = s.copy(
            selectedOption = option,
            sectionCorrect = nextSectionCorrect,
            mistakes = nextMistakes
        )
    }

    fun next() {
        val s = internal.value
        val nextIdx = s.currentIndex + 1
        if (nextIdx >= s.questions.size) {
            audio.stop()
            val level = s.activeLevel
            if (level != null) {
                progressRepo.recordExamResult(level.code, s.scorePercent, s.didPass)
            }
            internal.value = s.copy(finished = true, selectedOption = null)
        } else {
            val nextQ = s.questions[nextIdx]
            internal.value = s.copy(currentIndex = nextIdx, selectedOption = null)
            if (nextQ.section == ExamSection.LISTENING && nextQ.audioText.isNotBlank()) {
                audio.playTargetLanguage(nextQ.audioText)
            }
        }
    }

    fun exitExam() {
        audio.stop()
        internal.value = internal.value.copy(activeLevel = null, finished = false, selectedOption = null)
    }

    fun speak(text: String) = audio.togglePlay(text)
    fun speakSlow(text: String) = audio.playTargetLanguage(text, rateOverride = SpeechSpeed.SLOW.rate)
    fun stopAudio() = audio.stop()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamScreen(
    onBack: () -> Unit,
    onOpenCrossroads: (targetLevel: String) -> Unit,
    vm: ExamViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsState()
    var elapsedSeconds by remember(state.activeLevel, state.questions) { mutableIntStateOf(0) }
    var showExitConfirm by remember { mutableStateOf(false) }
    val inActiveExam = state.activeLevel != null && !state.finished

    fun handleBackAction() {
        when {
            inActiveExam -> showExitConfirm = true
            state.activeLevel != null -> vm.exitExam()
            else -> onBack()
        }
    }

    BackHandler(enabled = state.activeLevel != null) {
        handleBackAction()
    }

    if (showExitConfirm && state.activeLevel != null) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Leave ${state.activeLevel!!.code} exam?") },
            text = { Text("Your current answers and timer will be lost.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExitConfirm = false
                        vm.exitExam()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = RusColors.error)
                ) {
                    Text("Leave exam")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("Keep going")
                }
            }
        )
    }

    LaunchedEffect(state.activeLevel, state.finished) {
        if (state.activeLevel != null && !state.finished) {
            while (true) {
                delay(1000L)
                elapsedSeconds++
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { vm.stopAudio() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val lvl = state.activeLevel
                    Text(if (lvl != null) "${lvl.code} Mastery Exam" else "CEFR Mastery Exams")
                },
                navigationIcon = {
                    IconButton(onClick = ::handleBackAction) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.activeLevel != null && !state.finished) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            val mins = elapsedSeconds / 60
                            val secs = elapsedSeconds % 60
                            Text("%02d:%02d".format(mins, secs), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        when {
            state.isLoading -> {
                Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            state.activeLevel == null -> {
                ExamHubView(
                    passedExams = state.passedExams,
                    passedCrossroads = state.passedCrossroads,
                    onStartExam = vm::startExam,
                    onOpenCrossroads = onOpenCrossroads,
                    modifier = Modifier.padding(padding)
                )
            }
            state.finished -> {
                ExamResultView(
                    state = state,
                    elapsedSeconds = elapsedSeconds,
                    onSpeak = vm::speak,
                    onRetake = { state.activeLevel?.let(vm::startExam) },
                    onBackToHub = vm::exitExam,
                    modifier = Modifier.padding(padding)
                )
            }
            else -> {
                val q = state.currentQuestion ?: return@Scaffold
                ExamQuestionView(
                    state = state,
                    question = q,
                    onSpeak = vm::speak,
                    onSpeakSlow = vm::speakSlow,
                    onAnswer = vm::answer,
                    onNext = vm::next,
                    modifier = Modifier.padding(padding)
                )
            }
        }
    }
}

@Composable
private fun ExamHubView(
    passedExams: Map<String, Int>,
    passedCrossroads: Map<String, Int>,
    onStartExam: (CefrLevel) -> Unit,
    onOpenCrossroads: (targetLevel: String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "exam_intro") {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = TileShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("ТРКИ-Style CEFR Exams", style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${passedExams.size} of 5 levels earned · Each exam tests Vocabulary (4), Listening (4), Grammar (4), and Reading (4). Score 75% (12/16) to pass.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f)
                    )
                }
            }
        }

        items(CefrLevel.entries, key = { it.code }) { lvl ->
            val unlocked = CrossroadProgression.isLevelUnlocked(lvl, passedCrossroads)
            val bestPct = passedExams[lvl.code]
            val accent = if (!unlocked) {
                MaterialTheme.colorScheme.outline
            } else when (lvl) {
                CefrLevel.A1 -> MaterialTheme.colorScheme.primary
                CefrLevel.A2 -> MaterialTheme.colorScheme.secondary
                CefrLevel.B1 -> RusTealAccent
                CefrLevel.B2 -> RusViolet
                CefrLevel.C1 -> RusRoyalGold
            }
            Card(
                shape = TileShape,
                colors = CardDefaults.cardColors(
                    containerColor = if (unlocked) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    }
                ),
                border = BorderStroke(
                    1.dp,
                    if (unlocked && bestPct != null) RusColors.success else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = accent,
                        contentColor = Color.White,
                        shape = TileShape,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (unlocked) {
                                Text(lvl.code, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            } else {
                                Icon(Icons.Filled.Lock, contentDescription = "Locked", modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${lvl.code} · ${lvl.displayName}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            if (unlocked && bestPct != null) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = "Passed", tint = RusColors.success, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(
                            text = when {
                                !unlocked -> "Locked · Pass Crossroads to unlock ${lvl.code}"
                                bestPct != null -> "Passed · Best score $bestPct%"
                                else -> "16 questions · 75% to earn ${lvl.code} badge"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (unlocked && bestPct != null) RusColors.success else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (unlocked) {
                        FilledTonalButton(onClick = { onStartExam(lvl) }, shape = TileShape) {
                            Text(if (bestPct != null) "Retake" else "Start")
                        }
                    } else {
                        OutlinedButton(onClick = { onOpenCrossroads(lvl.code) }, shape = TileShape) {
                            Text("Unlock")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamQuestionView(
    state: ExamUiState,
    question: ExamQuestion,
    onSpeak: (String) -> Unit,
    onSpeakSlow: (String) -> Unit,
    onAnswer: (String) -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val qNum = state.currentIndex + 1
    val total = state.totalQuestions
    val selected = state.selectedOption
    val progress = if (total > 0) qNum.toFloat() / total.toFloat() else 0f
    val isPlaying = question.audioText.isNotBlank() && state.playingText == question.audioText
    fun fmt(s: String) = if (state.showStressMarks) s else RussianText.stripStress(s)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "exam_progress") {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LevelBadge(text = question.section.label)
                        Text("Question $qNum / $total", style = MaterialTheme.typography.titleSmall)
                    }
                    Text("Score: ${state.totalCorrect}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    strokeCap = StrokeCap.Butt,
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(TileShape)
                )
            }
        }

        if (question.passageText.isNotBlank()) {
            item(key = "exam_passage") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = TileShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = fmt(question.passageTitle),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onSpeak(question.audioText) }, modifier = Modifier.size(34.dp)) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Hear passage",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(text = fmt(question.passageText), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        item(key = "exam_prompt") {
            Card(
                shape = TileShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (question.section == ExamSection.LISTENING) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AnimatedGifView(
                                assetPath = "gifs/sound_wave.gif",
                                contentDescription = null,
                                animate = isPlaying,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(question.prompt, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { onSpeak(question.audioText) }, shape = TileShape) {
                                Icon(if (isPlaying) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isPlaying) "Stop" else "Play audio")
                            }
                            OutlinedButton(onClick = { onSpeakSlow(question.audioText) }, shape = TileShape) {
                                Icon(Icons.Filled.SlowMotionVideo, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Slow")
                            }
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = fmt(question.prompt),
                                    style = LangType.russianHero(MaterialTheme.typography.titleMedium).copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (question.subtitle.isNotBlank()) {
                                    Text(
                                        text = question.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                            if (question.audioText.isNotBlank() && question.section == ExamSection.VOCABULARY) {
                                IconButton(onClick = { onSpeak(question.audioText) }) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Hear word",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    if (selected != null && question.explanation.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = fmt(question.explanation),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        itemsIndexed(question.options, key = { idx, opt -> "ex_${state.currentIndex}_${idx}_$opt" }) { _, option ->
            val isCorrect = option == question.correctOption
            val isPicked = option == selected
            val (bg, fg, border) = when {
                selected == null -> Triple(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.outlineVariant)
                isCorrect -> Triple(RusColors.success, RusColors.onSuccess, RusColors.success)
                isPicked -> Triple(RusColors.error, RusColors.onError, RusColors.error)
                else -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.outlineVariant)
            }
            Surface(
                onClick = { if (selected == null) onAnswer(option) },
                color = bg,
                contentColor = fg,
                border = BorderStroke(1.dp, border),
                shape = TileShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(fmt(option), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    if (selected != null && isCorrect) Icon(Icons.Filled.Check, contentDescription = "Correct")
                    else if (selected != null && isPicked && !isCorrect) Icon(Icons.Filled.Close, contentDescription = "Wrong")
                }
            }
        }

        if (selected != null) {
            item(key = "exam_next") {
                Button(
                    onClick = onNext,
                    shape = TileShape,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(if (qNum == total) "Finish exam" else "Next question")
                }
            }
        }
    }
}

@Composable
private fun ExamResultView(
    state: ExamUiState,
    elapsedSeconds: Int,
    onSpeak: (String) -> Unit,
    onRetake: () -> Unit,
    onBackToHub: () -> Unit,
    modifier: Modifier = Modifier
) {
    val level = state.activeLevel ?: CefrLevel.A1
    val mins = elapsedSeconds / 60
    val secs = elapsedSeconds % 60

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "exam_verdict") {
            val verdictBg = if (state.didPass) RusColors.success else MaterialTheme.colorScheme.primary
            val verdictFg = if (state.didPass) RusColors.onSuccess else MaterialTheme.colorScheme.onPrimary
            Surface(
                color = verdictBg,
                contentColor = verdictFg,
                shape = TileShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (state.didPass) "${level.code} Mastery Earned!" else "${level.code} Exam Complete",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${state.totalCorrect} / ${state.totalQuestions} (${state.scorePercent}%)",
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Text(
                        text = "Time: %02d:%02d · Pass threshold: ${ExamGenerator.PASS_THRESHOLD_PERCENT}%%".format(mins, secs),
                        style = MaterialTheme.typography.bodySmall,
                        color = verdictFg.copy(alpha = 0.9f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }

        item(key = "exam_breakdown") {
            Card(
                shape = TileShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Section breakdown", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    ExamSection.entries.forEach { sec ->
                        val got = state.sectionCorrect[sec] ?: 0
                        val tot = state.sectionTotals[sec] ?: 0
                        val frac = if (tot > 0) got.toFloat() / tot.toFloat() else 0f
                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(sec.label, style = MaterialTheme.typography.bodyMedium)
                                Text("$got / $tot", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { frac },
                                strokeCap = StrokeCap.Butt,
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(TileShape)
                            )
                        }
                    }
                }
            }
        }

        if (state.mistakes.isNotEmpty()) {
            item(key = "exam_mistakes_hdr") {
                Text("Review missed items (${state.mistakes.size})", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
            itemsIndexed(state.mistakes, key = { idx, m -> "em_${idx}_${m.question.id}" }) { _, m ->
                Card(
                    shape = TileShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, RusColors.error.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            LevelBadge(text = m.question.section.label)
                            Text(m.question.prompt, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
                            Text("Correct: ${m.question.correctOption}", style = MaterialTheme.typography.bodySmall, color = RusColors.success)
                            Text("Your answer: ${m.chosen}", style = MaterialTheme.typography.bodySmall, color = RusColors.error)
                            if (m.question.explanation.isNotBlank()) {
                                Text(m.question.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                        if (m.question.audioText.isNotBlank()) {
                            IconButton(onClick = { onSpeak(m.question.audioText) }) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Hear Russian", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }

        item(key = "exam_actions") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onRetake, shape = TileShape, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Retake ${level.code} exam")
                }
                OutlinedButton(onClick = onBackToHub, shape = TileShape, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("All CEFR exams")
                }
            }
        }
    }
}

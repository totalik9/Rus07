package com.rus07.app.ui.screens.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rus07.app.audio.AudioEngine
import com.rus07.app.audio.TtsStatus
import com.rus07.app.data.ContentRepository
import com.rus07.app.data.CrossroadProgression
import com.rus07.app.data.ExpansionRepository
import com.rus07.app.data.GrammarRepository
import com.rus07.app.data.LessonProgression
import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.NextLessonStep
import com.rus07.app.data.UserProgressRepository
import com.rus07.app.data.model.CefrLevel
import com.rus07.app.data.model.Lesson
import com.rus07.app.data.model.Phrase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class LevelInfo(
    val level: CefrLevel,
    val lessonCount: Int,
    val phraseCount: Int,
    val masteredCount: Int,
    val firstLessonId: String,
    val isUnlocked: Boolean = true
)

data class HomeState(
    val isLoading: Boolean = true,
    val lessonCount: Int = 0,
    val phraseCount: Int = 0,
    val masteredCount: Int = 0,
    val bookmarkCount: Int = 0,
    val streakDays: Int = 0,
    val dailyGoal: Int = 10,
    val todayReviews: Int = 0,
    val dueReviewCount: Int = 0,
    val quizSessions: Int = 0,
    val bestQuizPercent: Int = 0,
    val wordCount: Int = 0,
    val dialogueCount: Int = 0,
    val grammarCount: Int = 0,
    val readGrammarCount: Int = 0,
    val storyCount: Int = 0,
    val readStoryCount: Int = 0,
    val passedExams: Map<String, Int> = emptyMap(),
    val passedCrossroads: Map<String, Int> = emptyMap(),
    val highestUnlockedLevel: CefrLevel = CefrLevel.A1,
    val nextCrossroadId: String? = CrossroadProgression.A1_TO_A2,
    val levels: List<LevelInfo> = emptyList(),
    val nextStep: NextLessonStep? = null,
    val continueLesson: Lesson? = null,
    val continueLessonMastered: Int = 0,
    val dailyPhrase: Phrase? = null,
    val showTransliteration: Boolean = true,
    val showStressMarks: Boolean = true,
    val nativeLanguageMode: NativeLanguageMode = NativeLanguageMode.BOTH,
    val playingText: String? = null,
    val ttsStatus: TtsStatus = TtsStatus.INITIALIZING
)

private data class LoadedHomeContent(
    val lessons: List<Lesson> = emptyList(),
    val wordCount: Int = 0,
    val dialogueCount: Int = 0,
    val grammarCount: Int = 0,
    val storyCount: Int = 0,
    val loaded: Boolean = false
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val contentRepo: ContentRepository,
    private val expansionRepo: ExpansionRepository,
    private val grammarRepo: GrammarRepository,
    private val progressRepo: UserProgressRepository,
    private val audio: AudioEngine
) : ViewModel() {

    private val loadedContent = MutableStateFlow(LoadedHomeContent())

    val state: StateFlow<HomeState> = combine(
        loadedContent,
        progressRepo.progress,
        audio.playingText,
        audio.ttsStatus
    ) { content, progress, playingText, ttsStatus ->
        if (!content.loaded) {
            HomeState(isLoading = true, playingText = playingText, ttsStatus = ttsStatus)
        } else {
            val allPhrases = content.lessons.flatMap { it.phrases }
            val coreTargets = allPhrases.map { it.target }.toSet()
            val masteredCore = progress.masteredPhrases.count { it in coreTargets }

            val levels = CefrLevel.entries.map { level ->
                val levelLessons = content.lessons.filter { it.cefr == level }
                val levelPhrases = levelLessons.flatMap { it.phrases }
                LevelInfo(
                    level = level,
                    lessonCount = levelLessons.size,
                    phraseCount = levelPhrases.size,
                    masteredCount = levelPhrases.count { it.target in progress.masteredPhrases },
                    firstLessonId = levelLessons.firstOrNull()?.id.orEmpty(),
                    isUnlocked = CrossroadProgression.isLevelUnlocked(level, progress.passedCrossroads)
                )
            }

            val nextStep = LessonProgression.recommendedNextStep(
                allLessons = content.lessons,
                lastLessonId = progress.lastLessonId,
                masteredPhrases = progress.masteredPhrases,
                passedCrossroads = progress.passedCrossroads
            )
            val continueLesson = (nextStep as? NextLessonStep.NextLesson)?.lesson
            val continueMastered = (nextStep as? NextLessonStep.NextLesson)?.masteredCount ?: 0

            val today = LocalDate.now()
            val unlockedPhrases = content.lessons
                .filter { CrossroadProgression.isLevelUnlocked(it.cefr, progress.passedCrossroads) }
                .flatMap { it.phrases }
                .ifEmpty { allPhrases }
            val dailyPhrase = if (unlockedPhrases.isNotEmpty()) {
                val idx = today.dayOfYear % unlockedPhrases.size
                unlockedPhrases[idx]
            } else {
                null
            }

            HomeState(
                isLoading = false,
                lessonCount = content.lessons.size,
                phraseCount = allPhrases.size,
                masteredCount = masteredCore,
                bookmarkCount = progress.bookmarkedItems.size,
                streakDays = progress.streakDays,
                dailyGoal = progress.dailyGoal,
                todayReviews = progress.effectiveTodayReviews(today),
                dueReviewCount = progress.dueReviewTargets(today).size,
                quizSessions = progress.quizSessionsCompleted,
                bestQuizPercent = progress.bestQuizPercent,
                wordCount = content.wordCount,
                dialogueCount = content.dialogueCount,
                grammarCount = content.grammarCount,
                readGrammarCount = progress.readGrammarIds.size.coerceAtMost(content.grammarCount),
                storyCount = content.storyCount,
                readStoryCount = progress.readStoryIds.size.coerceAtMost(content.storyCount),
                passedExams = progress.passedExams,
                passedCrossroads = progress.passedCrossroads,
                highestUnlockedLevel = CrossroadProgression.highestUnlockedLevel(progress.passedCrossroads),
                nextCrossroadId = CrossroadProgression.nextRequiredCrossroadId(progress.passedCrossroads),
                levels = levels,
                nextStep = nextStep,
                continueLesson = continueLesson,
                continueLessonMastered = continueMastered,
                dailyPhrase = dailyPhrase,
                showTransliteration = progress.showTransliteration,
                showStressMarks = progress.showStressMarks,
                nativeLanguageMode = progress.nativeLanguageMode,
                playingText = playingText,
                ttsStatus = ttsStatus
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeState()
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val pack = contentRepo.pack()
            val words = runCatching { expansionRepo.words() }.getOrDefault(emptyList())
            val phrases = runCatching { expansionRepo.phrases() }.getOrDefault(emptyList())
            val grammar = runCatching { grammarRepo.sections() }.getOrDefault(emptyList())
            val stories = runCatching { expansionRepo.readings() }.getOrDefault(emptyList())
            loadedContent.value = LoadedHomeContent(
                lessons = pack.lessons,
                wordCount = words.size,
                dialogueCount = phrases.size,
                grammarCount = grammar.size,
                storyCount = stories.size,
                loaded = true
            )
        }
    }

    fun speak(text: String) = audio.togglePlay(text)

    fun openTtsSettings(context: Context) {
        audio.openTtsSettings(context)
    }
}

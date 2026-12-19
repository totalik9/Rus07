package com.rus07.app.data

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class SpeechSpeed(val rate: Float, val label: String, val shortLabel: String) {
    SLOW(0.65f, "Slow (0.65×)", "0.65×"),
    NORMAL(0.85f, "Normal (0.85×)", "0.85×"),
    FAST(1.05f, "Fast (1.05×)", "1.05×")
}

enum class NativeLanguageMode(val label: String) {
    ENGLISH("English"),
    BULGARIAN("Български"),
    BOTH("EN + БГ")
}

@Serializable
data class ProgressBackupPayload(
    val version: Int = 3,
    val masteredPhrases: List<String> = emptyList(),
    val bookmarkedItems: List<String> = emptyList(),
    val readGrammarIds: List<String> = emptyList(),
    val readStoryIds: List<String> = emptyList(),
    val passedExams: Map<String, Int> = emptyMap(),
    val passedCrossroads: Map<String, Int> = emptyMap(),
    val srsCards: Map<String, SrsCardState> = emptyMap(),
    val lastLessonId: String? = null,
    val quizSessionsCompleted: Int = 0,
    val bestQuizPercent: Int = 0,
    val streakDays: Int = 0,
    val lastStudyDate: String? = null,
    val dailyGoal: Int = 10,
    val todayReviewCount: Int = 0,
    val todayReviewDate: String? = null
)

data class UserProgress(
    val masteredPhrases: Set<String> = emptySet(),
    val bookmarkedItems: Set<String> = emptySet(),
    val readGrammarIds: Set<String> = emptySet(),
    val readStoryIds: Set<String> = emptySet(),
    val passedExams: Map<String, Int> = emptyMap(),
    val passedCrossroads: Map<String, Int> = emptyMap(),
    val srsCards: Map<String, SrsCardState> = emptyMap(),
    val lastLessonId: String? = null,
    val quizSessionsCompleted: Int = 0,
    val bestQuizPercent: Int = 0,
    val streakDays: Int = 0,
    val lastStudyDate: String? = null,
    val dailyGoal: Int = 10,
    val todayReviewCount: Int = 0,
    val todayReviewDate: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val speechSpeed: SpeechSpeed = SpeechSpeed.NORMAL,
    val showTransliteration: Boolean = true,
    val showStressMarks: Boolean = true,
    val nativeLanguageMode: NativeLanguageMode = NativeLanguageMode.BOTH,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 19,
    val reminderMinute: Int = 0
) {
    val showBulgarianHints: Boolean
        get() = nativeLanguageMode != NativeLanguageMode.ENGLISH

    fun effectiveTodayReviews(today: LocalDate = LocalDate.now()): Int =
        if (todayReviewDate == today.toString()) todayReviewCount else 0

    fun dueReviewTargets(today: LocalDate = LocalDate.now()): List<String> =
        SrsEngine.dueTargets(srsCards, today.toEpochDay())
}

/**
 * Pure streak calculation helper so it can be thoroughly unit-tested without Android framework deps.
 */
object StreakCalculator {
    fun nextStreak(currentStreak: Int, lastDateIso: String?, today: LocalDate): Pair<Int, String> {
        val todayIso = today.toString()
        if (lastDateIso == null) return 1 to todayIso
        val last = runCatching { LocalDate.parse(lastDateIso) }.getOrNull() ?: return 1 to todayIso
        val daysBetween = ChronoUnit.DAYS.between(last, today)
        return when {
            daysBetween <= 0L -> maxOf(currentStreak, 1) to todayIso
            daysBetween == 1L -> (currentStreak + 1) to todayIso
            else -> 1 to todayIso
        }
    }

    fun effectiveStreak(currentStreak: Int, lastDateIso: String?, today: LocalDate): Int {
        if (lastDateIso == null || currentStreak <= 0) return 0
        val last = runCatching { LocalDate.parse(lastDateIso) }.getOrNull() ?: return 0
        val daysBetween = ChronoUnit.DAYS.between(last, today)
        return if (daysBetween in 0L..1L) currentStreak else 0
    }
}

/**
 * Offline persistence for learner progress, SRS schedules, bookmarks, study streak,
 * daily goal, reminders, and app settings. Backed by SharedPreferences + StateFlow.
 */
@Singleton
class UserProgressRepository @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val prettyJson = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val compactJson = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
        encodeDefaults = false
    }

    private val srsMapSerializer = MapSerializer(String.serializer(), SrsCardState.serializer())
    private val examMapSerializer = MapSerializer(String.serializer(), Int.serializer())

    private val _progress = MutableStateFlow(load())
    val progress: StateFlow<UserProgress> = _progress.asStateFlow()

    fun toggleMastered(target: String) {
        update { current ->
            val today = LocalDate.now()
            val adding = target !in current.masteredPhrases
            val updated = if (adding) {
                current.masteredPhrases + target
            } else {
                current.masteredPhrases - target
            }
            val updatedSrs = current.srsCards.toMutableMap().apply {
                if (adding) {
                    this[target] = SrsEngine.review(this[target], remembered = true, todayEpochDay = today.toEpochDay())
                } else {
                    this[target] = SrsEngine.review(this[target], remembered = false, todayEpochDay = today.toEpochDay())
                }
            }
            val (streak, date) = if (adding) {
                StreakCalculator.nextStreak(current.streakDays, current.lastStudyDate, today)
            } else {
                current.streakDays to current.lastStudyDate
            }
            val nextTodayCount = if (adding) current.effectiveTodayReviews(today) + 1 else current.effectiveTodayReviews(today)
            current.copy(
                masteredPhrases = updated,
                srsCards = updatedSrs,
                streakDays = streak,
                lastStudyDate = date,
                todayReviewCount = nextTodayCount,
                todayReviewDate = today.toString()
            )
        }
    }

    fun markMastered(targets: Collection<String>) {
        if (targets.isEmpty()) return
        update { current ->
            val today = LocalDate.now()
            val epoch = today.toEpochDay()
            val updatedSrs = current.srsCards.toMutableMap()
            targets.forEach { t ->
                updatedSrs[t] = SrsEngine.review(updatedSrs[t], remembered = true, todayEpochDay = epoch)
            }
            val (streak, date) = StreakCalculator.nextStreak(
                current.streakDays,
                current.lastStudyDate,
                today
            )
            current.copy(
                masteredPhrases = current.masteredPhrases + targets,
                srsCards = updatedSrs,
                streakDays = streak,
                lastStudyDate = date,
                todayReviewCount = current.effectiveTodayReviews(today) + targets.size,
                todayReviewDate = today.toString()
            )
        }
    }

    /**
     * Records a single spaced-repetition review outcome (flashcard, SRS drill, or quiz).
     */
    fun recordReview(target: String, remembered: Boolean) {
        update { current ->
            val today = LocalDate.now()
            val nextCard = SrsEngine.review(current.srsCards[target], remembered, today.toEpochDay())
            val updatedSrs = current.srsCards + (target to nextCard)
            val updatedMastered = if (remembered) {
                current.masteredPhrases + target
            } else {
                current.masteredPhrases - target
            }
            val (streak, date) = StreakCalculator.nextStreak(current.streakDays, current.lastStudyDate, today)
            current.copy(
                masteredPhrases = updatedMastered,
                srsCards = updatedSrs,
                streakDays = streak,
                lastStudyDate = date,
                todayReviewCount = current.effectiveTodayReviews(today) + 1,
                todayReviewDate = today.toString()
            )
        }
    }

    /**
     * Adds an item to the SRS queue as due today without logging a fake review, lapse,
     * daily-goal increment, or un-mastering it.
     */
    fun enqueueForSrs(target: String) {
        update { current ->
            if (target in current.srsCards) return@update current
            val today = LocalDate.now().toEpochDay()
            val queued = SrsEngine.enqueue(null, todayEpochDay = today)
            current.copy(srsCards = current.srsCards + (target to queued))
        }
    }

    fun toggleBookmark(target: String) {
        update { current ->
            val updated = if (target in current.bookmarkedItems) {
                current.bookmarkedItems - target
            } else {
                current.bookmarkedItems + target
            }
            current.copy(bookmarkedItems = updated)
        }
    }

    fun toggleGrammarRead(sectionId: String) {
        update { current ->
            val today = LocalDate.now()
            val adding = sectionId !in current.readGrammarIds
            val updated = if (adding) {
                current.readGrammarIds + sectionId
            } else {
                current.readGrammarIds - sectionId
            }
            val (streak, date) = if (adding) {
                StreakCalculator.nextStreak(current.streakDays, current.lastStudyDate, today)
            } else {
                current.streakDays to current.lastStudyDate
            }
            current.copy(
                readGrammarIds = updated,
                streakDays = streak,
                lastStudyDate = date
            )
        }
    }

    fun toggleStoryRead(storyId: String) {
        update { current ->
            val today = LocalDate.now()
            val adding = storyId !in current.readStoryIds
            val updated = if (adding) {
                current.readStoryIds + storyId
            } else {
                current.readStoryIds - storyId
            }
            val (streak, date) = if (adding) {
                StreakCalculator.nextStreak(current.streakDays, current.lastStudyDate, today)
            } else {
                current.streakDays to current.lastStudyDate
            }
            current.copy(
                readStoryIds = updated,
                streakDays = streak,
                lastStudyDate = date,
                todayReviewCount = if (adding) current.effectiveTodayReviews(today) + 1 else current.effectiveTodayReviews(today),
                todayReviewDate = today.toString()
            )
        }
    }

    fun recordExamResult(levelCode: String, scorePercent: Int, passed: Boolean) {
        update { current ->
            val today = LocalDate.now()
            val (streak, date) = StreakCalculator.nextStreak(current.streakDays, current.lastStudyDate, today)
            val updatedExams = if (passed) {
                val prev = current.passedExams[levelCode] ?: 0
                current.passedExams + (levelCode to maxOf(prev, scorePercent))
            } else {
                current.passedExams
            }
            current.copy(
                passedExams = updatedExams,
                streakDays = streak,
                lastStudyDate = date,
                todayReviewCount = current.effectiveTodayReviews(today) + 4,
                todayReviewDate = today.toString()
            )
        }
    }

    fun recordCrossroadResult(crossroadId: String, scorePercent: Int, passed: Boolean) {
        update { current ->
            val today = LocalDate.now()
            val (streak, date) = StreakCalculator.nextStreak(current.streakDays, current.lastStudyDate, today)
            val updatedCrossroads = if (passed) {
                val prev = current.passedCrossroads[crossroadId] ?: 0
                current.passedCrossroads + (crossroadId to maxOf(prev, scorePercent))
            } else {
                current.passedCrossroads
            }
            current.copy(
                passedCrossroads = updatedCrossroads,
                streakDays = streak,
                lastStudyDate = date,
                todayReviewCount = current.effectiveTodayReviews(today) + 4,
                todayReviewDate = today.toString()
            )
        }
    }

    fun recordLessonOpened(lessonId: String) {
        update { current ->
            val (streak, date) = StreakCalculator.nextStreak(
                current.streakDays,
                current.lastStudyDate,
                LocalDate.now()
            )
            current.copy(
                lastLessonId = lessonId,
                streakDays = streak,
                lastStudyDate = date
            )
        }
    }

    fun recordQuizCompleted(
        scorePercent: Int,
        correctlyAnsweredTargets: Collection<String>,
        missedTargets: Collection<String> = emptyList()
    ) {
        update { current ->
            val today = LocalDate.now()
            val epoch = today.toEpochDay()
            val updatedSrs = current.srsCards.toMutableMap()
            correctlyAnsweredTargets.forEach { t ->
                updatedSrs[t] = SrsEngine.review(updatedSrs[t], remembered = true, todayEpochDay = epoch)
            }
            missedTargets.forEach { t ->
                updatedSrs[t] = SrsEngine.review(updatedSrs[t], remembered = false, todayEpochDay = epoch)
            }
            val (streak, date) = StreakCalculator.nextStreak(
                current.streakDays,
                current.lastStudyDate,
                today
            )
            val totalAnswered = correctlyAnsweredTargets.size + missedTargets.size
            current.copy(
                quizSessionsCompleted = current.quizSessionsCompleted + 1,
                bestQuizPercent = maxOf(current.bestQuizPercent, scorePercent),
                masteredPhrases = (current.masteredPhrases + correctlyAnsweredTargets) - missedTargets.toSet(),
                srsCards = updatedSrs,
                streakDays = streak,
                lastStudyDate = date,
                todayReviewCount = current.effectiveTodayReviews(today) + totalAnswered,
                todayReviewDate = today.toString()
            )
        }
    }

    fun setThemeMode(mode: ThemeMode) = update { it.copy(themeMode = mode) }
    fun setSpeechSpeed(speed: SpeechSpeed) = update { it.copy(speechSpeed = speed) }
    fun setShowTransliteration(show: Boolean) = update { it.copy(showTransliteration = show) }
    fun setShowStressMarks(show: Boolean) = update { it.copy(showStressMarks = show) }
    fun setNativeLanguageMode(mode: NativeLanguageMode) = update { it.copy(nativeLanguageMode = mode) }

    fun setShowBulgarianHints(show: Boolean) {
        update { current ->
            val nextMode = when {
                show && current.nativeLanguageMode == NativeLanguageMode.ENGLISH -> NativeLanguageMode.BOTH
                !show && current.nativeLanguageMode != NativeLanguageMode.ENGLISH -> NativeLanguageMode.ENGLISH
                else -> current.nativeLanguageMode
            }
            current.copy(nativeLanguageMode = nextMode)
        }
    }

    fun setDailyGoal(goal: Int) = update { it.copy(dailyGoal = goal.coerceIn(3, 50)) }

    fun setReminder(enabled: Boolean, hour: Int = _progress.value.reminderHour, minute: Int = _progress.value.reminderMinute) {
        update {
            it.copy(
                reminderEnabled = enabled,
                reminderHour = hour.coerceIn(0, 23),
                reminderMinute = minute.coerceIn(0, 59)
            )
        }
    }

    fun exportProgressJson(): String {
        val state = _progress.value
        val payload = ProgressBackupPayload(
            masteredPhrases = state.masteredPhrases.sorted(),
            bookmarkedItems = state.bookmarkedItems.sorted(),
            readGrammarIds = state.readGrammarIds.sorted(),
            readStoryIds = state.readStoryIds.sorted(),
            passedExams = state.passedExams,
            passedCrossroads = state.passedCrossroads,
            srsCards = state.srsCards,
            lastLessonId = state.lastLessonId,
            quizSessionsCompleted = state.quizSessionsCompleted,
            bestQuizPercent = state.bestQuizPercent,
            streakDays = state.streakDays,
            lastStudyDate = state.lastStudyDate,
            dailyGoal = state.dailyGoal,
            todayReviewCount = state.todayReviewCount,
            todayReviewDate = state.todayReviewDate
        )
        return prettyJson.encodeToString(ProgressBackupPayload.serializer(), payload)
    }

    fun importProgressJson(raw: String): Result<Unit> {
        return runCatching {
            val payload = prettyJson.decodeFromString(ProgressBackupPayload.serializer(), raw.trim())
            update { current ->
                current.copy(
                    masteredPhrases = payload.masteredPhrases.toSet(),
                    bookmarkedItems = payload.bookmarkedItems.toSet(),
                    readGrammarIds = payload.readGrammarIds.toSet(),
                    readStoryIds = payload.readStoryIds.toSet(),
                    passedExams = payload.passedExams,
                    passedCrossroads = payload.passedCrossroads,
                    srsCards = payload.srsCards,
                    lastLessonId = payload.lastLessonId,
                    quizSessionsCompleted = payload.quizSessionsCompleted.coerceAtLeast(0),
                    bestQuizPercent = payload.bestQuizPercent.coerceIn(0, 100),
                    streakDays = StreakCalculator.effectiveStreak(payload.streakDays, payload.lastStudyDate, LocalDate.now()),
                    lastStudyDate = payload.lastStudyDate,
                    dailyGoal = payload.dailyGoal.coerceIn(3, 50),
                    todayReviewCount = payload.todayReviewCount.coerceAtLeast(0),
                    todayReviewDate = payload.todayReviewDate
                )
            }
        }
    }

    fun resetProgress() {
        update { current ->
            current.copy(
                masteredPhrases = emptySet(),
                bookmarkedItems = emptySet(),
                readGrammarIds = emptySet(),
                readStoryIds = emptySet(),
                passedExams = emptyMap(),
                passedCrossroads = emptyMap(),
                srsCards = emptyMap(),
                lastLessonId = null,
                quizSessionsCompleted = 0,
                bestQuizPercent = 0,
                streakDays = 0,
                lastStudyDate = null,
                todayReviewCount = 0,
                todayReviewDate = null
            )
        }
    }

    private fun update(transform: (UserProgress) -> UserProgress) {
        synchronized(this) {
            val prev = _progress.value
            val next = transform(prev)
            if (next === prev || next == prev) return
            persistDiff(prev, next)
            _progress.value = next
        }
    }

    private fun load(): UserProgress {
        val rawStreak = prefs.getInt(KEY_STREAK_DAYS, 0)
        val lastDate = prefs.getString(KEY_LAST_STUDY_DATE, null)
        val srsRaw = prefs.getString(KEY_SRS_CARDS, null)
        val srsMap = if (srsRaw.isNullOrBlank()) {
            emptyMap()
        } else {
            runCatching { compactJson.decodeFromString(srsMapSerializer, srsRaw) }.getOrDefault(emptyMap())
        }
        val examRaw = prefs.getString(KEY_PASSED_EXAMS, null)
        val examMap = if (examRaw.isNullOrBlank()) {
            emptyMap()
        } else {
            runCatching { compactJson.decodeFromString(examMapSerializer, examRaw) }.getOrDefault(emptyMap())
        }
        val crossroadRaw = prefs.getString(KEY_PASSED_CROSSROADS, null)
        val crossroadMap = if (crossroadRaw.isNullOrBlank()) {
            emptyMap()
        } else {
            runCatching { compactJson.decodeFromString(examMapSerializer, crossroadRaw) }.getOrDefault(emptyMap())
        }

        val savedLangMode = prefs.getString(KEY_NATIVE_LANG_MODE, null)
        val nativeLangMode = if (savedLangMode != null) {
            runCatching { NativeLanguageMode.valueOf(savedLangMode) }.getOrDefault(NativeLanguageMode.BOTH)
        } else {
            if (prefs.getBoolean(KEY_SHOW_BG, true)) NativeLanguageMode.BOTH else NativeLanguageMode.ENGLISH
        }

        return UserProgress(
            masteredPhrases = prefs.getStringSet(KEY_MASTERED, emptySet())?.toSet() ?: emptySet(),
            bookmarkedItems = prefs.getStringSet(KEY_BOOKMARKS, emptySet())?.toSet() ?: emptySet(),
            readGrammarIds = prefs.getStringSet(KEY_GRAMMAR_READ, emptySet())?.toSet() ?: emptySet(),
            readStoryIds = prefs.getStringSet(KEY_STORIES_READ, emptySet())?.toSet() ?: emptySet(),
            passedExams = examMap,
            passedCrossroads = crossroadMap,
            srsCards = srsMap,
            lastLessonId = prefs.getString(KEY_LAST_LESSON, null),
            quizSessionsCompleted = prefs.getInt(KEY_QUIZ_SESSIONS, 0),
            bestQuizPercent = prefs.getInt(KEY_BEST_QUIZ_PCT, 0),
            streakDays = StreakCalculator.effectiveStreak(rawStreak, lastDate, LocalDate.now()),
            lastStudyDate = lastDate,
            dailyGoal = prefs.getInt(KEY_DAILY_GOAL, 10),
            todayReviewCount = prefs.getInt(KEY_TODAY_REVIEWS, 0),
            todayReviewDate = prefs.getString(KEY_TODAY_REVIEWS_DATE, null),
            themeMode = runCatching {
                ThemeMode.valueOf(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            speechSpeed = runCatching {
                SpeechSpeed.valueOf(prefs.getString(KEY_SPEECH_SPEED, SpeechSpeed.NORMAL.name) ?: SpeechSpeed.NORMAL.name)
            }.getOrDefault(SpeechSpeed.NORMAL),
            showTransliteration = prefs.getBoolean(KEY_SHOW_TRANSLIT, true),
            showStressMarks = prefs.getBoolean(KEY_SHOW_STRESS, true),
            nativeLanguageMode = nativeLangMode,
            reminderEnabled = prefs.getBoolean(KEY_REMINDER_ENABLED, false),
            reminderHour = prefs.getInt(KEY_REMINDER_HOUR, 19),
            reminderMinute = prefs.getInt(KEY_REMINDER_MINUTE, 0)
        )
    }

    private fun persistDiff(prev: UserProgress, next: UserProgress) {
        val editor = prefs.edit()
        var dirty = false

        if (next.masteredPhrases != prev.masteredPhrases) {
            editor.putStringSet(KEY_MASTERED, next.masteredPhrases)
            dirty = true
        }
        if (next.bookmarkedItems != prev.bookmarkedItems) {
            editor.putStringSet(KEY_BOOKMARKS, next.bookmarkedItems)
            dirty = true
        }
        if (next.readGrammarIds != prev.readGrammarIds) {
            editor.putStringSet(KEY_GRAMMAR_READ, next.readGrammarIds)
            dirty = true
        }
        if (next.readStoryIds != prev.readStoryIds) {
            editor.putStringSet(KEY_STORIES_READ, next.readStoryIds)
            dirty = true
        }
        if (next.passedExams != prev.passedExams) {
            val examJson = runCatching { compactJson.encodeToString(examMapSerializer, next.passedExams) }.getOrDefault("{}")
            editor.putString(KEY_PASSED_EXAMS, examJson)
            dirty = true
        }
        if (next.passedCrossroads != prev.passedCrossroads) {
            val crossroadJson = runCatching { compactJson.encodeToString(examMapSerializer, next.passedCrossroads) }.getOrDefault("{}")
            editor.putString(KEY_PASSED_CROSSROADS, crossroadJson)
            dirty = true
        }
        if (next.srsCards != prev.srsCards) {
            val srsJson = runCatching { compactJson.encodeToString(srsMapSerializer, next.srsCards) }.getOrDefault("{}")
            editor.putString(KEY_SRS_CARDS, srsJson)
            dirty = true
        }
        if (next.lastLessonId != prev.lastLessonId) {
            editor.putString(KEY_LAST_LESSON, next.lastLessonId)
            dirty = true
        }
        if (next.quizSessionsCompleted != prev.quizSessionsCompleted) {
            editor.putInt(KEY_QUIZ_SESSIONS, next.quizSessionsCompleted)
            dirty = true
        }
        if (next.bestQuizPercent != prev.bestQuizPercent) {
            editor.putInt(KEY_BEST_QUIZ_PCT, next.bestQuizPercent)
            dirty = true
        }
        if (next.streakDays != prev.streakDays) {
            editor.putInt(KEY_STREAK_DAYS, next.streakDays)
            dirty = true
        }
        if (next.lastStudyDate != prev.lastStudyDate) {
            editor.putString(KEY_LAST_STUDY_DATE, next.lastStudyDate)
            dirty = true
        }
        if (next.dailyGoal != prev.dailyGoal) {
            editor.putInt(KEY_DAILY_GOAL, next.dailyGoal)
            dirty = true
        }
        if (next.todayReviewCount != prev.todayReviewCount) {
            editor.putInt(KEY_TODAY_REVIEWS, next.todayReviewCount)
            dirty = true
        }
        if (next.todayReviewDate != prev.todayReviewDate) {
            editor.putString(KEY_TODAY_REVIEWS_DATE, next.todayReviewDate)
            dirty = true
        }
        if (next.themeMode != prev.themeMode) {
            editor.putString(KEY_THEME_MODE, next.themeMode.name)
            dirty = true
        }
        if (next.speechSpeed != prev.speechSpeed) {
            editor.putString(KEY_SPEECH_SPEED, next.speechSpeed.name)
            dirty = true
        }
        if (next.showTransliteration != prev.showTransliteration) {
            editor.putBoolean(KEY_SHOW_TRANSLIT, next.showTransliteration)
            dirty = true
        }
        if (next.showStressMarks != prev.showStressMarks) {
            editor.putBoolean(KEY_SHOW_STRESS, next.showStressMarks)
            dirty = true
        }
        if (next.nativeLanguageMode != prev.nativeLanguageMode) {
            editor.putString(KEY_NATIVE_LANG_MODE, next.nativeLanguageMode.name)
            editor.putBoolean(KEY_SHOW_BG, next.showBulgarianHints)
            dirty = true
        }
        if (next.reminderEnabled != prev.reminderEnabled) {
            editor.putBoolean(KEY_REMINDER_ENABLED, next.reminderEnabled)
            dirty = true
        }
        if (next.reminderHour != prev.reminderHour) {
            editor.putInt(KEY_REMINDER_HOUR, next.reminderHour)
            dirty = true
        }
        if (next.reminderMinute != prev.reminderMinute) {
            editor.putInt(KEY_REMINDER_MINUTE, next.reminderMinute)
            dirty = true
        }

        if (dirty) editor.apply()
    }

    companion object {
        private const val PREFS_NAME = "rus07_progress_v1"
        private const val KEY_MASTERED = "mastered_phrases"
        private const val KEY_BOOKMARKS = "bookmarked_items"
        private const val KEY_GRAMMAR_READ = "read_grammar_ids"
        private const val KEY_STORIES_READ = "read_story_ids"
        private const val KEY_PASSED_EXAMS = "passed_exams_json"
        private const val KEY_PASSED_CROSSROADS = "passed_crossroads_json"
        private const val KEY_SRS_CARDS = "srs_cards_json"
        private const val KEY_LAST_LESSON = "last_lesson_id"
        private const val KEY_QUIZ_SESSIONS = "quiz_sessions"
        private const val KEY_BEST_QUIZ_PCT = "best_quiz_pct"
        private const val KEY_STREAK_DAYS = "streak_days"
        private const val KEY_LAST_STUDY_DATE = "last_study_date"
        private const val KEY_DAILY_GOAL = "daily_goal"
        private const val KEY_TODAY_REVIEWS = "today_reviews"
        private const val KEY_TODAY_REVIEWS_DATE = "today_reviews_date"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_SPEECH_SPEED = "speech_speed"
        private const val KEY_SHOW_TRANSLIT = "show_transliteration"
        private const val KEY_SHOW_STRESS = "show_stress_marks"
        private const val KEY_NATIVE_LANG_MODE = "native_language_mode"
        private const val KEY_SHOW_BG = "show_bulgarian_hints"
        private const val KEY_REMINDER_ENABLED = "reminder_enabled"
        private const val KEY_REMINDER_HOUR = "reminder_hour"
        private const val KEY_REMINDER_MINUTE = "reminder_minute"

        data class ReminderSnapshot(
            val enabled: Boolean,
            val hour: Int,
            val minute: Int,
            val dailyGoal: Int,
            val todayReviews: Int,
            val dueCount: Int
        ) {
            val goalAlreadyMet: Boolean get() = todayReviews >= dailyGoal
        }

        fun readReminderSnapshot(
            context: Context,
            today: LocalDate = LocalDate.now()
        ): ReminderSnapshot {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val enabled = prefs.getBoolean(KEY_REMINDER_ENABLED, false)
            val hour = prefs.getInt(KEY_REMINDER_HOUR, 19)
            val minute = prefs.getInt(KEY_REMINDER_MINUTE, 0)
            val dailyGoal = prefs.getInt(KEY_DAILY_GOAL, 10)
            val todayDate = prefs.getString(KEY_TODAY_REVIEWS_DATE, null)
            val todayReviews = if (todayDate == today.toString()) prefs.getInt(KEY_TODAY_REVIEWS, 0) else 0
            val srsRaw = prefs.getString(KEY_SRS_CARDS, null)
            val dueCount = if (srsRaw.isNullOrBlank()) {
                0
            } else {
                val parser = Json { ignoreUnknownKeys = true }
                val serializer = MapSerializer(String.serializer(), SrsCardState.serializer())
                runCatching {
                    SrsEngine.dueTargets(parser.decodeFromString(serializer, srsRaw), today.toEpochDay()).size
                }.getOrDefault(0)
            }
            return ReminderSnapshot(
                enabled = enabled,
                hour = hour,
                minute = minute,
                dailyGoal = dailyGoal,
                todayReviews = todayReviews,
                dueCount = dueCount
            )
        }
    }
}

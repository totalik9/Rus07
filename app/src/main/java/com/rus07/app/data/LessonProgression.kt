package com.rus07.app.data

import com.rus07.app.data.model.CefrLevel
import com.rus07.app.data.model.Lesson

/**
 * Represents the learner's next actionable step along the A1 -> C1 curriculum.
 */
sealed interface NextLessonStep {
    data class NextLesson(
        val lesson: Lesson,
        val indexInLevel: Int,
        val totalInLevel: Int,
        val masteredCount: Int
    ) : NextLessonStep {
        val totalPhrases: Int get() = lesson.phrases.size
        val isInProgress: Boolean get() = masteredCount > 0 && masteredCount < totalPhrases
    }

    data class TakeCrossroad(
        val crossroadId: String,
        val fromLevel: CefrLevel,
        val unlocksLevel: CefrLevel?
    ) : NextLessonStep

    data object CourseComplete : NextLessonStep
}

/**
 * Pure curriculum sequencing helper shared across Home, Topics, LessonPlayer, and Quiz
 * so every screen agrees on what the learner should tap next.
 */
object LessonProgression {

    fun isLessonCompleted(lesson: Lesson, masteredPhrases: Set<String>): Boolean =
        lesson.phrases.isNotEmpty() && lesson.phrases.all { it.target in masteredPhrases }

    fun masteredCount(lesson: Lesson, masteredPhrases: Set<String>): Int =
        lesson.phrases.count { it.target in masteredPhrases }

    fun positionInLevel(allLessons: List<Lesson>, lesson: Lesson): Pair<Int, Int> {
        val levelLessons = allLessons.filter { it.cefr == lesson.cefr }
        val idx = levelLessons.indexOfFirst { it.id == lesson.id }
        return if (idx >= 0) (idx + 1) to levelLessons.size else 1 to levelLessons.size.coerceAtLeast(1)
    }

    fun nextLevelAfter(level: CefrLevel): CefrLevel? = when (level) {
        CefrLevel.A1 -> CefrLevel.A2
        CefrLevel.A2 -> CefrLevel.B1
        CefrLevel.B1 -> CefrLevel.B2
        CefrLevel.B2 -> CefrLevel.C1
        CefrLevel.C1 -> null
    }

    fun crossroadFromLevel(crossroadId: String): CefrLevel = when (crossroadId) {
        CrossroadProgression.A1_TO_A2 -> CefrLevel.A1
        CrossroadProgression.A2_TO_B1 -> CefrLevel.A2
        CrossroadProgression.B1_TO_B2 -> CefrLevel.B1
        CrossroadProgression.B2_TO_C1 -> CefrLevel.B2
        CrossroadProgression.C1_MASTERY -> CefrLevel.C1
        else -> CefrLevel.A1
    }

    /**
     * Returns the previous unlocked lesson in curriculum order, or null on the first lesson.
     */
    fun previousLesson(
        allLessons: List<Lesson>,
        currentLessonId: String,
        passedCrossroads: Map<String, Int>
    ): Lesson? {
        val idx = allLessons.indexOfFirst { it.id == currentLessonId }
        if (idx <= 0) return null
        val prev = allLessons[idx - 1]
        return prev.takeIf { CrossroadProgression.isLevelUnlocked(it.cefr, passedCrossroads) }
    }

    /**
     * Returns the immediate next step after [currentLessonId]:
     * - Next lesson in the same CEFR level, OR
     * - If this is the last lesson of the level and its Crossroad is not yet passed: [NextLessonStep.TakeCrossroad], OR
     * - If the Crossroad is already passed: first lesson of the next unlocked level, OR
     * - [NextLessonStep.CourseComplete] after the final C1 lesson once C1 Summit is passed.
     */
    fun nextStepAfter(
        allLessons: List<Lesson>,
        currentLessonId: String,
        masteredPhrases: Set<String>,
        passedCrossroads: Map<String, Int>
    ): NextLessonStep? {
        val idx = allLessons.indexOfFirst { it.id == currentLessonId }
        if (idx < 0) return null
        val current = allLessons[idx]
        val nextLesson = allLessons.getOrNull(idx + 1)

        if (nextLesson != null && nextLesson.cefr == current.cefr) {
            val (pos, total) = positionInLevel(allLessons, nextLesson)
            return NextLessonStep.NextLesson(
                lesson = nextLesson,
                indexInLevel = pos,
                totalInLevel = total,
                masteredCount = masteredCount(nextLesson, masteredPhrases)
            )
        }

        // End of a CEFR level: check its Crossroad Pit Stop
        val crossroadId = CrossroadProgression.crossroadAfterLevel(current.cefr)
        if (crossroadId !in passedCrossroads) {
            return NextLessonStep.TakeCrossroad(
                crossroadId = crossroadId,
                fromLevel = current.cefr,
                unlocksLevel = nextLevelAfter(current.cefr)
            )
        }

        if (nextLesson != null && CrossroadProgression.isLevelUnlocked(nextLesson.cefr, passedCrossroads)) {
            val (pos, total) = positionInLevel(allLessons, nextLesson)
            return NextLessonStep.NextLesson(
                lesson = nextLesson,
                indexInLevel = pos,
                totalInLevel = total,
                masteredCount = masteredCount(nextLesson, masteredPhrases)
            )
        }

        return NextLessonStep.CourseComplete
    }

    /**
     * Picks the single best next lesson (or Crossroad) to show on Home and highlight in Topics.
     * - If the learner's last opened unlocked lesson is still incomplete, resume it.
     * - If the last opened lesson is completed, advance forward to the next incomplete unlocked lesson.
     * - If all unlocked lessons are completed, point to the next required Crossroad (or CourseComplete).
     */
    fun recommendedNextStep(
        allLessons: List<Lesson>,
        lastLessonId: String?,
        masteredPhrases: Set<String>,
        passedCrossroads: Map<String, Int>
    ): NextLessonStep? {
        if (allLessons.isEmpty()) return null
        val unlockedLessons = allLessons.filter {
            CrossroadProgression.isLevelUnlocked(it.cefr, passedCrossroads)
        }
        if (unlockedLessons.isEmpty()) return null

        val lastIdx = if (lastLessonId != null) {
            unlockedLessons.indexOfFirst { it.id == lastLessonId }
        } else {
            -1
        }

        val lastLesson = unlockedLessons.getOrNull(lastIdx)
        val chosenLesson = when {
            lastLesson != null && !isLessonCompleted(lastLesson, masteredPhrases) -> lastLesson
            lastIdx >= 0 -> {
                unlockedLessons.drop(lastIdx + 1)
                    .firstOrNull { !isLessonCompleted(it, masteredPhrases) }
                    ?: unlockedLessons.firstOrNull { !isLessonCompleted(it, masteredPhrases) }
            }
            else -> unlockedLessons.firstOrNull { !isLessonCompleted(it, masteredPhrases) }
        }

        if (chosenLesson != null) {
            val (pos, total) = positionInLevel(allLessons, chosenLesson)
            return NextLessonStep.NextLesson(
                lesson = chosenLesson,
                indexInLevel = pos,
                totalInLevel = total,
                masteredCount = masteredCount(chosenLesson, masteredPhrases)
            )
        }

        val nextCrossroad = CrossroadProgression.nextRequiredCrossroadId(passedCrossroads)
        if (nextCrossroad != null) {
            val fromLevel = crossroadFromLevel(nextCrossroad)
            return NextLessonStep.TakeCrossroad(
                crossroadId = nextCrossroad,
                fromLevel = fromLevel,
                unlocksLevel = nextLevelAfter(fromLevel)
            )
        }

        return NextLessonStep.CourseComplete
    }
}

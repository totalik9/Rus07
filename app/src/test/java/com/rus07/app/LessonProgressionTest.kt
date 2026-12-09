package com.rus07.app

import com.rus07.app.data.CrossroadProgression
import com.rus07.app.data.LessonProgression
import com.rus07.app.data.NextLessonStep
import com.rus07.app.data.model.CefrLevel
import com.rus07.app.data.model.Lesson
import com.rus07.app.data.model.Phrase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonProgressionTest {

    private fun makeLesson(id: String, level: CefrLevel, targets: List<String>): Lesson = Lesson(
        id = id,
        level = level.code,
        title = id,
        phrases = targets.map { Phrase(en = "en_$it", target = it) }
    )

    private val sampleLessons = listOf(
        makeLesson("a1-1", CefrLevel.A1, listOf("Привет", "Пока")),
        makeLesson("a1-2", CefrLevel.A1, listOf("Семья", "Мама")),
        makeLesson("a2-1", CefrLevel.A2, listOf("Утро", "Вечер")),
        makeLesson("c1-last", CefrLevel.C1, listOf("Дипломатия"))
    )

    @Test
    fun brandNewLearnerStartsAtFirstA1Lesson() {
        val step = LessonProgression.recommendedNextStep(
            allLessons = sampleLessons,
            lastLessonId = null,
            masteredPhrases = emptySet(),
            passedCrossroads = emptyMap()
        )
        assertTrue(step is NextLessonStep.NextLesson)
        val next = step as NextLessonStep.NextLesson
        assertEquals("a1-1", next.lesson.id)
        assertEquals(1, next.indexInLevel)
        assertEquals(2, next.totalInLevel)
        assertEquals(0, next.masteredCount)
    }

    @Test
    fun resumesLastOpenedLessonWhenPartiallyMastered() {
        val step = LessonProgression.recommendedNextStep(
            allLessons = sampleLessons,
            lastLessonId = "a1-1",
            masteredPhrases = setOf("Привет"),
            passedCrossroads = emptyMap()
        ) as NextLessonStep.NextLesson

        assertEquals("a1-1", step.lesson.id)
        assertEquals(1, step.masteredCount)
        assertTrue(step.isInProgress)
    }

    @Test
    fun autoAdvancesPastCompletedLastLesson() {
        val step = LessonProgression.recommendedNextStep(
            allLessons = sampleLessons,
            lastLessonId = "a1-1",
            masteredPhrases = setOf("Привет", "Пока"),
            passedCrossroads = emptyMap()
        ) as NextLessonStep.NextLesson

        assertEquals("a1-2", step.lesson.id)
        assertEquals(2, step.indexInLevel)
        assertEquals(2, step.totalInLevel)
    }

    @Test
    fun recommendsCrossroadOnceAllUnlockedLessonsCompleted() {
        val step = LessonProgression.recommendedNextStep(
            allLessons = sampleLessons,
            lastLessonId = "a1-2",
            masteredPhrases = setOf("Привет", "Пока", "Семья", "Мама"),
            passedCrossroads = emptyMap()
        )
        assertTrue(step is NextLessonStep.TakeCrossroad)
        val cr = step as NextLessonStep.TakeCrossroad
        assertEquals(CrossroadProgression.A1_TO_A2, cr.crossroadId)
        assertEquals(CefrLevel.A1, cr.fromLevel)
        assertEquals(CefrLevel.A2, cr.unlocksLevel)
    }

    @Test
    fun nextStepAfterMovesWithinLevelThenPromptsCrossroad() {
        val afterFirst = LessonProgression.nextStepAfter(
            allLessons = sampleLessons,
            currentLessonId = "a1-1",
            masteredPhrases = emptySet(),
            passedCrossroads = emptyMap()
        ) as NextLessonStep.NextLesson
        assertEquals("a1-2", afterFirst.lesson.id)

        val afterLastA1Locked = LessonProgression.nextStepAfter(
            allLessons = sampleLessons,
            currentLessonId = "a1-2",
            masteredPhrases = emptySet(),
            passedCrossroads = emptyMap()
        ) as NextLessonStep.TakeCrossroad
        assertEquals(CrossroadProgression.A1_TO_A2, afterLastA1Locked.crossroadId)
        assertEquals(CefrLevel.A2, afterLastA1Locked.unlocksLevel)

        val afterLastA1Unlocked = LessonProgression.nextStepAfter(
            allLessons = sampleLessons,
            currentLessonId = "a1-2",
            masteredPhrases = emptySet(),
            passedCrossroads = mapOf(CrossroadProgression.A1_TO_A2 to 90)
        ) as NextLessonStep.NextLesson
        assertEquals("a2-1", afterLastA1Unlocked.lesson.id)
    }

    @Test
    fun previousLessonReturnsNullOnFirstAndRespectsSequence() {
        assertNull(LessonProgression.previousLesson(sampleLessons, "a1-1", emptyMap()))
        assertEquals("a1-1", LessonProgression.previousLesson(sampleLessons, "a1-2", emptyMap())?.id)
        assertEquals(
            "a1-2",
            LessonProgression.previousLesson(
                sampleLessons,
                "a2-1",
                mapOf(CrossroadProgression.A1_TO_A2 to 85)
            )?.id
        )
    }

    @Test
    fun finalC1LessonPromptsSummitThenCourseComplete() {
        val fourPassed = mapOf(
            CrossroadProgression.A1_TO_A2 to 90,
            CrossroadProgression.A2_TO_B1 to 90,
            CrossroadProgression.B1_TO_B2 to 90,
            CrossroadProgression.B2_TO_C1 to 90
        )
        val summitStep = LessonProgression.nextStepAfter(
            allLessons = sampleLessons,
            currentLessonId = "c1-last",
            masteredPhrases = emptySet(),
            passedCrossroads = fourPassed
        ) as NextLessonStep.TakeCrossroad
        assertEquals(CrossroadProgression.C1_MASTERY, summitStep.crossroadId)
        assertNull(summitStep.unlocksLevel)

        val completeStep = LessonProgression.nextStepAfter(
            allLessons = sampleLessons,
            currentLessonId = "c1-last",
            masteredPhrases = emptySet(),
            passedCrossroads = fourPassed + (CrossroadProgression.C1_MASTERY to 95)
        )
        assertEquals(NextLessonStep.CourseComplete, completeStep)
    }
}

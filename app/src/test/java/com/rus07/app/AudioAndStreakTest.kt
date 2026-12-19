package com.rus07.app

import com.rus07.app.audio.PronunciationMatcher
import com.rus07.app.audio.TtsTextSanitizer
import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.SrsCardState
import com.rus07.app.data.SrsEngine
import com.rus07.app.data.StreakCalculator
import com.rus07.app.data.model.CefrLevel
import com.rus07.app.data.model.GradedReading
import com.rus07.app.data.model.Lesson
import com.rus07.app.data.model.Phrase
import com.rus07.app.data.model.ReadingQuestion
import com.rus07.app.data.model.ReadingSentence
import com.rus07.app.data.model.WordEntry
import com.rus07.app.ui.screens.alphabet.RussianAlphabet
import com.rus07.app.ui.screens.caselab.LabDrillItems
import com.rus07.app.ui.screens.caselab.NounDeclensions
import com.rus07.app.ui.screens.caselab.VerbPairTables
import com.rus07.app.ui.screens.exam.ExamGenerator
import com.rus07.app.ui.screens.exam.ExamSection
import com.rus07.app.ui.util.WordLookupHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AudioAndStreakTest {

    @Test
    fun sanitizerCleansStressMarksAnnotationsArrowsAndEllipses() {
        assertEquals(
            "Спасибо",
            TtsTextSanitizer.sanitize("Спаси́бо")
        )
        assertEquals(
            "Я писал письмо.",
            TtsTextSanitizer.sanitize("Я писа́л письмо́. (несвършен)")
        )
        assertEquals(
            "книга, книги",
            TtsTextSanitizer.sanitize("кни́га → кни́ги")
        )
        assertEquals(
            "Меня зовут",
            TtsTextSanitizer.sanitize("Меня́ зову́т…")
        )
        assertEquals(
            "Где?",
            TtsTextSanitizer.sanitize("Где…?")
        )
    }

    @Test
    fun streakIncrementsOnConsecutiveDaysAndResetsAfterGap() {
        val day1 = LocalDate.of(2026, 5, 10)
        val (s1, d1) = StreakCalculator.nextStreak(0, null, day1)
        assertEquals(1, s1)
        assertEquals("2026-05-10", d1)

        // Same day keeps streak unchanged
        val (sSame, dSame) = StreakCalculator.nextStreak(s1, d1, day1)
        assertEquals(1, sSame)
        assertEquals("2026-05-10", dSame)

        // Next day increments
        val day2 = day1.plusDays(1)
        val (s2, d2) = StreakCalculator.nextStreak(sSame, dSame, day2)
        assertEquals(2, s2)
        assertEquals("2026-05-11", d2)

        // Effective streak stays active on same day and next day, expires after 2+ days
        assertEquals(2, StreakCalculator.effectiveStreak(2, d2, day2))
        assertEquals(2, StreakCalculator.effectiveStreak(2, d2, day2.plusDays(1)))
        assertEquals(0, StreakCalculator.effectiveStreak(2, d2, day2.plusDays(2)))

        // Studying after a gap resets to 1
        val (sReset, dReset) = StreakCalculator.nextStreak(5, d2, day2.plusDays(3))
        assertEquals(1, sReset)
        assertEquals("2026-05-14", dReset)
    }

    @Test
    fun srsEngineExpandsIntervalsAndResetsOnLapse() {
        val day = 20_000L
        val first = SrsEngine.review(null, remembered = true, todayEpochDay = day)
        assertEquals(1, first.box)
        assertEquals(day + 1, first.dueEpochDay)
        assertFalse(SrsEngine.isDue(first, day))
        assertTrue(SrsEngine.isDue(first, day + 1))

        val second = SrsEngine.review(first, remembered = true, todayEpochDay = day + 1)
        assertEquals(2, second.box)
        assertEquals(day + 4, second.dueEpochDay)

        val lapsed = SrsEngine.review(second, remembered = false, todayEpochDay = day + 4)
        assertEquals(0, lapsed.box)
        assertEquals(1, lapsed.lapses)
        assertTrue(SrsEngine.isDue(lapsed, day + 4))

        val dueList = SrsEngine.dueTargets(
            mapOf(
                "later" to SrsCardState(box = 3, dueEpochDay = day + 20),
                "urgent" to SrsCardState(box = 0, dueEpochDay = day + 4, lapses = 2),
                "normal" to SrsCardState(box = 1, dueEpochDay = day + 4)
            ),
            todayEpochDay = day + 4
        )
        assertEquals(listOf("urgent", "normal"), dueList)
    }

    @Test
    fun srsEngineEnqueueIsIdempotentWithZeroFakeLapses() {
        val day = 20_500L
        val queued = SrsEngine.enqueue(null, todayEpochDay = day)
        assertEquals(0, queued.box)
        assertEquals(day, queued.dueEpochDay)
        assertEquals(0, queued.reviews)
        assertEquals(0, queued.lapses)
        assertTrue(SrsEngine.isDue(queued, day))

        val existing = SrsCardState(box = 3, dueEpochDay = day + 7, reviews = 4, lapses = 1)
        assertEquals(existing, SrsEngine.enqueue(existing, todayEpochDay = day))
    }

    @Test
    fun pronunciationMatcherScoresRussianWords() {
        val exact = PronunciationMatcher.evaluate("Сколько это стоит?", "сколько это стоит")
        assertEquals(100, exact.scorePercent)

        val partial = PronunciationMatcher.evaluate("Идёт дождь", "идет снег")
        assertEquals(50, partial.scorePercent)
    }

    @Test
    fun wordLookupFindsExactAndInflectedForms() {
        val dict = listOf(
            WordEntry(en = "book", target = "книга", definitionBg = "книга"),
            WordEntry(en = "house", target = "дом", definitionBg = "къща"),
            WordEntry(en = "water", target = "вода", definitionBg = "вода")
        )
        assertEquals("книга", WordLookupHelper.lookup("книгу", dict).firstOrNull()?.target)
        assertEquals("дом", WordLookupHelper.lookup("дома", dict).firstOrNull()?.target)
        assertEquals("вода", WordLookupHelper.lookup("Вода́", dict).firstOrNull()?.target)
    }

    @Test
    fun russianAlphabetContainsAll33Letters() {
        assertEquals(33, RussianAlphabet.size)
        assertEquals(33, RussianAlphabet.map { it.upper }.toSet().size)
        assertTrue(RussianAlphabet.count { it.isFalseFriend } >= 7)
    }

    @Test
    fun caseAndVerbLabTablesAreCompleteAndValid() {
        assertTrue(NounDeclensions.size >= 10)
        NounDeclensions.forEach { n ->
            assertEquals("Expected 6 Russian cases for ${n.lemma}", 6, n.rows.size)
        }
        assertTrue(VerbPairTables.size >= 9)
        VerbPairTables.forEach { v ->
            assertEquals(6, v.presentForms.size)
            assertEquals(6, v.futurePfForms.size)
        }
        assertTrue(LabDrillItems.size >= 12)
        LabDrillItems.forEach { d ->
            assertTrue("Correct answer missing in options for ${d.sentence}", d.correct in d.options)
            assertEquals(4, d.options.toSet().size)
        }
    }

    @Test
    fun cefrExamGeneratorBuilds16QuestionsAcrossAll4SectionsForEveryLevel() {
        val lessons = CefrLevel.entries.map { lvl ->
            Lesson(
                id = "l_${lvl.code}",
                title = "Topic ${lvl.code}",
                level = lvl.code,
                phrases = (1..8).map { i -> Phrase(en = "${lvl.code} phrase $i", target = "Фраза ${lvl.code} $i") }
            )
        }
        val words = CefrLevel.entries.flatMap { lvl ->
            (1..8).map { i -> WordEntry(en = "${lvl.code} word $i", target = "слово_${lvl.code}_$i", pos = "noun", cefr = lvl.code) }
        }
        val readings = CefrLevel.entries.flatMap { lvl ->
            (1..2).map { s ->
                GradedReading(
                    id = "r_${lvl.code}_$s",
                    level = lvl.code,
                    title = "Story $s",
                    titleEn = "Story $s",
                    sentences = listOf(ReadingSentence("Текст $s", "Текст $s", "Text $s", "Текст $s")),
                    questions = (1..2).map { q ->
                        ReadingQuestion("Q$q?", listOf("A", "B", "C", "D"), correctIndex = 1)
                    }
                )
            }
        }

        CefrLevel.entries.forEach { lvl ->
            val qs = ExamGenerator.generate(lvl, lessons, words, readings)
            assertEquals("Expected 16 exam questions for ${lvl.code}", 16, qs.size)
            val bySec = qs.groupingBy { it.section }.eachCount()
            assertEquals(4, bySec[ExamSection.VOCABULARY])
            assertEquals(4, bySec[ExamSection.LISTENING])
            assertEquals(4, bySec[ExamSection.GRAMMAR])
            assertEquals(4, bySec[ExamSection.READING])
            qs.forEach { q ->
                assertEquals(4, q.options.size)
                assertTrue(q.correctOption in q.options)
            }
        }
    }

    @Test
    fun cefrExamGeneratorHonorsBulgarianNativeLanguageMode() {
        val lessons = listOf(
            Lesson(
                id = "l_a1",
                title = "A1",
                level = "A1",
                phrases = (1..6).map { i ->
                    Phrase(en = "English phrase $i", bg = "Българска фраза $i", target = "Фраза $i")
                }
            )
        )
        val words = (1..6).map { i ->
            WordEntry(en = "English word $i", definitionBg = "Българска дума $i", target = "дума$i", pos = "noun", cefr = "A1")
        }
        val readings = listOf(
            GradedReading(
                id = "r_a1_1",
                level = "A1",
                title = "История",
                titleEn = "Story",
                sentences = listOf(ReadingSentence("Текст.", "Текст.", "Text.", "Текст.")),
                questions = listOf(
                    ReadingQuestion("Q1?", listOf("A", "B", "C", "D"), correctIndex = 0),
                    ReadingQuestion("Q2?", listOf("A", "B", "C", "D"), correctIndex = 1)
                )
            )
        )
        val qs = ExamGenerator.generate(
            level = CefrLevel.A1,
            lessons = lessons,
            words = words,
            readings = readings,
            nativeLanguageMode = NativeLanguageMode.BULGARIAN
        )
        val vocabQs = qs.filter { it.section == ExamSection.VOCABULARY }
        val listeningQs = qs.filter { it.section == ExamSection.LISTENING }
        assertTrue(vocabQs.all { it.correctOption.startsWith("Българска дума") })
        assertTrue(listeningQs.all { it.correctOption.startsWith("Българска фраза") })
    }
}

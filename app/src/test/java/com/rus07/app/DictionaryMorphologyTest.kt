package com.rus07.app

import com.rus07.app.data.model.GradedReading
import com.rus07.app.data.model.Lesson
import com.rus07.app.data.model.Phrase
import com.rus07.app.data.model.PhraseEntry
import com.rus07.app.data.model.ReadingSentence
import com.rus07.app.data.model.WordEntry
import com.rus07.app.ui.util.DictionaryMorphology
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DictionaryMorphologyTest {

    @Test
    fun searchNormalizationIgnoresYoAndStressMarks() {
        val word = WordEntry(
            en = "still, yet",
            target = "ещё",
            stressed = "ещё",
            transliteration = "yeshchyo",
            pos = "adverb",
            cefr = "A1"
        )
        assertTrue(DictionaryMorphology.matchesQuery(word, DictionaryMorphology.normalizeSearch("еще")))
        assertTrue(DictionaryMorphology.matchesQuery(word, DictionaryMorphology.normalizeSearch("ЕЩЁ")))
        assertFalse(DictionaryMorphology.matchesQuery(word, DictionaryMorphology.normalizeSearch("вода")))

        val stressedWord = WordEntry(
            en = "green",
            target = "зелёный",
            stressed = "зелёный",
            transliteration = "zelyonyy",
            pos = "adjective",
            cefr = "A1"
        )
        assertTrue(DictionaryMorphology.matchesQuery(stressedWord, DictionaryMorphology.normalizeSearch("зеленый")))
    }

    @Test
    fun extractsVerbAspectPartnerCleanly() {
        assertEquals("догадаться", DictionaryMorphology.extractAspectPartner("impf ↔ догадаться"))
        assertEquals("делать", DictionaryMorphology.extractAspectPartner("pf ↔ де́лать"))
        assertNull(DictionaryMorphology.extractAspectPartner("m · gen. стола́"))
        assertNull(DictionaryMorphology.extractAspectPartner(""))
    }

    @Test
    fun buildsSixCasePreviewForRegularNounsAndSkipsIndeclinables() {
        val kniga = WordEntry(en = "book", target = "книга", pos = "noun", grammarNote = "f · gen. кни́ги")
        val knigaCases = DictionaryMorphology.nounDeclensionPreview(kniga).toMap()
        assertEquals(6, knigaCases.size)
        assertEquals("книги", knigaCases["Gen (нет)"])
        assertEquals("книге", knigaCases["Dat (кому)"])
        assertEquals("книгу", knigaCases["Acc (вижу)"])
        assertEquals("книгой", knigaCases["Ins (с кем/чем)"])
        assertEquals("книге", knigaCases["Prep (о/в)"])

        val rossiya = WordEntry(en = "Russia", target = "Россия", pos = "noun", grammarNote = "f")
        val rossiyaCases = DictionaryMorphology.nounDeclensionPreview(rossiya).toMap()
        assertEquals("России", rossiyaCases["Prep (о/в)"])

        val kofe = WordEntry(en = "coffee", target = "кофе", pos = "noun", grammarNote = "m · gen. ко́фе")
        assertTrue(DictionaryMorphology.nounDeclensionPreview(kofe).isEmpty())

        val vremya = WordEntry(en = "time", target = "время", pos = "noun", grammarNote = "n · gen. вре́мени")
        assertTrue(DictionaryMorphology.nounDeclensionPreview(vremya).isEmpty())
    }

    @Test
    fun findsContextualSentencesAcrossLessonsDialoguesAndStories() {
        val word = WordEntry(en = "book", target = "книга", pos = "noun", cefr = "A1")
        val lessons = listOf(
            Lesson(
                id = "l1",
                title = "Culture",
                level = "B1",
                phrases = listOf(
                    Phrase(en = "I read an interesting book.", target = "Я читаю интересную книгу.", stressed = "Я чита́ю интере́сную кни́гу.", bg = "Чета интересна книга.")
                )
            )
        )
        val dialogues = listOf(
            PhraseEntry(en = "Where is my book?", target = "Где моя книга?", stressed = "Где моя́ кни́га?", level = "A1")
        )
        val stories = listOf(
            GradedReading(
                id = "s1",
                level = "B1",
                title = "В библиотеке",
                titleEn = "At the Library",
                sentences = listOf(
                    ReadingSentence(ru = "На столе лежала старая книга.", stressed = "На столе́ лежа́ла ста́рая кни́га.", en = "An old book lay on the table.")
                )
            )
        )

        val found = DictionaryMorphology.findContextualSentences(word, lessons, dialogues, stories, maxResults = 3)
        assertEquals(3, found.size)
        assertTrue(found.any { it.sourceLabel.contains("Lesson") })
        assertTrue(found.any { it.sourceLabel.contains("Dialogue") })
        assertTrue(found.any { it.sourceLabel.contains("Story") })
    }
}

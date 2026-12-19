package com.rus07.app

import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.model.CefrLevel
import com.rus07.app.data.model.Phrase
import com.rus07.app.data.model.WordEntry
import com.rus07.app.ui.screens.exam.ExamGenerator
import com.rus07.app.ui.screens.exam.ExamSection
import com.rus07.app.ui.screens.quiz.QuizGenerator
import com.rus07.app.ui.screens.quiz.QuizMode
import com.rus07.app.ui.screens.quiz.TaggedQuizItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuizGeneratorTest {

    private val samplePhrases = listOf(
        Phrase(en = "Hello", target = "Привет", transliteration = "privet"),
        Phrase(en = "Thank you", target = "Спасибо", transliteration = "spasibo"),
        Phrase(en = "How much is it?", target = "Сколько это стоит?", transliteration = "skol'ko eto stoit?"),
        Phrase(en = "Good morning", target = "Доброе утро", transliteration = "dobroye utro"),
        Phrase(en = "Coffee", target = "Кофе", transliteration = "kofe"),
        Phrase(en = "Bread", target = "Хлеб", transliteration = "khleb")
    )

    @Test
    fun generatesUniqueOptionsContainingCorrectAnswerInAllModes() {
        for (mode in QuizMode.entries) {
            val questions = QuizGenerator.generate(
                sourcePhrases = samplePhrases,
                distractorPool = samplePhrases,
                mode = mode,
                count = 5,
                random = Random(42)
            )
            assertEquals(5, questions.size)
            questions.forEach { q ->
                assertEquals(4, q.options.size)
                assertEquals("Duplicate options in $q", 4, q.options.toSet().size)
                assertTrue("Correct answer missing in $q", q.correctOption in q.options)
                when (mode) {
                    QuizMode.RU_TO_EN, QuizMode.LISTENING -> assertEquals(q.phrase.en, q.correctOption)
                    QuizMode.EN_TO_RU, QuizMode.WORD_BUILDER, QuizMode.TYPING -> assertEquals(q.phrase.target, q.correctOption)
                    QuizMode.CLOZE -> {
                        assertTrue("Blank placeholder missing in ${q.prompt}", q.prompt.contains("_____"))
                        assertTrue("Target word not in phrase", q.phrase.target.contains(q.correctOption))
                    }
                }
                if (mode == QuizMode.WORD_BUILDER) {
                    assertTrue(q.expectedTiles.isNotEmpty())
                    assertTrue(q.scrambledTiles.containsAll(q.expectedTiles))
                }
            }
        }
    }

    @Test
    fun typedAnswerMatchingIsLenientOnCaseStressAndYo() {
        assertTrue(QuizGenerator.isTypedAnswerCorrect("Идёт дождь", "идет дождь"))
        assertTrue(QuizGenerator.isTypedAnswerCorrect("Сколько это стоит?", "  сколько это стоит  "))
        assertTrue(QuizGenerator.isTypedAnswerCorrect("Спасибо", "Спаси́бо!"))
        assertFalse(QuizGenerator.isTypedAnswerCorrect("Спасибо", "Пожалуйста"))
        assertFalse(QuizGenerator.isTypedAnswerCorrect("Привет", ""))
    }

    @Test
    fun deduplicatesIdenticalDistractorTranslations() {
        val dupPool = listOf(
            Phrase(en = "Hello", target = "Привет"),
            Phrase(en = "Hello", target = "Здравствуйте"),
            Phrase(en = "Bye", target = "Пока"),
            Phrase(en = "Water", target = "Вода"),
            Phrase(en = "Tea", target = "Чай")
        )
        val questions = QuizGenerator.generate(
            sourcePhrases = listOf(dupPool.first()),
            distractorPool = dupPool,
            mode = QuizMode.RU_TO_EN,
            count = 1,
            random = Random(7)
        )
        assertEquals(1, questions.size)
        val opts = questions.first().options
        assertEquals(4, opts.size)
        assertEquals(4, opts.toSet().size)
        assertTrue("Hello" in opts)
    }

    @Test
    fun sameLevelDistractorsPreventA1LeakageIntoC1Quizzes() {
        val a1Items = listOf(
            TaggedQuizItem(Phrase(en = "Snow", target = "Снег"), CefrLevel.A1, "noun"),
            TaggedQuizItem(Phrase(en = "Bread", target = "Хлеб"), CefrLevel.A1, "noun"),
            TaggedQuizItem(Phrase(en = "Tea", target = "Чай"), CefrLevel.A1, "noun"),
            TaggedQuizItem(Phrase(en = "Water", target = "Вода"), CefrLevel.A1, "noun")
        )
        val c1Items = listOf(
            TaggedQuizItem(Phrase(en = "Freedom is linked to responsibility", target = "Свобода связана с ответственностью"), CefrLevel.C1, "noun"),
            TaggedQuizItem(Phrase(en = "Deep contradiction", target = "Глубокое противоречие с реальностью"), CefrLevel.C1, "noun"),
            TaggedQuizItem(Phrase(en = "Strategic advantage", target = "Обладать стратегической ценностью"), CefrLevel.C1, "noun"),
            TaggedQuizItem(Phrase(en = "Maintain confidentiality", target = "Соблюдать строгую конфиденциальностью"), CefrLevel.C1, "noun"),
            TaggedQuizItem(Phrase(en = "Moral choice", target = "Руководствоваться нравственностью"), CefrLevel.C1, "noun")
        )
        val combinedPool = a1Items + c1Items
        val a1EnSet = a1Items.map { it.phrase.en }.toSet()
        val a1RuSet = a1Items.map { it.phrase.target }.toSet()

        val mcQuestions = QuizGenerator.generateTagged(c1Items, combinedPool, QuizMode.RU_TO_EN, count = 4, random = Random(9))
        mcQuestions.forEach { q ->
            q.options.forEach { opt ->
                assertFalse("A1 distractor '$opt' leaked into C1 MC question!", opt in a1EnSet)
            }
        }

        val clozeQuestions = QuizGenerator.generateTagged(c1Items, combinedPool, QuizMode.CLOZE, count = 4, random = Random(9))
        clozeQuestions.forEach { q ->
            q.options.forEach { opt ->
                assertFalse("A1 distractor '$opt' leaked into C1 Cloze question!", opt in a1RuSet)
            }
        }
    }

    @Test
    fun returnsEmptyListForEmptySource() {
        val questions = QuizGenerator.generate(
            sourcePhrases = emptyList(),
            distractorPool = samplePhrases,
            mode = QuizMode.RU_TO_EN
        )
        assertTrue(questions.isEmpty())
    }

    @Test
    fun honorsBulgarianNativeLanguageModeInQuizGeneration() {
        val bilingual = listOf(
            Phrase(en = "Hello", bg = "Здравей", target = "Привет"),
            Phrase(en = "Thank you", bg = "Благодаря", target = "Спасибо"),
            Phrase(en = "Water", bg = "Вода", target = "Вода"),
            Phrase(en = "Tea", bg = "Чай", target = "Чай"),
            Phrase(en = "Bread", bg = "Хляб", target = "Хлеб")
        )
        val ruToBg = QuizGenerator.generate(
            sourcePhrases = bilingual,
            distractorPool = bilingual,
            mode = QuizMode.RU_TO_EN,
            count = 4,
            random = Random(11),
            nativeLanguageMode = NativeLanguageMode.BULGARIAN
        )
        val bgValues = bilingual.map { it.bg }.toSet()
        ruToBg.forEach { q ->
            assertEquals(q.phrase.bg, q.correctOption)
            assertTrue(q.options.all { it in bgValues })
        }

        val bgToRu = QuizGenerator.generate(
            sourcePhrases = bilingual,
            distractorPool = bilingual,
            mode = QuizMode.EN_TO_RU,
            count = 4,
            random = Random(11),
            nativeLanguageMode = NativeLanguageMode.BULGARIAN
        )
        bgToRu.forEach { q ->
            assertEquals(q.phrase.bg, q.prompt)
            assertEquals(q.phrase.target, q.correctOption)
        }
    }

    @Test
    fun usesExampleSentenceForSingleWordDictionaryCloze() {
        val dictItems = listOf(
            TaggedQuizItem(Phrase(en = "book", target = "книга"), CefrLevel.A1, "noun", exampleSentence = "Я читаю книгу."),
            TaggedQuizItem(Phrase(en = "water", target = "вода"), CefrLevel.A1, "noun", exampleSentence = "Дай мне воду."),
            TaggedQuizItem(Phrase(en = "house", target = "дом"), CefrLevel.A1, "noun", exampleSentence = "Это мой дом."),
            TaggedQuizItem(Phrase(en = "coffee", target = "кофе"), CefrLevel.A1, "noun", exampleSentence = "Я пью кофе.")
        )
        val qs = QuizGenerator.generateTagged(
            sourceItems = listOf(dictItems.first()),
            distractorPool = dictItems,
            mode = QuizMode.CLOZE,
            count = 1,
            random = Random(3)
        )
        assertEquals(1, qs.size)
        val q = qs.first()
        assertEquals("Я читаю _____.", q.prompt)
        assertEquals("книгу", q.correctOption)
        assertEquals("книга", q.phrase.target)
        assertEquals("Я читаю книгу.", q.audioTarget)
    }

    @Test
    fun injectsFalseFriendTrapAndSemanticNeighborsInQuiz() {
        val gora = TaggedQuizItem(
            phrase = Phrase(en = "mountain", bg = "планина", target = "гора"),
            level = CefrLevel.A1,
            pos = "noun",
            bgTrapEn = "forest",
            bgTrapBg = "гора (лес)",
            bgContrastNote = "RU «гора» = планина · БГ «гора» = RU «лес»",
            semanticNeighbors = listOf("скала", "река")
        )
        val pool = listOf(
            gora,
            TaggedQuizItem(Phrase(en = "cliff", bg = "скала", target = "скала"), CefrLevel.A1, "noun"),
            TaggedQuizItem(Phrase(en = "river", bg = "река", target = "река"), CefrLevel.A1, "noun"),
            TaggedQuizItem(Phrase(en = "shoe", bg = "обувка", target = "обувь"), CefrLevel.A1, "noun"),
            TaggedQuizItem(Phrase(en = "lamp", bg = "лампа", target = "лампа"), CefrLevel.A1, "noun")
        )

        val qBoth = QuizGenerator.generateTagged(
            sourceItems = listOf(gora),
            distractorPool = pool,
            mode = QuizMode.RU_TO_EN,
            count = 1,
            random = Random(1),
            nativeLanguageMode = NativeLanguageMode.BOTH
        ).single()
        assertEquals("forest", qBoth.trapOption)
        assertTrue("Expected trap distractor 'forest' in ${qBoth.options}", "forest" in qBoth.options)
        assertTrue("Expected semantic neighbor 'cliff' in ${qBoth.options}", "cliff" in qBoth.options)
        assertTrue("Expected semantic neighbor 'river' in ${qBoth.options}", "river" in qBoth.options)
        assertTrue(qBoth.trapExplanation.contains("планина"))

        val qBg = QuizGenerator.generateTagged(
            sourceItems = listOf(gora),
            distractorPool = pool,
            mode = QuizMode.RU_TO_EN,
            count = 1,
            random = Random(1),
            nativeLanguageMode = NativeLanguageMode.BULGARIAN
        ).single()
        assertEquals("гора (лес)", qBg.trapOption)
        assertTrue("Expected BG trap distractor in ${qBg.options}", "гора (лес)" in qBg.options)
        assertEquals("планина", qBg.correctOption)

        val qEnOnly = QuizGenerator.generateTagged(
            sourceItems = listOf(gora),
            distractorPool = pool,
            mode = QuizMode.RU_TO_EN,
            count = 1,
            random = Random(1),
            nativeLanguageMode = NativeLanguageMode.ENGLISH
        ).single()
        assertEquals(null, qEnOnly.trapOption)
        assertEquals("", qEnOnly.trapExplanation)
    }

    @Test
    fun examGeneratorIncludesFalseFriendTrapAndSemanticNeighbors() {
        val gora = WordEntry(
            en = "mountain",
            target = "гора",
            stressed = "гора́",
            pos = "noun",
            cefr = "B2",
            definitionBg = "планина",
            cognateKind = "false_friend",
            bgTrapEn = "forest",
            bgTrapBg = "гора (лес)",
            bgContrastNote = "RU «гора» = планина · БГ «гора» = RU «лес»",
            semanticNeighbors = listOf("скала", "река")
        )
        val words = listOf(
            gora,
            WordEntry(en = "cliff", target = "скала", pos = "noun", cefr = "B2", definitionBg = "скала"),
            WordEntry(en = "river", target = "река", pos = "noun", cefr = "B2", definitionBg = "река"),
            WordEntry(en = "shoe", target = "обувь", pos = "noun", cefr = "B2", definitionBg = "обувки"),
            WordEntry(en = "lamp", target = "лампа", pos = "noun", cefr = "B2", definitionBg = "лампа")
        )
        val examQs = ExamGenerator.generate(
            level = CefrLevel.B2,
            lessons = emptyList(),
            words = words,
            readings = emptyList(),
            random = Random(5),
            nativeLanguageMode = NativeLanguageMode.BULGARIAN
        ).filter { it.section == ExamSection.VOCABULARY }

        val goraQ = examQs.firstOrNull { it.audioText == "гора" }
            ?: error("Expected гора in B2 vocabulary exam questions")
        assertEquals("планина", goraQ.correctOption)
        assertTrue("Expected BG trap option in ${goraQ.options}", "гора (лес)" in goraQ.options)
        assertTrue("Expected semantic neighbor 'скала' in ${goraQ.options}", "скала" in goraQ.options)
        assertTrue("Expected contrast note in explanation: ${goraQ.explanation}", goraQ.explanation.contains("БГ «гора»"))
    }
}

package com.rus07.app

import com.rus07.app.data.CrossroadProgression
import com.rus07.app.data.model.CefrLevel
import com.rus07.app.data.model.CrossroadCheckpoint
import com.rus07.app.data.model.GradedReading
import com.rus07.app.data.model.GrammarPack
import com.rus07.app.data.model.LanguagePack
import com.rus07.app.data.model.PhraseEntry
import com.rus07.app.data.model.WordEntry
import com.rus07.app.ui.util.RussianText
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ContentAssetsIntegrityTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    private fun assetFile(relativePath: String): File {
        val candidates = listOf(
            File("src/main/assets/$relativePath"),
            File("app/src/main/assets/$relativePath")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate asset $relativePath from ${File(".").absolutePath}")
    }

    private fun readAsset(relativePath: String): String =
        assetFile(relativePath).readText(Charsets.UTF_8)

    private fun assertValidGifAsset(relativePath: String) {
        val file = assetFile(relativePath)
        val bytes = file.readBytes()
        assertTrue("GIF file too small: $relativePath", bytes.size > 64)
        val header = bytes.copyOfRange(0, 6).toString(Charsets.US_ASCII)
        assertEquals("Invalid GIF header in $relativePath", "GIF89a", header)
        val width = (bytes[6].toInt() and 0xFF) or ((bytes[7].toInt() and 0xFF) shl 8)
        val height = (bytes[8].toInt() and 0xFF) or ((bytes[9].toInt() and 0xFF) shl 8)
        assertTrue("Expected positive GIF dimensions in $relativePath", width > 0 && height > 0)
        assertEquals("Missing GIF trailer byte (0x3B) in $relativePath", 0x3B.toByte(), bytes.last())
        val ascii = bytes.toString(Charsets.ISO_8859_1)
        assertTrue("Missing NETSCAPE2.0 animation loop block in $relativePath", ascii.contains("NETSCAPE2.0"))
        var frames = 0
        for (i in 0 until bytes.size - 2) {
            if (bytes[i] == 0x21.toByte() && bytes[i + 1] == 0xF9.toByte() && bytes[i + 2] == 0x04.toByte()) {
                frames++
            }
        }
        assertTrue("Expected multi-frame GIF in $relativePath, found $frames frames", frames >= 2)
    }

    @Test
    fun lessonsPackCoversA1ThroughC1Completely() {
        val pack = json.decodeFromString(LanguagePack.serializer(), readAsset("content/lessons/russian.json"))
        val grammarPack = json.decodeFromString(GrammarPack.serializer(), readAsset("content/expansion/grammar.json"))
        val validGrammarIds = grammarPack.sections.map { it.id }.toSet()

        assertEquals(30, pack.lessons.size)
        assertEquals(pack.lessonCount, pack.lessons.size)

        val byLevel = pack.byLevel()
        CefrLevel.entries.forEach { lvl ->
            assertEquals("Expected 6 lessons for ${lvl.code}", 6, byLevel[lvl].orEmpty().size)
        }

        pack.lessons.forEach { lesson ->
            assertTrue("Missing GIF on lesson ${lesson.id}", lesson.gif.isNotBlank())
            assertValidGifAsset(lesson.gif)
            assertTrue("Missing related grammar links on ${lesson.id}", lesson.relatedGrammarIds.isNotEmpty())
            lesson.relatedGrammarIds.forEach { gid ->
                assertTrue("Unknown grammar id '$gid' on ${lesson.id}", gid in validGrammarIds)
            }
        }

        val allPhrases = pack.allPhrases()
        assertEquals(300, allPhrases.size)
        assertEquals(300, allPhrases.map { it.target }.toSet().size)
        assertEquals(300, allPhrases.map { it.en }.toSet().size)
        allPhrases.forEach { p ->
            assertTrue("Blank target in $p", p.target.isNotBlank())
            assertTrue("Blank en in $p", p.en.isNotBlank())
            assertTrue("Blank bg in $p", p.bg.isNotBlank())
            assertTrue("Blank transliteration in $p", p.transliteration.isNotBlank())
            assertTrue("Blank stressed in $p", p.stressed.isNotBlank())
            assertEquals("Stressed text mismatch for ${p.target}", p.target, RussianText.stripStress(p.stressed))
            if (p.gif.isNotBlank()) {
                assertValidGifAsset(p.gif)
            }
        }
        assertTrue("Expected at least 120 lesson phrases with BG->RU contrast hints", allPhrases.count { it.bgContrast.isNotBlank() } >= 120)
    }

    @Test
    fun dictionaryHas3000CefrGradedWordsWithStressAndRoots() {
        val words = json.decodeFromString(
            ListSerializer(WordEntry.serializer()),
            readAsset("content/expansion/words.json")
        )
        assertEquals(3000, words.size)
        assertEquals(3000, words.map { it.target }.toSet().size)

        val byCefr = words.groupingBy { it.cefr }.eachCount()
        assertEquals(500, byCefr["A1"])
        assertEquals(500, byCefr["A2"])
        assertEquals(600, byCefr["B1"])
        assertEquals(700, byCefr["B2"])
        assertEquals(700, byCefr["C1"])

        val validLevels = CefrLevel.entries.map { it.code }.toSet()
        words.forEach { w ->
            assertTrue("Blank target: $w", w.target.isNotBlank())
            assertTrue("Blank en for ${w.target}", w.en.isNotBlank())
            assertTrue("Blank transliteration for ${w.target}", w.transliteration.isNotBlank())
            assertTrue("Blank pos for ${w.target}", w.pos.isNotBlank())
            assertTrue("Invalid cefr ${w.cefr} for ${w.target}", w.cefr in validLevels)
            assertEquals("Stressed mismatch for ${w.target}", w.target, RussianText.stripStress(w.stressed))
        }
        assertEquals("Expected 100% Bulgarian definitions across all 3,000 words", 3000, words.count { it.definitionBg.isNotBlank() })
        val allTargets = words.map { it.target }.toSet()
        val ruOnlyChars = setOf('ы', 'э', 'ё', 'Ы', 'Э', 'Ё')
        words.forEach { w ->
            assertFalse("Russian-only letter in definitionBg of ${w.target}: ${w.definitionBg}", w.definitionBg.any { it in ruOnlyChars })
            assertFalse("Unstripped BulTreeBank -(се) marker in ${w.target}: ${w.definitionBg}", w.definitionBg.contains("-("))
            if (w.isFalseFriend) {
                assertTrue("Missing bgTrapEn on false friend ${w.target}", w.bgTrapEn.isNotBlank())
                assertTrue("Missing bgTrapBg on false friend ${w.target}", w.bgTrapBg.isNotBlank())
                assertTrue("Missing bgContrastNote on false friend ${w.target}", w.bgContrastNote.isNotBlank())
            }
            w.semanticNeighbors.forEach { nb ->
                assertTrue("Unknown semantic neighbor '$nb' on ${w.target}", nb in allTargets)
            }
        }
        assertTrue("Expected at least 50 RU<->BG false friends", words.count { it.isFalseFriend } >= 50)
        assertTrue("Expected at least 800 RU<->BG cognates", words.count { it.isCognate } >= 800)
        assertTrue("Expected at least 2,900 words with BulTreeBank bgLemmas", words.count { it.bgLemmas.isNotEmpty() } >= 2900)
        assertTrue("Expected at least 2,400 words with WordNet/BulTreeBank semantic neighbors", words.count { it.semanticNeighbors.isNotEmpty() } >= 2400)
        assertTrue("Expected at least 500 root-family linked words", words.count { it.rootFamily.isNotBlank() } >= 500)
    }

    @Test
    fun expansionDialoguesCoverA1ToC1AndAreUnique() {
        val phrases = json.decodeFromString(
            ListSerializer(PhraseEntry.serializer()),
            readAsset("content/expansion/phrases.json")
        )
        assertEquals(60, phrases.size)
        assertEquals(60, phrases.map { it.target }.toSet().size)
        val validLevels = CefrLevel.entries.map { it.code }.toSet()
        phrases.forEach { p ->
            assertTrue(p.target.isNotBlank())
            assertTrue(p.en.isNotBlank())
            assertTrue(p.bg.isNotBlank())
            assertTrue(p.speaker == "A" || p.speaker == "B")
            assertTrue("Invalid level ${p.level}", p.level in validLevels)
            assertTrue(p.transliteration.isNotBlank())
            assertEquals(p.target, RussianText.stripStress(p.stressed))
        }
        assertTrue("Expected at least 30 dialogues with BG->RU contrast hints", phrases.count { it.bgContrast.isNotBlank() } >= 30)
    }

    @Test
    fun gradedReadingsCoverAllFiveCefrLevels() {
        val readings = json.decodeFromString(
            ListSerializer(GradedReading.serializer()),
            readAsset("content/expansion/readings.json")
        )
        assertEquals(10, readings.size)
        CefrLevel.entries.forEach { lvl ->
            assertEquals("Expected 2 readings for ${lvl.code}", 2, readings.count { it.level == lvl.code })
        }
        readings.forEach { story ->
            assertTrue(story.title.isNotBlank())
            assertTrue(story.titleEn.isNotBlank())
            assertValidGifAsset(story.gif)
            assertTrue(story.sentences.size >= 5)
            assertTrue(story.questions.size >= 2)
            story.sentences.forEach { s ->
                assertEquals(s.ru, RussianText.stripStress(s.stressed))
                assertTrue(s.en.isNotBlank() && s.bg.isNotBlank())
            }
            story.questions.forEach { q ->
                assertTrue(q.correctIndex in q.options.indices)
            }
        }
        assertTrue("Expected at least 30 reading sentences with BG->RU contrast hints", readings.flatMap { it.sentences }.count { it.bgContrast.isNotBlank() } >= 30)
    }

    @Test
    fun grammarPackCoversA1ToC1WithCleanBilingualText() {
        val pack = json.decodeFromString(
            GrammarPack.serializer(),
            readAsset("content/expansion/grammar.json")
        )
        assertEquals(36, pack.sections.size)
        assertEquals(36, pack.sections.map { it.id }.toSet().size)
        val validLevels = CefrLevel.entries.map { it.code }.toSet()

        val mixedScriptRegex = Regex("[А-Яа-яЁё][A-Za-z]|[A-Za-z][А-Яа-яЁё]")
        pack.sections.forEach { section ->
            assertTrue("Blank title for ${section.id}", section.title.isNotBlank())
            assertTrue("Blank titleEn for ${section.id}", section.titleEn.isNotBlank())
            assertTrue("Blank body for ${section.id}", section.body.isNotBlank())
            assertTrue("Blank bodyEn for ${section.id}", section.bodyEn.isNotBlank())
            assertTrue("No examples for ${section.id}", section.examples.isNotEmpty())
            assertTrue("Unexpected level ${section.level} in ${section.id}", section.level in validLevels)
            assertFalse(
                "Mixed Latin/Cyrillic in ${section.id}: ${section.title}",
                mixedScriptRegex.containsMatchIn(section.title)
            )
            assertFalse(
                "Mixed Latin/Cyrillic in ${section.id} body",
                mixedScriptRegex.containsMatchIn(section.body)
            )
            if (section.gif.isNotBlank()) {
                assertValidGifAsset(section.gif)
            }
            assertTrue("Missing key pattern in ${section.id}", section.pattern.isNotBlank())
            assertTrue("Missing pitfallEn in ${section.id}", section.pitfallEn.isNotBlank())
            assertTrue("Missing pitfallBg in ${section.id}", section.pitfallBg.isNotBlank())
            val qc = section.quickCheck ?: error("Missing quickCheck in ${section.id}")
            assertTrue("Blank quickCheck promptEn in ${section.id}", qc.promptEn.isNotBlank())
            assertTrue("Blank quickCheck audioText in ${section.id}", qc.audioText.isNotBlank())
            assertEquals("QuickCheck stress mismatch in ${section.id}", qc.sentenceRu, RussianText.stripStress(qc.sentenceStressed))
            assertEquals("Expected 4 quickCheck options in ${section.id}", 4, qc.options.size)
            assertEquals("Duplicate quickCheck options in ${section.id}", 4, qc.options.toSet().size)
            assertTrue("QuickCheck correctOption missing in ${section.id}", qc.correctOption in qc.options)
            section.examples.forEach { ex ->
                assertTrue(ex.ru.isNotBlank())
                assertTrue(ex.ipa.isNotBlank())
                assertTrue(ex.bg.isNotBlank())
                assertTrue("Blank English example in ${section.id}", ex.en.isNotBlank())
                assertEquals(ex.ru, RussianText.stripStress(ex.stressed))
                assertFalse(
                    "Truncated IPA 'j ' found in ${section.id}: ${ex.ipa}",
                    ex.ipa.startsWith("j ")
                )
            }
        }
    }

    @Test
    fun allBundledGifsDecodeCleanly() {
        val gifDir = assetFile("gifs")
        val files = gifDir.listFiles { f -> f.extension.equals("gif", ignoreCase = true) }.orEmpty()
        assertTrue("Expected at least 26 GIF assets, found ${files.size}", files.size >= 26)
        files.forEach { f ->
            assertValidGifAsset("gifs/${f.name}")
        }
    }

    @Test
    fun crossroadsCoverAllFiveGatesWithValidStressAndLinks() {
        val checkpoints = json.decodeFromString(
            ListSerializer(CrossroadCheckpoint.serializer()),
            readAsset("content/expansion/crossroads.json")
        )
        val lessonIds = json.decodeFromString(
            LanguagePack.serializer(),
            readAsset("content/lessons/russian.json")
        ).lessons.map { it.id }.toSet()
        val grammarIds = json.decodeFromString(
            GrammarPack.serializer(),
            readAsset("content/expansion/grammar.json")
        ).sections.map { it.id }.toSet()

        assertEquals(5, checkpoints.size)
        assertEquals(CrossroadProgression.ORDERED_IDS, checkpoints.sortedBy { it.order }.map { it.id })

        val seenChallengeIds = mutableSetOf<String>()
        checkpoints.forEach { cp ->
            assertEquals("Expected 12 challenges in ${cp.id}", 12, cp.challenges.size)
            assertTrue("Expected essentials summary in ${cp.id}", cp.essentials.size >= 3)
            assertTrue("Pass threshold should be 75..90 in ${cp.id}", cp.passThresholdPercent in 75..90)
            cp.challenges.forEach { ch ->
                assertTrue("Duplicate challenge id ${ch.id}", seenChallengeIds.add(ch.id))
                assertTrue("Blank audioText in ${ch.id}", ch.audioText.isNotBlank())
                assertTrue("Blank essentialNoteEn in ${ch.id}", ch.essentialNoteEn.isNotBlank())
                assertTrue("Blank essentialNoteBg in ${ch.id}", ch.essentialNoteBg.isNotBlank())
                assertEquals("Expected 4 options in ${ch.id}", 4, ch.options.size)
                assertEquals("Duplicate options in ${ch.id}", 4, ch.options.toSet().size)
                assertTrue("correctOption missing from options in ${ch.id}", ch.correctOption in ch.options)
                assertEquals("Stress mismatch in ${ch.id}", ch.promptRu, RussianText.stripStress(ch.promptStressed))
                assertTrue("Unknown lesson ${ch.relatedLessonId} in ${ch.id}", ch.relatedLessonId in lessonIds)
                assertTrue("Unknown grammar ${ch.relatedGrammarId} in ${ch.id}", ch.relatedGrammarId in grammarIds)
            }
        }
        assertEquals(60, seenChallengeIds.size)
    }
}

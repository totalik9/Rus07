package com.rus07.app.ui.util

import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.model.WordEntry

/**
 * Helpers for Russian stress marks (ударение), English/Bulgarian gloss formatting,
 * and tap-a-word dictionary matching.
 */
object RussianText {
    const val STRESS_MARK = "\u0301"

    fun stripStress(text: String): String = text.replace(STRESS_MARK, "")

    fun display(target: String, stressed: String, showStress: Boolean): String {
        return if (showStress && stressed.isNotBlank()) stressed else target
    }

    fun primaryTranslation(en: String, bg: String, mode: NativeLanguageMode): String {
        return when (mode) {
            NativeLanguageMode.ENGLISH -> en
            NativeLanguageMode.BULGARIAN -> bg.ifBlank { en }
            NativeLanguageMode.BOTH -> en
        }
    }

    fun secondaryBulgarian(bg: String, mode: NativeLanguageMode): String? {
        return when (mode) {
            NativeLanguageMode.BOTH -> bg.takeIf { it.isNotBlank() }
            else -> null
        }
    }

    private val wordTokenRegex = Regex("[А-Яа-яЁё\\-\\u0301]+")
    private val nonMatchCharsRegex = Regex("[^а-яa-z0-9\\s\\-]")
    private val multiSpaceRegex = Regex("\\s+")

    fun extractCyrillicWords(sentence: String): List<String> {
        return wordTokenRegex.findAll(sentence)
            .map { stripStress(it.value) }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()
    }

    fun normalizeForMatch(raw: String): String {
        return stripStress(raw)
            .lowercase()
            .replace('ё', 'е')
            .replace(nonMatchCharsRegex, "")
            .replace(multiSpaceRegex, " ")
            .trim()
    }
}

/**
 * Matches a Russian word token (including common inflected forms) against the bundled dictionary.
 */
object WordLookupHelper {
    private val indexLock = Any()
    private var cachedSource: List<WordEntry>? = null
    private var cachedEntries: List<Pair<String, WordEntry>> = emptyList()
    private var cachedExactMap: Map<String, List<WordEntry>> = emptyMap()

    private fun getIndex(dictionary: List<WordEntry>): Pair<Map<String, List<WordEntry>>, List<Pair<String, WordEntry>>> {
        synchronized(indexLock) {
            if (cachedSource === dictionary) {
                return cachedExactMap to cachedEntries
            }
            val pairs = dictionary.map { RussianText.normalizeForMatch(it.target) to it }
            val exactMap = pairs.groupBy({ it.first }, { it.second })
            cachedSource = dictionary
            cachedEntries = pairs
            cachedExactMap = exactMap
            return exactMap to pairs
        }
    }

    fun lookup(token: String, dictionary: List<WordEntry>): List<WordEntry> {
        val clean = RussianText.normalizeForMatch(token)
        if (clean.isEmpty()) return emptyList()

        val (exactMap, normalizedPairs) = getIndex(dictionary)
        val exact = exactMap[clean]
        if (!exact.isNullOrEmpty()) return exact

        // Prefix/stem heuristic for Russian case/verb inflections (e.g., книгу -> книга, дома -> дом)
        val stemLen = when {
            clean.length >= 6 -> clean.length - 2
            clean.length >= 4 -> clean.length - 1
            else -> clean.length
        }
        val stem = clean.take(stemLen)
        if (stem.length < 3) return emptyList()

        return normalizedPairs
            .asSequence()
            .filter { (norm, _) ->
                norm.startsWith(stem) || (norm.length >= 3 && clean.startsWith(norm))
            }
            .map { it.second }
            .sortedBy { kotlin.math.abs(it.target.length - clean.length) }
            .take(5)
            .toList()
    }
}

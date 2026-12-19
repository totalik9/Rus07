package com.rus07.app.ui.util

import com.rus07.app.data.model.GradedReading
import com.rus07.app.data.model.Lesson
import com.rus07.app.data.model.PhraseEntry
import com.rus07.app.data.model.WordEntry

data class ContextualSentence(
    val ru: String,
    val stressed: String,
    val en: String,
    val bg: String,
    val sourceLabel: String
)

/**
 * Pure Russian dictionary helper for gold-standard learner UX:
 * - ё/е-tolerant & stress-insensitive search normalization
 * - Clickable verb aspect partner extraction (impf ↔ pf)
 * - 6-case singular declension quick preview for regular nouns
 * - Live contextual sentence lookup across lessons, dialogues & graded stories
 */
object DictionaryMorphology {

    private val velarOrSibilant = setOf('г', 'к', 'х', 'ж', 'ч', 'ш', 'щ')
    private val sibilantOrC = setOf('ж', 'ч', 'ш', 'щ', 'ц')
    private val wordTokenRegex = Regex("[а-яё]+")
    private val aspectTokenSplitRegex = Regex("[,;·\\s]+")
    private val explicitGenRegex = Regex("gen\\.\\s*([^·,;]+)")

    // High-frequency Russian animate masculine nouns (2nd declension, Acc. sg. == Gen. sg.)
    private val animateMasculineNouns = setOf(
        "брат", "сын", "друг", "ребёнок", "ребенок", "мальчик", "учитель", "ученик", "врач",
        "человек", "отец", "бог", "старик", "начальник", "солдат", "генерал", "капитан", "парень",
        "муж", "немец", "гость", "командир", "писатель", "президент", "герой", "враг", "доктор",
        "автор", "мужик", "лейтенант", "профессор", "король", "офицер", "полковник", "поэт",
        "дед", "дурак", "гражданин", "министр", "председатель", "майор", "художник", "конь",
        "представитель", "студент", "инженер", "чёрт", "черт", "царь", "противник", "сотрудник",
        "еврей", "мастер", "руководитель", "житель", "специалист", "артист", "кот", "читатель",
        "работник", "водитель", "приятель", "журналист", "следователь", "шофёр", "шофер",
        "инспектор", "актёр", "актер", "волк", "сержант", "коммунист", "пёс", "пес", "заместитель",
        "крестьянин", "свидетель", "вождь", "пассажир", "молодец", "помощник", "воин", "медведь",
        "лидер", "преступник", "депутат", "американец", "шеф", "вор", "редактор", "бандит",
        "император", "лев", "агент", "князь", "моряк", "владелец", "клиент", "кандидат", "заяц",
        "ангел", "губернатор", "кролик", "внук", "рыцарь", "супруг", "охотник", "идиот",
        "собеседник", "бригадир", "москвич", "дьявол", "режиссёр", "режиссер", "прокурор",
        "иностранец", "музыкант", "принц", "корреспондент", "барон", "посетитель", "олень",
        "турист", "монах", "охранник", "старичок", "козёл", "козел", "раб", "слон", "подросток",
        "подполковник", "курсант", "фашист", "жених", "уж", "директор", "сосед", "товарищ",
        "партнёр", "партнер", "преподаватель", "зритель", "родитель", "покупатель", "адвокат",
        "участник", "чиновник", "эксперт", "пациент", "орёл", "орел", "тигр", "комар", "жук",
        "кит", "бык", "петух", "попугай", "господь"
    )

    fun normalizeSearch(text: String): String =
        RussianText.stripStress(text)
            .trim()
            .lowercase()
            .replace('ё', 'е')

    private val bgDefiniteAndPluralSuffixes = listOf(
        "овете", "евете", "ищата", "ата", "ята", "ото", "ето", "ите", "ете",
        "ът", "ят", "та", "то", "те", "ове", "еве", "ия", "ият"
    )
    private val bgVerbSuffixes = listOf(
        "ваме", "вате", "ват", "яме", "яте", "ят", "аме", "ате", "ат",
        "еме", "ете", "ем", "еш", "иш", "им", "ите", "ах", "ях", "ох", "их",
        "ал", "ял", "ил", "ел"
    )

    /**
     * Generates candidate Bulgarian dictionary lemmas from an inflected Bulgarian query
     * (definite articles -ът/-та/-то/-те, plurals -ове/-и/-е, adjective gender forms, and
     * present/past verb forms like "книгите" -> "книга", "четат" -> "чета", "градовете" -> "град").
     * Matched against BulTreeBank/CLASSLA `bgLemmas` for exact, noise-free inflection search.
     */
    fun bulgarianLemmaCandidates(normalizedQuery: String): Set<String> {
        val q = normalizedQuery.trim()
        if (q.length < 3 || q.contains(' ')) return emptySet()
        // Only run Bulgarian inflection stripping on Cyrillic single-word queries
        if (q.any { it !in 'а'..'я' && it != 'ъ' && it != 'ь' }) return emptySet()

        val out = linkedSetOf(q)
        fun addIfValid(s: String) {
            if (s.length >= 2) out.add(s)
        }

        // 1. Strip Bulgarian postposed definite articles & plurals
        for (suf in bgDefiniteAndPluralSuffixes) {
            if (q.endsWith(suf) && q.length - suf.length >= 2) {
                val base = q.dropLast(suf.length)
                addIfValid(base)
                // Reconstruct feminine -а / -я or neuter -о / -е singular from plural definite (-ите -> -а/-я/-о/-е)
                if (suf == "ите" || suf == "ете") {
                    addIfValid("${base}а")
                    addIfValid("${base}я")
                    addIfValid("${base}о")
                    addIfValid("${base}е")
                }
                if (suf == "ата" || suf == "ята") {
                    addIfValid("${base}а")
                    addIfValid("${base}я")
                    addIfValid("${base}о")
                }
                if (suf == "ото" || suf == "ето") {
                    addIfValid("${base}о")
                    addIfValid("${base}е")
                }
                if (suf == "та" && base.endsWith("и")) {
                    addIfValid(base.dropLast(1) + "а")
                }
            }
        }

        // 2. Simple plural / masculine short definite / adjective gender endings (-и, -а, -я, -о, -е)
        if (q.length >= 4) {
            val stem1 = q.dropLast(1)
            when (q.last()) {
                'и' -> {
                    addIfValid(stem1)
                    addIfValid("${stem1}а")
                    addIfValid("${stem1}я")
                    addIfValid("${stem1}о")
                    addIfValid("${stem1}е")
                    // Velar palatalization in Bulgarian plurals: книги -> книга, ръце -> ръка
                    if (stem1.endsWith("ц")) addIfValid(stem1.dropLast(1) + "к")
                }
                'а', 'я', 'о', 'е' -> {
                    addIfValid(stem1)
                    if (q.last() == 'е') {
                        addIfValid("${stem1}а")
                        if (stem1.endsWith("ц")) addIfValid(stem1.dropLast(1) + "ка")
                    }
                }
            }
        }

        // 3. Common Bulgarian verb inflections -> 1sg dictionary citation lemma (-а/-я/-ам/-ям/-м)
        for (suf in bgVerbSuffixes) {
            if (q.endsWith(suf) && q.length - suf.length >= 2) {
                val stem = q.dropLast(suf.length)
                addIfValid("${stem}а")
                addIfValid("${stem}я")
                addIfValid("${stem}ам")
                addIfValid("${stem}ям")
                addIfValid("${stem}вам")
                addIfValid("${stem}м")
            }
        }
        if (q.length >= 4 && (q.endsWith("е") || q.endsWith("и"))) {
            val stem = q.dropLast(1)
            addIfValid("${stem}а")
            addIfValid("${stem}я")
        }

        return out
    }

    fun matchesQuery(word: WordEntry, normalizedQuery: String): Boolean {
        if (normalizedQuery.isEmpty()) return true
        if (normalizeSearch(word.target).contains(normalizedQuery) ||
            normalizeSearch(word.en).contains(normalizedQuery) ||
            normalizeSearch(word.transliteration).contains(normalizedQuery) ||
            normalizeSearch(word.definitionBg).contains(normalizedQuery) ||
            normalizeSearch(word.rootFamily).contains(normalizedQuery) ||
            normalizeSearch(word.grammarNote).contains(normalizedQuery) ||
            word.bgLemmas.any { it.contains(normalizedQuery) }
        ) {
            return true
        }
        if (word.bgLemmas.isEmpty()) return false
        val bgCandidates = bulgarianLemmaCandidates(normalizedQuery)
        return bgCandidates.isNotEmpty() && word.bgLemmas.any { it in bgCandidates }
    }

    /**
     * Extracts the aspect partner from OpenRussian grammar notes like "impf ↔ догадаться"
     * or "pf ↔ де́лать". Returns the clean plain Russian verb or null.
     */
    fun extractAspectPartner(grammarNote: String): String? {
        val idx = grammarNote.indexOf('↔')
        if (idx < 0) return null
        val tail = grammarNote.substring(idx + 1).trim()
        val firstToken = tail.split(aspectTokenSplitRegex).firstOrNull()?.trim().orEmpty()
        val cleaned = RussianText.stripStress(firstToken)
        return cleaned.takeIf { it.length >= 2 }
    }

    /**
     * Produces a 6-case singular quick-reference preview for regular Russian nouns.
     * Uses the explicit genitive from `grammarNote` (e.g. "m · gen. стола́") when available,
     * handles animate masculine accusative (= genitive) and stressed vs. unstressed sibilant
     * instrumental endings (-ом/-ем, -ой/-ей), and skips indeclinable/irregular/adjectival nouns.
     */
    fun nounDeclensionPreview(word: WordEntry): List<Pair<String, String>> {
        if (!word.pos.equals("noun", ignoreCase = true)) return emptyList()
        val plain = RussianText.stripStress(word.target).trim()
        if (plain.length < 3 || plain.contains(' ') || plain.contains('-')) return emptyList()

        val note = word.grammarNote.lowercase()
        val explicitGenRaw = explicitGenRegex
            .find(word.grammarNote)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            ?.takeIf { it.length >= 2 }
        val explicitGen = explicitGenRaw
            ?.let { RussianText.stripStress(it) }
            ?.takeIf { it.length >= 2 }

        // Skip indeclinable, plural-only, adjectival (-ого/-его), and irregular -мя neuter nouns
        if (explicitGen != null && explicitGen.equals(plain, ignoreCase = true)) {
            return emptyList()
        }
        if (explicitGen != null && (explicitGen.endsWith("ого") || explicitGen.endsWith("его"))) {
            return emptyList()
        }
        if (note.startsWith("pl") || plain.endsWith("мя")) {
            return emptyList()
        }

        val last = plain.last()
        val hasExplicitGender = note.startsWith("f ") || note.startsWith("f·") || note == "f" ||
            note.startsWith("n ") || note.startsWith("n·") || note == "n" ||
            note.startsWith("m ") || note.startsWith("m·") || note == "m"
        val isFem = if (hasExplicitGender) {
            note.startsWith("f ") || note.startsWith("f·") || note == "f"
        } else {
            last == 'а' || last == 'я'
        }
        val isNeut = if (hasExplicitGender) {
            note.startsWith("n ") || note.startsWith("n·") || note == "n"
        } else {
            last == 'о' || last == 'е'
        }
        val isMasc = !isFem && !isNeut
        val isEndingStressed = explicitGenRaw?.endsWith(RussianText.STRESS_MARK) == true ||
            word.stressed.trim().endsWith(RussianText.STRESS_MARK)
        val isAnimateMasc = isMasc && (
            plain.lowercase() in animateMasculineNouns ||
                note.contains("anim")
            )

        return when {
            (isFem || isMasc) && plain.endsWith("ия") -> {
                val stem = plain.dropLast(2)
                listOf(
                    "Nom (кто/что)" to plain,
                    "Gen (нет)" to (explicitGen ?: "${stem}ии"),
                    "Dat (кому)" to "${stem}ии",
                    "Acc (вижу)" to "${stem}ию",
                    "Ins (с кем/чем)" to "${stem}ией",
                    "Prep (о/в)" to "${stem}ии"
                )
            }
            (isFem || isMasc) && last == 'а' -> {
                val stem = plain.dropLast(1)
                val stemLast = stem.lastOrNull() ?: ' '
                val genEnd = if (stemLast in velarOrSibilant) "и" else "ы"
                val insEnd = if (stemLast in sibilantOrC && !isEndingStressed) "ей" else "ой"
                listOf(
                    "Nom (кто/что)" to plain,
                    "Gen (нет)" to (explicitGen ?: "$stem$genEnd"),
                    "Dat (кому)" to "${stem}е",
                    "Acc (вижу)" to "${stem}у",
                    "Ins (с кем/чем)" to "$stem$insEnd",
                    "Prep (о/в)" to "${stem}е"
                )
            }
            (isFem || isMasc) && last == 'я' -> {
                val stem = plain.dropLast(1)
                listOf(
                    "Nom (кто/что)" to plain,
                    "Gen (нет)" to (explicitGen ?: "${stem}и"),
                    "Dat (кому)" to "${stem}е",
                    "Acc (вижу)" to "${stem}ю",
                    "Ins (с кем/чем)" to if (isEndingStressed) "${stem}ёй" else "${stem}ей",
                    "Prep (о/в)" to "${stem}е"
                )
            }
            isFem && last == 'ь' -> {
                val stem = plain.dropLast(1)
                listOf(
                    "Nom (кто/что)" to plain,
                    "Gen (нет)" to (explicitGen ?: "${stem}и"),
                    "Dat (кому)" to "${stem}и",
                    "Acc (вижу)" to plain,
                    "Ins (с кем/чем)" to "${stem}ью",
                    "Prep (о/в)" to "${stem}и"
                )
            }
            isNeut && plain.endsWith("ие") -> {
                val stem = plain.dropLast(2)
                listOf(
                    "Nom (кто/что)" to plain,
                    "Gen (нет)" to (explicitGen ?: "${stem}ия"),
                    "Dat (кому)" to "${stem}ию",
                    "Acc (вижу)" to plain,
                    "Ins (с кем/чем)" to "${stem}ием",
                    "Prep (о/в)" to "${stem}ии"
                )
            }
            isNeut && last == 'о' -> {
                val stem = plain.dropLast(1)
                listOf(
                    "Nom (кто/что)" to plain,
                    "Gen (нет)" to (explicitGen ?: "${stem}а"),
                    "Dat (кому)" to "${stem}у",
                    "Acc (вижу)" to plain,
                    "Ins (с кем/чем)" to "${stem}ом",
                    "Prep (о/в)" to "${stem}е"
                )
            }
            isNeut && last == 'е' -> {
                val stem = plain.dropLast(1)
                listOf(
                    "Nom (кто/что)" to plain,
                    "Gen (нет)" to (explicitGen ?: "${stem}я"),
                    "Dat (кому)" to "${stem}ю",
                    "Acc (вижу)" to plain,
                    "Ins (с кем/чем)" to "${stem}ем",
                    "Prep (о/в)" to "${stem}е"
                )
            }
            isMasc && last == 'й' -> {
                val stem = plain.dropLast(1)
                val genForm = explicitGen ?: "${stem}я"
                val prepEnd = if (plain.endsWith("ий")) "и" else "е"
                listOf(
                    "Nom (кто/что)" to plain,
                    "Gen (нет)" to genForm,
                    "Dat (кому)" to "${stem}ю",
                    "Acc (вижу)" to if (isAnimateMasc) genForm else plain,
                    "Ins (с кем/чем)" to "${stem}ем",
                    "Prep (о/в)" to "$stem$prepEnd"
                )
            }
            isMasc && last == 'ь' -> {
                val stem = plain.dropLast(1)
                val genStem = explicitGen?.dropLast(1)?.takeIf { it.length >= 2 } ?: stem
                val genForm = explicitGen ?: "${genStem}я"
                listOf(
                    "Nom (кто/что)" to plain,
                    "Gen (нет)" to genForm,
                    "Dat (кому)" to "${genStem}ю",
                    "Acc (вижу)" to if (isAnimateMasc) genForm else plain,
                    "Ins (с кем/чем)" to if (isEndingStressed) "${genStem}ём" else "${genStem}ем",
                    "Prep (о/в)" to "${genStem}е"
                )
            }
            isMasc && last !in setOf('а', 'я', 'о', 'е', 'у', 'ю', 'и', 'ы', 'э') -> {
                val genStem = explicitGen?.dropLast(1)?.takeIf { it.length >= 2 } ?: plain
                val genForm = explicitGen ?: "${genStem}а"
                val insEnd = if (genStem.lastOrNull() in sibilantOrC && !isEndingStressed) "ем" else "ом"
                listOf(
                    "Nom (кто/что)" to plain,
                    "Gen (нет)" to genForm,
                    "Dat (кому)" to "${genStem}у",
                    "Acc (вижу)" to if (isAnimateMasc) genForm else plain,
                    "Ins (с кем/чем)" to "$genStem$insEnd",
                    "Prep (о/в)" to "${genStem}е"
                )
            }
            else -> emptyList()
        }
    }

    /**
     * Finds up to [maxResults] real Russian sentences across lessons, dialogues, and graded stories
     * containing [word] (exact token match or Russian stem match for ≥4-letter words).
     */
    fun findContextualSentences(
        word: WordEntry,
        lessons: List<Lesson>,
        dialogues: List<PhraseEntry>,
        stories: List<GradedReading>,
        maxResults: Int = 3
    ): List<ContextualSentence> {
        val targetNorm = normalizeSearch(word.target)
        if (targetNorm.length < 2) return emptyList()
        val stem = stemForMatch(targetNorm)
        val results = mutableListOf<ContextualSentence>()
        val seenRu = mutableSetOf<String>()

        fun sentenceMatches(ru: String): Boolean {
            val tokens = wordTokenRegex.findAll(normalizeSearch(ru)).map { it.value }.toList()
            return tokens.any { tok ->
                tok == targetNorm || (stem != null && tok.startsWith(stem) && tok.length <= targetNorm.length + 3)
            }
        }

        for (lesson in lessons) {
            for (p in lesson.phrases) {
                if (results.size >= maxResults) return results
                if (p.target !in seenRu && sentenceMatches(p.target)) {
                    seenRu += p.target
                    results += ContextualSentence(
                        ru = p.target,
                        stressed = p.stressed,
                        en = p.en,
                        bg = p.bg,
                        sourceLabel = "${lesson.cefr.code} Lesson · ${lesson.title}"
                    )
                }
            }
        }
        for (d in dialogues) {
            if (results.size >= maxResults) return results
            if (d.target !in seenRu && sentenceMatches(d.target)) {
                seenRu += d.target
                results += ContextualSentence(
                    ru = d.target,
                    stressed = d.stressed,
                    en = d.en,
                    bg = d.bg,
                    sourceLabel = "${d.level} Roleplay Dialogue"
                )
            }
        }
        for (story in stories) {
            for (s in story.sentences) {
                if (results.size >= maxResults) return results
                if (s.ru !in seenRu && sentenceMatches(s.ru)) {
                    seenRu += s.ru
                    results += ContextualSentence(
                        ru = s.ru,
                        stressed = s.stressed,
                        en = s.en,
                        bg = s.bg,
                        sourceLabel = "${story.level} Story · ${story.titleEn}"
                    )
                }
            }
        }
        return results
    }

    private fun stemForMatch(normWord: String): String? {
        if (normWord.length < 4 || normWord.contains(' ')) return null
        val trimmed = when {
            normWord.endsWith("ться") && normWord.length >= 6 -> normWord.dropLast(4)
            normWord.endsWith("ать") || normWord.endsWith("ять") || normWord.endsWith("ить") || normWord.endsWith("еть") ->
                normWord.dropLast(3)
            normWord.endsWith("ый") || normWord.endsWith("ий") || normWord.endsWith("ой") ->
                normWord.dropLast(2)
            normWord.last() in setOf('а', 'я', 'о', 'е', 'ь', 'й') -> normWord.dropLast(1)
            else -> normWord
        }
        return trimmed.takeIf { it.length >= 4 }
    }
}

package com.rus07.app.ui.screens.expansion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rus07.app.audio.AudioEngine
import com.rus07.app.data.ContentRepository
import com.rus07.app.data.ExpansionRepository
import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.SpeechSpeed
import com.rus07.app.data.SrsCardState
import com.rus07.app.data.UserProgressRepository
import com.rus07.app.data.model.GradedReading
import com.rus07.app.data.model.Lesson
import com.rus07.app.data.model.PhraseEntry
import com.rus07.app.data.model.WordEntry
import com.rus07.app.ui.util.DictionaryMorphology
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class IndexedWord(
    val word: WordEntry,
    val rank: Int,
    val normTarget: String,
    val searchBlob: String,
    val bgLemmaSet: Set<String>,
    val aspectPartner: String?
)

data class ExpansionState(
    val isLoading: Boolean = true,
    val words: List<WordEntry> = emptyList(),
    val indexedWords: List<IndexedWord> = emptyList(),
    val indexedWordsAlpha: List<IndexedWord> = emptyList(),
    val wordLookupMap: Map<String, WordEntry> = emptyMap(),
    val phrases: List<PhraseEntry> = emptyList(),
    val lessons: List<Lesson> = emptyList(),
    val stories: List<GradedReading> = emptyList(),
    val bookmarkedItems: Set<String> = emptySet(),
    val masteredPhrases: Set<String> = emptySet(),
    val srsCards: Map<String, SrsCardState> = emptyMap(),
    val showTransliteration: Boolean = true,
    val showStressMarks: Boolean = true,
    val nativeLanguageMode: NativeLanguageMode = NativeLanguageMode.BOTH,
    val showBulgarianHints: Boolean = true,
    val playingText: String? = null,
    val isPlayingSequence: Boolean = false
)

private data class LoadedExpansion(
    val loaded: Boolean = false,
    val words: List<WordEntry> = emptyList(),
    val indexedWords: List<IndexedWord> = emptyList(),
    val indexedWordsAlpha: List<IndexedWord> = emptyList(),
    val wordLookupMap: Map<String, WordEntry> = emptyMap(),
    val phrases: List<PhraseEntry> = emptyList(),
    val lessons: List<Lesson> = emptyList(),
    val stories: List<GradedReading> = emptyList()
)

@HiltViewModel
class ExpansionViewModel @Inject constructor(
    private val repo: ExpansionRepository,
    private val contentRepo: ContentRepository,
    private val progressRepo: UserProgressRepository,
    private val audio: AudioEngine
) : ViewModel() {

    private val loaded = MutableStateFlow(LoadedExpansion())

    val state: StateFlow<ExpansionState> = combine(
        loaded,
        progressRepo.progress,
        audio.playingText,
        audio.isPlayingSequence
    ) { content, progress, playingText, isSeq ->
        ExpansionState(
            isLoading = !content.loaded,
            words = content.words,
            indexedWords = content.indexedWords,
            indexedWordsAlpha = content.indexedWordsAlpha,
            wordLookupMap = content.wordLookupMap,
            phrases = content.phrases,
            lessons = content.lessons,
            stories = content.stories,
            bookmarkedItems = progress.bookmarkedItems,
            masteredPhrases = progress.masteredPhrases,
            srsCards = progress.srsCards,
            showTransliteration = progress.showTransliteration,
            showStressMarks = progress.showStressMarks,
            nativeLanguageMode = progress.nativeLanguageMode,
            showBulgarianHints = progress.showBulgarianHints,
            playingText = playingText,
            isPlayingSequence = isSeq
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ExpansionState()
    )

    init {
        viewModelScope.launch {
            val words = runCatching { repo.wordsAsync() }.getOrDefault(emptyList())
            val phrases = runCatching { repo.phrasesAsync() }.getOrDefault(emptyList())
            val lessons = runCatching { contentRepo.packAsync().lessons }.getOrDefault(emptyList())
            val stories = runCatching { repo.readingsAsync() }.getOrDefault(emptyList())
            val (lookupMap, indexed, indexedAlpha) = withContext(Dispatchers.Default) {
                val map = words.associateBy { DictionaryMorphology.normalizeSearch(it.target) }
                val idxList = words.mapIndexed { i, w ->
                    val normTarget = DictionaryMorphology.normalizeSearch(w.target)
                    val partner = DictionaryMorphology.extractAspectPartner(w.grammarNote)
                        ?.takeIf { p -> DictionaryMorphology.normalizeSearch(p) in map }
                    val bgLemmasNorm = w.bgLemmas.mapTo(HashSet()) { DictionaryMorphology.normalizeSearch(it) }
                    val blob = buildString {
                        append(normTarget)
                        append('\u0000')
                        append(DictionaryMorphology.normalizeSearch(w.en))
                        append('\u0000')
                        append(DictionaryMorphology.normalizeSearch(w.transliteration))
                        append('\u0000')
                        append(DictionaryMorphology.normalizeSearch(w.definitionBg))
                        if (bgLemmasNorm.isNotEmpty()) {
                            append('\u0000')
                            append(bgLemmasNorm.joinToString(" "))
                        }
                        if (w.bgTrapBg.isNotBlank()) {
                            append('\u0000')
                            append(DictionaryMorphology.normalizeSearch(w.bgTrapBg))
                        }
                        append('\u0000')
                        append(DictionaryMorphology.normalizeSearch(w.rootFamily))
                        append('\u0000')
                        append(DictionaryMorphology.normalizeSearch(w.grammarNote))
                    }
                    IndexedWord(
                        word = w,
                        rank = i + 1,
                        normTarget = normTarget,
                        searchBlob = blob,
                        bgLemmaSet = bgLemmasNorm,
                        aspectPartner = partner
                    )
                }
                Triple(map, idxList, idxList.sortedBy { it.normTarget })
            }
            loaded.value = LoadedExpansion(
                loaded = true,
                words = words,
                indexedWords = indexed,
                indexedWordsAlpha = indexedAlpha,
                wordLookupMap = lookupMap,
                phrases = phrases,
                lessons = lessons,
                stories = stories
            )
        }
    }

    fun toggleSpeak(text: String) = audio.togglePlay(text)
    fun speakSlow(text: String) = audio.playTargetLanguage(text, rateOverride = SpeechSpeed.SLOW.rate)
    fun playDialogue(lines: List<String>) {
        if (audio.isPlayingSequence.value) {
            audio.stop()
        } else {
            audio.playSequence(lines, pauseMs = 700L)
        }
    }
    fun stopAudio() = audio.stop()
    fun toggleBookmark(target: String) = progressRepo.toggleBookmark(target)
    fun toggleMastered(target: String) = progressRepo.toggleMastered(target)
    fun queueForSrs(target: String) = progressRepo.enqueueForSrs(target)
    fun recordReview(target: String, remembered: Boolean) = progressRepo.recordReview(target, remembered)
}

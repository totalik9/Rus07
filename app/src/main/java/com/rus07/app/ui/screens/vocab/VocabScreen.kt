package com.rus07.app.ui.screens.vocab

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rus07.app.audio.AudioEngine
import com.rus07.app.audio.SpeakingPracticeSheet
import com.rus07.app.data.ContentRepository
import com.rus07.app.data.ExpansionRepository
import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.SpeechSpeed
import com.rus07.app.data.UserProgressRepository
import com.rus07.app.data.model.CefrLevel
import com.rus07.app.data.model.Phrase
import com.rus07.app.data.model.WordEntry
import com.rus07.app.ui.components.CompactSearchBar
import com.rus07.app.ui.components.EmptyStateView
import com.rus07.app.ui.components.FlashcardDeck
import com.rus07.app.ui.components.PhraseStudyCard
import com.rus07.app.ui.components.TileShape
import com.rus07.app.ui.components.WordLookupSheet
import com.rus07.app.ui.util.RussianText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TaggedPhrase(
    val phrase: Phrase,
    val level: CefrLevel,
    val lessonTitle: String
)

enum class VocabFilter(val label: String) {
    ALL("All"),
    A1("A1"),
    A2("A2"),
    B1("B1"),
    B2("B2"),
    C1("C1"),
    SAVED("Saved"),
    TO_LEARN("To learn")
}

data class VocabUiState(
    val isLoading: Boolean = true,
    val items: List<TaggedPhrase> = emptyList(),
    val dictionary: List<WordEntry> = emptyList(),
    val masteredPhrases: Set<String> = emptySet(),
    val bookmarkedItems: Set<String> = emptySet(),
    val showTransliteration: Boolean = true,
    val showStressMarks: Boolean = true,
    val nativeLanguageMode: NativeLanguageMode = NativeLanguageMode.BOTH,
    val playingText: String? = null
)

private data class LoadedVocab(
    val loaded: Boolean = false,
    val items: List<TaggedPhrase> = emptyList(),
    val dictionary: List<WordEntry> = emptyList()
)

@HiltViewModel
class VocabViewModel @Inject constructor(
    private val repo: ContentRepository,
    private val expansionRepo: ExpansionRepository,
    private val progressRepo: UserProgressRepository,
    private val audio: AudioEngine
) : ViewModel() {

    private val loadedItems = MutableStateFlow(LoadedVocab())

    val state: StateFlow<VocabUiState> = combine(
        loadedItems,
        progressRepo.progress,
        audio.playingText
    ) { loaded, progress, playingText ->
        VocabUiState(
            isLoading = !loaded.loaded,
            items = loaded.items,
            dictionary = loaded.dictionary,
            masteredPhrases = progress.masteredPhrases,
            bookmarkedItems = progress.bookmarkedItems,
            showTransliteration = progress.showTransliteration,
            showStressMarks = progress.showStressMarks,
            nativeLanguageMode = progress.nativeLanguageMode,
            playingText = playingText
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VocabUiState()
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val all = repo.pack().lessons.flatMap { lesson ->
                lesson.phrases.map { phrase ->
                    TaggedPhrase(phrase = phrase, level = lesson.cefr, lessonTitle = lesson.title)
                }
            }.distinctBy { it.phrase.target }
            val dict = runCatching { expansionRepo.words() }.getOrDefault(emptyList())
            loadedItems.value = LoadedVocab(loaded = true, items = all, dictionary = dict)
        }
    }

    fun shuffle() {
        val current = loadedItems.value
        if (current.items.isNotEmpty()) {
            loadedItems.value = current.copy(items = current.items.shuffled())
        }
    }

    fun togglePlay(target: String) = audio.togglePlay(target)
    fun playSlow(target: String) = audio.playTargetLanguage(target, rateOverride = SpeechSpeed.SLOW.rate)
    fun stopAudio() = audio.stop()
    fun toggleMastered(target: String) = progressRepo.toggleMastered(target)
    fun recordReview(target: String, remembered: Boolean) = progressRepo.recordReview(target, remembered)
    fun toggleBookmark(target: String) = progressRepo.toggleBookmark(target)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VocabScreen(vm: VocabViewModel = hiltViewModel()) {
    val state by vm.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(VocabFilter.ALL) }
    var flashcardMode by rememberSaveable { mutableStateOf(false) }
    var speakingPhrase by remember { mutableStateOf<Phrase?>(null) }
    var lookupPhrase by remember { mutableStateOf<Phrase?>(null) }

    BackHandler(enabled = flashcardMode) {
        vm.stopAudio()
        flashcardMode = false
    }

    DisposableEffect(Unit) {
        onDispose { vm.stopAudio() }
    }

    speakingPhrase?.let { phrase ->
        SpeakingPracticeSheet(
            targetText = phrase.target,
            displayRussian = RussianText.display(phrase.target, phrase.stressed, state.showStressMarks),
            transliteration = if (state.showTransliteration) phrase.transliteration else "",
            translation = RussianText.primaryTranslation(phrase.en, phrase.bg, state.nativeLanguageMode),
            onPlayModel = { vm.togglePlay(phrase.target) },
            onPlaySlow = { vm.playSlow(phrase.target) },
            onDismiss = { speakingPhrase = null }
        )
    }

    lookupPhrase?.let { phrase ->
        WordLookupSheet(
            phrase = phrase,
            dictionary = state.dictionary,
            showStressMarks = state.showStressMarks,
            nativeLanguageMode = state.nativeLanguageMode,
            playingText = state.playingText,
            onSpeak = vm::togglePlay,
            onDismiss = { lookupPhrase = null }
        )
    }

    val normalizedQuery = query.trim().lowercase()
    val filtered = state.items.filter { item ->
        val matchesFilter = when (filter) {
            VocabFilter.ALL -> true
            VocabFilter.A1 -> item.level == CefrLevel.A1
            VocabFilter.A2 -> item.level == CefrLevel.A2
            VocabFilter.B1 -> item.level == CefrLevel.B1
            VocabFilter.B2 -> item.level == CefrLevel.B2
            VocabFilter.C1 -> item.level == CefrLevel.C1
            VocabFilter.SAVED -> item.phrase.target in state.bookmarkedItems
            VocabFilter.TO_LEARN -> item.phrase.target !in state.masteredPhrases
        }
        val matchesQuery = normalizedQuery.isEmpty() ||
            item.phrase.target.lowercase().contains(normalizedQuery) ||
            item.phrase.en.lowercase().contains(normalizedQuery) ||
            item.phrase.bg.lowercase().contains(normalizedQuery) ||
            item.phrase.transliteration.lowercase().contains(normalizedQuery)
        matchesFilter && matchesQuery
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(if (flashcardMode) "Flashcards" else "Practice (${filtered.size})")
                },
                actions = {
                    if (!flashcardMode) {
                        IconButton(onClick = vm::shuffle) {
                            Icon(Icons.Filled.Shuffle, contentDescription = "Shuffle phrases")
                        }
                    }
                    IconButton(onClick = {
                        vm.stopAudio()
                        flashcardMode = !flashcardMode
                    }) {
                        Icon(
                            imageVector = if (flashcardMode) {
                                Icons.AutoMirrored.Filled.FormatListBulleted
                            } else {
                                Icons.Filled.Style
                            },
                            contentDescription = if (flashcardMode) "Show list" else "Flashcard mode"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            flashcardMode -> {
                FlashcardDeck(
                    phrases = filtered.map { it.phrase },
                    showTransliteration = state.showTransliteration,
                    showStressMarks = state.showStressMarks,
                    nativeLanguageMode = state.nativeLanguageMode,
                    playingText = state.playingText,
                    onPlay = vm::togglePlay,
                    onPlaySlow = vm::playSlow,
                    onMarkMastered = { vm.recordReview(it, true) },
                    onReviewResult = vm::recordReview,
                    onSpeakPractice = { speakingPhrase = it },
                    onExit = { flashcardMode = false },
                    modifier = Modifier.padding(padding)
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    item(key = "vocab_controls") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompactSearchBar(
                                query = query,
                                onQueryChange = { query = it },
                                placeholder = "Search Russian, Latin, English, or БГ…"
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(VocabFilter.entries.size) { idx ->
                                    val f = VocabFilter.entries[idx]
                                    FilterChip(
                                        selected = filter == f,
                                        onClick = { filter = f },
                                        label = { Text(f.label) },
                                        shape = TileShape
                                    )
                                }
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item(key = "vocab_empty") {
                            EmptyStateView(
                                title = if (filter == VocabFilter.SAVED) "No saved phrases yet" else "No matching phrases",
                                subtitle = if (filter == VocabFilter.SAVED) {
                                    "Tap the bookmark icon on any phrase to save it here for review."
                                } else {
                                    "Try another search term or switch filters."
                                },
                                actionLabel = "Show all",
                                onAction = {
                                    query = ""
                                    filter = VocabFilter.ALL
                                }
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = filtered,
                            key = { index, item -> "vocab_${index}_${item.phrase.target}" }
                        ) { _, item ->
                            PhraseStudyCard(
                                phrase = item.phrase,
                                isPlaying = state.playingText == item.phrase.target,
                                isMastered = item.phrase.target in state.masteredPhrases,
                                isBookmarked = item.phrase.target in state.bookmarkedItems,
                                showTransliteration = state.showTransliteration,
                                showStressMarks = state.showStressMarks,
                                nativeLanguageMode = state.nativeLanguageMode,
                                onPlay = { vm.togglePlay(item.phrase.target) },
                                onPlaySlow = { vm.playSlow(item.phrase.target) },
                                onToggleMastered = { vm.toggleMastered(item.phrase.target) },
                                onToggleBookmark = { vm.toggleBookmark(item.phrase.target) },
                                onSpeakPractice = { speakingPhrase = item.phrase },
                                onLookupWords = { lookupPhrase = item.phrase },
                                levelTag = "${item.level.code} · ${item.lessonTitle}"
                            )
                        }
                    }
                }
            }
        }
    }
}

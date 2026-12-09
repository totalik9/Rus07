package com.rus07.app.ui.screens.lesson

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rus07.app.audio.AudioEngine
import com.rus07.app.audio.SpeakingPracticeSheet
import com.rus07.app.audio.TtsStatus
import com.rus07.app.data.ContentRepository
import com.rus07.app.data.ExpansionRepository
import com.rus07.app.data.GrammarRepository
import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.SpeechSpeed
import com.rus07.app.data.UserProgressRepository
import com.rus07.app.data.model.GrammarSection
import com.rus07.app.data.model.Lesson
import com.rus07.app.data.model.Phrase
import com.rus07.app.data.model.WordEntry
import com.rus07.app.ui.components.AnimatedGifView
import com.rus07.app.ui.components.EmptyStateView
import com.rus07.app.ui.components.FlashcardDeck
import com.rus07.app.ui.components.LevelBadge
import com.rus07.app.ui.components.PhraseStudyCard
import com.rus07.app.ui.components.TileShape
import com.rus07.app.ui.components.TtsWarningBanner
import com.rus07.app.ui.components.WordLookupSheet
import com.rus07.app.ui.theme.RusSuccessLight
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

data class LessonPlayerState(
    val isLoading: Boolean = true,
    val lesson: Lesson? = null,
    val relatedGrammar: List<GrammarSection> = emptyList(),
    val dictionary: List<WordEntry> = emptyList(),
    val masteredPhrases: Set<String> = emptySet(),
    val bookmarkedItems: Set<String> = emptySet(),
    val showTransliteration: Boolean = true,
    val showStressMarks: Boolean = true,
    val nativeLanguageMode: NativeLanguageMode = NativeLanguageMode.BOTH,
    val playingText: String? = null,
    val isPlayingSequence: Boolean = false,
    val ttsStatus: TtsStatus = TtsStatus.INITIALIZING
)

private data class LoadedLessonBundle(
    val loaded: Boolean = false,
    val lesson: Lesson? = null,
    val relatedGrammar: List<GrammarSection> = emptyList(),
    val dictionary: List<WordEntry> = emptyList()
)

@HiltViewModel
class LessonPlayerViewModel @Inject constructor(
    private val repo: ContentRepository,
    private val expansionRepo: ExpansionRepository,
    private val grammarRepo: GrammarRepository,
    private val progressRepo: UserProgressRepository,
    private val audio: AudioEngine
) : ViewModel() {

    private val loadedBundle = MutableStateFlow(LoadedLessonBundle())

    val state: StateFlow<LessonPlayerState> = combine(
        loadedBundle,
        progressRepo.progress,
        audio.playingText,
        audio.isPlayingSequence,
        audio.ttsStatus
    ) { bundle, progress, playingText, isPlayingSequence, ttsStatus ->
        LessonPlayerState(
            isLoading = !bundle.loaded,
            lesson = bundle.lesson,
            relatedGrammar = bundle.relatedGrammar,
            dictionary = bundle.dictionary,
            masteredPhrases = progress.masteredPhrases,
            bookmarkedItems = progress.bookmarkedItems,
            showTransliteration = progress.showTransliteration,
            showStressMarks = progress.showStressMarks,
            nativeLanguageMode = progress.nativeLanguageMode,
            playingText = playingText,
            isPlayingSequence = isPlayingSequence,
            ttsStatus = ttsStatus
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LessonPlayerState()
    )

    fun load(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val lesson = repo.lessonById(id)
            val allGrammar = runCatching { grammarRepo.sections() }.getOrDefault(emptyList())
            val related = lesson?.relatedGrammarIds
                ?.mapNotNull { gid -> allGrammar.firstOrNull { it.id == gid } }
                .orEmpty()
            val words = runCatching { expansionRepo.words() }.getOrDefault(emptyList())
            loadedBundle.value = LoadedLessonBundle(
                loaded = true,
                lesson = lesson,
                relatedGrammar = related,
                dictionary = words
            )
            if (lesson != null) {
                progressRepo.recordLessonOpened(lesson.id)
            }
        }
    }

    fun togglePlay(target: String) = audio.togglePlay(target)

    fun playSlow(target: String) = audio.playTargetLanguage(target, rateOverride = SpeechSpeed.SLOW.rate)

    fun togglePlayAll(shadowingMode: Boolean) {
        if (audio.isPlayingSequence.value) {
            audio.stop()
        } else {
            val targets = loadedBundle.value.lesson?.phrases?.map { it.target }.orEmpty()
            if (targets.isNotEmpty()) {
                val pauseMs = if (shadowingMode) 2400L else 450L
                audio.playSequence(targets, pauseMs = pauseMs)
            }
        }
    }

    fun stopAudio() = audio.stop()

    fun toggleMastered(target: String) = progressRepo.toggleMastered(target)

    fun recordReview(target: String, remembered: Boolean) = progressRepo.recordReview(target, remembered)

    fun toggleBookmark(target: String) = progressRepo.toggleBookmark(target)

    fun openTtsSettings(context: android.content.Context) {
        audio.openTtsSettings(context)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LessonPlayerScreen(
    lessonId: String,
    onBack: () -> Unit,
    onQuizLesson: (String) -> Unit,
    onOpenGrammarSection: (String) -> Unit,
    vm: LessonPlayerViewModel = hiltViewModel()
) {
    LaunchedEffect(lessonId) { vm.load(lessonId) }
    DisposableEffect(Unit) {
        onDispose { vm.stopAudio() }
    }

    val state by vm.state.collectAsState()
    var flashcardMode by rememberSaveable { mutableStateOf(false) }
    var shadowingMode by rememberSaveable { mutableStateOf(false) }
    var speakingPhrase by remember { mutableStateOf<Phrase?>(null) }
    var lookupPhrase by remember { mutableStateOf<Phrase?>(null) }
    val listState = rememberLazyListState()
    val context = LocalContext.current

    // Auto-scroll LazyColumn when sequential "Play all" advances to a new phrase
    LaunchedEffect(state.playingText, state.isPlayingSequence) {
        val currentLesson = state.lesson
        val active = state.playingText
        if (state.isPlayingSequence && currentLesson != null && active != null && !flashcardMode) {
            val phraseIdx = currentLesson.phrases.indexOfFirst { it.target == active }
            if (phraseIdx >= 0) {
                // +2 offsets the tts_warning and lesson_header items
                listState.animateScrollToItem(phraseIdx + 2)
            }
        }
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.lesson?.title ?: "Topic") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.lesson != null) {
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
                                contentDescription = if (flashcardMode) "List view" else "Flashcards"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        val lesson = state.lesson
        when {
            state.isLoading -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            lesson == null -> {
                EmptyStateView(
                    title = "Topic not found",
                    subtitle = "We couldn't find this lesson in the curriculum.",
                    actionLabel = "Go back",
                    onAction = onBack,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                )
            }
            flashcardMode -> {
                FlashcardDeck(
                    phrases = lesson.phrases,
                    showTransliteration = state.showTransliteration,
                    showStressMarks = state.showStressMarks,
                    nativeLanguageMode = state.nativeLanguageMode,
                    playingText = state.playingText,
                    onPlay = vm::togglePlay,
                    onPlaySlow = vm::playSlow,
                    onMarkMastered = { vm.recordReview(it, true) },
                    onReviewResult = vm::recordReview,
                    onSpeakPractice = { speakingPhrase = it },
                    fallbackGif = lesson.gif,
                    onExit = { flashcardMode = false },
                    modifier = Modifier.padding(padding)
                )
            }
            else -> {
                val masteredInLesson = lesson.phrases.count { it.target in state.masteredPhrases }
                val progress = if (lesson.phrases.isNotEmpty()) {
                    masteredInLesson.toFloat() / lesson.phrases.size.toFloat()
                } else 0f

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "tts_warning") {
                        TtsWarningBanner(
                            status = state.ttsStatus,
                            onOpenSettings = { vm.openTtsSettings(context) }
                        )
                    }

                    item(key = "lesson_header") {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = TileShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (lesson.gif.isNotBlank()) {
                                        AnimatedGifView(
                                            assetPath = lesson.gif,
                                            contentDescription = lesson.title,
                                            animate = true,
                                            modifier = Modifier
                                                .size(56.dp)
                                                .padding(end = 12.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                LevelBadge(text = lesson.cefr.code)
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = "$masteredInLesson / ${lesson.phrases.size} learned",
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                            }
                                            Text(
                                                text = "${(progress * 100).toInt()}%",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (progress >= 1f) RusSuccessLight else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        if (lesson.descriptionEn.isNotBlank()) {
                                            Text(
                                                text = lesson.descriptionEn,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = if (progress >= 1f) RusSuccessLight else MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    strokeCap = StrokeCap.Butt,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(TileShape)
                                )

                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = { vm.togglePlayAll(shadowingMode) },
                                        shape = TileShape,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (state.isPlayingSequence) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            when {
                                                state.isPlayingSequence -> "Stop"
                                                shadowingMode -> "Shadow all"
                                                else -> "Play all"
                                            }
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onQuizLesson(lesson.id) },
                                        shape = TileShape,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            Icons.Filled.Quiz,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Quiz topic")
                                    }
                                }

                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(
                                        selected = shadowingMode,
                                        onClick = { shadowingMode = !shadowingMode },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled.RecordVoiceOver,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text("Shadowing pause (2.4s)") },
                                        shape = TileShape
                                    )
                                    state.relatedGrammar.forEach { gram ->
                                        val label = if (state.nativeLanguageMode == NativeLanguageMode.ENGLISH && gram.titleEn.isNotBlank()) {
                                            gram.titleEn
                                        } else {
                                            gram.title
                                        }
                                        AssistChip(
                                            onClick = { onOpenGrammarSection(gram.id) },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.MenuBook,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            label = { Text(label.substringBefore(" (").substringBefore(":")) },
                                            shape = TileShape
                                        )
                                    }
                                }
                            }
                        }
                    }

                    itemsIndexed(
                        items = lesson.phrases,
                        key = { index, phrase -> "lesson_${lesson.id}_${index}_${phrase.target}" }
                    ) { _, phrase ->
                        PhraseStudyCard(
                            phrase = phrase,
                            isPlaying = state.playingText == phrase.target,
                            isMastered = phrase.target in state.masteredPhrases,
                            isBookmarked = phrase.target in state.bookmarkedItems,
                            showTransliteration = state.showTransliteration,
                            showStressMarks = state.showStressMarks,
                            nativeLanguageMode = state.nativeLanguageMode,
                            onPlay = { vm.togglePlay(phrase.target) },
                            onPlaySlow = { vm.playSlow(phrase.target) },
                            onToggleMastered = { vm.toggleMastered(phrase.target) },
                            onToggleBookmark = { vm.toggleBookmark(phrase.target) },
                            onSpeakPractice = { speakingPhrase = phrase },
                            onLookupWords = { lookupPhrase = phrase }
                        )
                    }
                }
            }
        }
    }
}

package com.rus07.app.ui.screens.reader

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rus07.app.audio.AudioEngine
import com.rus07.app.data.CrossroadProgression
import com.rus07.app.data.ExpansionRepository
import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.UserProgressRepository
import com.rus07.app.data.model.CefrLevel
import com.rus07.app.data.model.GradedReading
import com.rus07.app.data.model.Phrase
import com.rus07.app.data.model.WordEntry
import com.rus07.app.ui.components.AnimatedGifView
import com.rus07.app.ui.components.BgContrastBanner
import com.rus07.app.ui.components.LevelBadge
import com.rus07.app.ui.components.PillShape
import com.rus07.app.ui.components.TileShape
import com.rus07.app.ui.components.WordLookupSheet
import com.rus07.app.ui.theme.RusColors
import com.rus07.app.ui.util.RussianText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReaderUiState(
    val isLoading: Boolean = true,
    val stories: List<GradedReading> = emptyList(),
    val dictionary: List<WordEntry> = emptyList(),
    val readStoryIds: Set<String> = emptySet(),
    val passedCrossroads: Map<String, Int> = emptyMap(),
    val showStressMarks: Boolean = true,
    val nativeLanguageMode: NativeLanguageMode = NativeLanguageMode.BOTH,
    val playingText: String? = null,
    val isPlayingSequence: Boolean = false
)

private data class LoadedReader(
    val loaded: Boolean = false,
    val stories: List<GradedReading> = emptyList(),
    val dictionary: List<WordEntry> = emptyList()
)

@HiltViewModel
class ReaderViewModel @Inject constructor(
    private val expansionRepo: ExpansionRepository,
    private val progressRepo: UserProgressRepository,
    private val audio: AudioEngine
) : ViewModel() {

    private val loaded = MutableStateFlow(LoadedReader())

    val state: StateFlow<ReaderUiState> = combine(
        loaded,
        progressRepo.progress,
        audio.playingText,
        audio.isPlayingSequence
    ) { content, progress, playingText, isSeq ->
        ReaderUiState(
            isLoading = !content.loaded,
            stories = content.stories,
            dictionary = content.dictionary,
            readStoryIds = progress.readStoryIds,
            passedCrossroads = progress.passedCrossroads,
            showStressMarks = progress.showStressMarks,
            nativeLanguageMode = progress.nativeLanguageMode,
            playingText = playingText,
            isPlayingSequence = isSeq
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReaderUiState()
    )

    init {
        viewModelScope.launch {
            val stories = runCatching { expansionRepo.readingsAsync() }.getOrDefault(emptyList())
            val dict = runCatching { expansionRepo.wordsAsync() }.getOrDefault(emptyList())
            loaded.value = LoadedReader(loaded = true, stories = stories, dictionary = dict)
        }
    }

    fun toggleSpeak(text: String) = audio.togglePlay(text)
    fun togglePlayStory(story: GradedReading) {
        if (audio.isPlayingSequence.value) {
            audio.stop()
        } else {
            audio.playSequence(story.sentences.map { it.ru }, pauseMs = 650L)
        }
    }
    fun stopAudio() = audio.stop()
    fun toggleStoryRead(storyId: String) = progressRepo.toggleStoryRead(storyId)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    onOpenCrossroads: (targetLevel: String) -> Unit,
    vm: ReaderViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsState()
    var levelFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var activeStoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var immersionHideTranslations by rememberSaveable { mutableStateOf(false) }
    val peekedSentences = remember { mutableStateMapOf<Int, Boolean>() }
    val answeredQuestions = remember { mutableStateMapOf<String, Int>() }
    var lookupPhrase by remember { mutableStateOf<Phrase?>(null) }
    val listState = rememberLazyListState()

    val activeStory = state.stories.firstOrNull { it.id == activeStoryId }

    BackHandler(enabled = activeStory != null) {
        vm.stopAudio()
        activeStoryId = null
        peekedSentences.clear()
    }

    DisposableEffect(Unit) {
        onDispose { vm.stopAudio() }
    }

    LaunchedEffect(state.playingText, state.isPlayingSequence, activeStoryId) {
        val story = activeStory
        val active = state.playingText
        if (state.isPlayingSequence && story != null && active != null) {
            val idx = story.sentences.indexOfFirst { it.ru == active }
            if (idx >= 0) {
                listState.animateScrollToItem(idx + 1)
            }
        }
    }

    lookupPhrase?.let { phrase ->
        WordLookupSheet(
            phrase = phrase,
            dictionary = state.dictionary,
            showStressMarks = state.showStressMarks,
            nativeLanguageMode = state.nativeLanguageMode,
            playingText = state.playingText,
            onSpeak = vm::toggleSpeak,
            onDismiss = { lookupPhrase = null }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (activeStory != null) {
                            RussianText.display(
                                RussianText.stripStress(activeStory.title),
                                activeStory.title,
                                state.showStressMarks
                            )
                        } else {
                            "Graded Reading (A1–C1)"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        vm.stopAudio()
                        if (activeStory != null) {
                            activeStoryId = null
                            peekedSentences.clear()
                        } else {
                            onBack()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (activeStory == null) {
            val filtered = state.stories.filter { levelFilter == null || it.level == levelFilter }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "reader_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${state.readStoryIds.size} of ${state.stories.size} stories read · Listen, read & check comprehension from A1 to C1",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = levelFilter == null,
                                    onClick = { levelFilter = null },
                                    label = { Text("All") },
                                    shape = TileShape
                                )
                            }
                            items(CefrLevel.entries.size) { idx ->
                                val lvl = CefrLevel.entries[idx]
                                FilterChip(
                                    selected = levelFilter == lvl.code,
                                    onClick = { levelFilter = lvl.code },
                                    label = { Text(lvl.code) },
                                    shape = TileShape
                                )
                            }
                        }
                    }
                }

                items(filtered, key = { it.id }) { story ->
                    val unlocked = CrossroadProgression.isLevelUnlocked(story.cefr, state.passedCrossroads)
                    val isRead = unlocked && story.id in state.readStoryIds
                    val titleText = if (state.showStressMarks) story.title else RussianText.stripStress(story.title)
                    val summary = RussianText.primaryTranslation(story.summaryEn, story.summaryBg, state.nativeLanguageMode)
                    Card(
                        onClick = {
                            if (unlocked) activeStoryId = story.id else onOpenCrossroads(story.level)
                        },
                        shape = TileShape,
                        colors = CardDefaults.cardColors(
                            containerColor = if (unlocked) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            }
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isRead) RusColors.success.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (story.gif.isNotBlank()) {
                                AnimatedGifView(
                                    assetPath = story.gif,
                                    contentDescription = story.titleEn,
                                    animate = false,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .padding(end = 12.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    LevelBadge(text = story.level)
                                    Text(
                                        text = if (unlocked) {
                                            "${story.sentences.size} sentences · ${story.questions.size} checks"
                                        } else {
                                            "Locked · Pass Crossroads to unlock ${story.level}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!unlocked) {
                                        Icon(
                                            Icons.Filled.Lock,
                                            contentDescription = "Locked",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else if (isRead) {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = "Read",
                                            tint = RusColors.success,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = titleText,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                if (story.titleEn.isNotBlank()) {
                                    Text(
                                        text = story.titleEn,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val isRead = activeStory.id in state.readStoryIds
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "story_header") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = TileShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (activeStory.gif.isNotBlank()) {
                                    AnimatedGifView(
                                        assetPath = activeStory.gif,
                                        contentDescription = activeStory.titleEn,
                                        animate = true,
                                        modifier = Modifier
                                            .size(54.dp)
                                            .padding(end = 12.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    LevelBadge(text = "${activeStory.level} Reading")
                                    Text(
                                        text = activeStory.titleEn,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalButton(
                                    onClick = { vm.togglePlayStory(activeStory) },
                                    shape = TileShape,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (state.isPlayingSequence) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (state.isPlayingSequence) "Stop story" else "Listen to story")
                                }
                                FilterChip(
                                    selected = immersionHideTranslations,
                                    onClick = {
                                        immersionHideTranslations = !immersionHideTranslations
                                        peekedSentences.clear()
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Filled.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("Immersion") },
                                    shape = TileShape
                                )
                            }
                        }
                    }
                }

                itemsIndexed(activeStory.sentences, key = { idx, s -> "${activeStory.id}_s_$idx" }) { idx, sentence ->
                    val isPlaying = state.playingText == sentence.ru
                    val showTranslation = !immersionHideTranslations || peekedSentences[idx] == true
                    val displayRu = RussianText.display(sentence.ru, sentence.stressed, state.showStressMarks)
                    val primaryGloss = RussianText.primaryTranslation(sentence.en, sentence.bg, state.nativeLanguageMode)
                    val secondaryBg = RussianText.secondaryBulgarian(sentence.bg, state.nativeLanguageMode)

                    Card(
                        shape = TileShape,
                        colors = CardDefaults.cardColors(
                            containerColor = if (isPlaying) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        border = BorderStroke(
                            if (isPlaying) 2.dp else 1.dp,
                            if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (immersionHideTranslations) {
                                    peekedSentences[idx] = !(peekedSentences[idx] ?: false)
                                }
                                vm.toggleSpeak(sentence.ru)
                            }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = displayRu,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (showTranslation) {
                                Text(
                                    text = primaryGloss,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                                if (secondaryBg != null) {
                                    Text(
                                        text = "БГ: $secondaryBg",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                                if (sentence.bgContrast.isNotBlank() && state.nativeLanguageMode != NativeLanguageMode.ENGLISH) {
                                    BgContrastBanner(
                                        text = sentence.bgContrast,
                                        modifier = Modifier.padding(top = 6.dp)
                                    )
                                }
                            } else {
                                Text(
                                    text = "Tap sentence to hear & peek translation",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    onClick = { vm.toggleSpeak(sentence.ru) },
                                    shape = PillShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "Hear sentence",
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isPlaying) "Stop" else "Hear", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Surface(
                                    onClick = {
                                        lookupPhrase = Phrase(
                                            en = sentence.en,
                                            target = sentence.ru,
                                            stressed = sentence.stressed,
                                            bg = sentence.bg,
                                            bgContrast = sentence.bgContrast
                                        )
                                    },
                                    shape = PillShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.MenuBook,
                                            contentDescription = "Inspect words",
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Words", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }

                if (activeStory.questions.isNotEmpty()) {
                    item(key = "story_quiz_title") {
                        Text(
                            text = "Comprehension check",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    itemsIndexed(activeStory.questions, key = { qIdx, _ -> "${activeStory.id}_q_$qIdx" }) { qIdx, q ->
                        val qKey = "${activeStory.id}_$qIdx"
                        val chosenIdx = answeredQuestions[qKey]
                        Card(
                            shape = TileShape,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (state.showStressMarks) q.question else RussianText.stripStress(q.question),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                q.options.forEachIndexed { optIdx, opt ->
                                    val isCorrect = optIdx == q.correctIndex
                                    val isChosen = optIdx == chosenIdx
                                    val (bg, fg) = when {
                                        chosenIdx == null -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) to MaterialTheme.colorScheme.onSurface
                                        isCorrect -> RusColors.success to RusColors.onSuccess
                                        isChosen -> RusColors.error to RusColors.onError
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f) to MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    Surface(
                                        onClick = { if (chosenIdx == null) answeredQuestions[qKey] = optIdx },
                                        color = bg,
                                        contentColor = fg,
                                        shape = TileShape,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (state.showStressMarks) opt else RussianText.stripStress(opt),
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (chosenIdx != null && isCorrect) Icon(Icons.Filled.Check, contentDescription = "Correct", modifier = Modifier.size(18.dp))
                                            else if (chosenIdx != null && isChosen && !isCorrect) Icon(Icons.Filled.Close, contentDescription = "Wrong", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "story_mark_read") {
                    FilledTonalButton(
                        onClick = { vm.toggleStoryRead(activeStory.id) },
                        shape = TileShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isRead) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (isRead) "Story marked as read" else "Mark story as read")
                    }
                }
            }
        }
    }
}

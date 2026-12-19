package com.rus07.app.ui.screens.review

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rus07.app.audio.AudioEngine
import com.rus07.app.audio.SpeakingPracticeSheet
import com.rus07.app.data.ContentRepository
import com.rus07.app.data.CrossroadProgression
import com.rus07.app.data.ExpansionRepository
import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.SpeechSpeed
import com.rus07.app.data.UserProgressRepository
import com.rus07.app.data.model.Phrase
import com.rus07.app.ui.components.FlashcardDeck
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

data class ReviewUiState(
    val isLoading: Boolean = true,
    val phrases: List<Phrase> = emptyList(),
    val isDueSession: Boolean = true,
    val showTransliteration: Boolean = true,
    val showStressMarks: Boolean = true,
    val nativeLanguageMode: NativeLanguageMode = NativeLanguageMode.BOTH,
    val playingText: String? = null
)

@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val contentRepo: ContentRepository,
    private val expansionRepo: ExpansionRepository,
    private val progressRepo: UserProgressRepository,
    private val audio: AudioEngine
) : ViewModel() {

    private val sessionPhrases = MutableStateFlow<Triple<Boolean, Boolean, List<Phrase>>>(
        Triple(false, true, emptyList())
    )

    val state: StateFlow<ReviewUiState> = combine(
        sessionPhrases,
        progressRepo.progress,
        audio.playingText
    ) { (loaded, isDue, phrases), progress, playingText ->
        ReviewUiState(
            isLoading = !loaded,
            phrases = phrases,
            isDueSession = isDue,
            showTransliteration = progress.showTransliteration,
            showStressMarks = progress.showStressMarks,
            nativeLanguageMode = progress.nativeLanguageMode,
            playingText = playingText
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReviewUiState()
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val pack = contentRepo.pack()
            val corePhrases = pack.allPhrases()
            val dialoguePhrases = runCatching { expansionRepo.phrases() }.getOrDefault(emptyList()).map {
                Phrase(en = it.en, target = it.target, stressed = it.stressed, transliteration = it.transliteration, bg = it.bg)
            }
            val wordPhrases = runCatching { expansionRepo.words() }.getOrDefault(emptyList()).map {
                Phrase(en = it.en, target = it.target, stressed = it.stressed, transliteration = it.transliteration, bg = it.definitionBg)
            }
            // Core phrases listed last so richer lesson phrases (with GIFs & register) take precedence
            val byTarget = (wordPhrases + dialoguePhrases + corePhrases).associateBy { it.target }

            val progress = progressRepo.progress.value
            val dueTargets = progress.dueReviewTargets()
            val duePhrases = dueTargets.mapNotNull { byTarget[it] }.take(20)

            if (duePhrases.isNotEmpty()) {
                sessionPhrases.value = Triple(true, true, duePhrases)
            } else {
                // Warm-up deck: restrict to unlocked CEFR levels so beginners aren't hit with B2/C1 phrases
                val unlockedPhrases = pack.lessons
                    .filter { CrossroadProgression.isLevelUnlocked(it.cefr, progress.passedCrossroads) }
                    .flatMap { it.phrases }
                    .ifEmpty { corePhrases }
                val unmastered = unlockedPhrases.filter { it.target !in progress.masteredPhrases }
                val warmUp = (if (unmastered.isNotEmpty()) unmastered else unlockedPhrases).shuffled().take(10)
                sessionPhrases.value = Triple(true, false, warmUp)
            }
        }
    }

    fun play(target: String) = audio.togglePlay(target)
    fun playSlow(target: String) = audio.playTargetLanguage(target, rateOverride = SpeechSpeed.SLOW.rate)
    fun stopAudio() = audio.stop()
    fun recordReview(target: String, remembered: Boolean) = progressRepo.recordReview(target, remembered)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
    onBack: () -> Unit,
    vm: ReviewViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsState()
    var speakingPhrase by remember { mutableStateOf<Phrase?>(null) }

    DisposableEffect(Unit) {
        onDispose { vm.stopAudio() }
    }

    speakingPhrase?.let { phrase ->
        SpeakingPracticeSheet(
            targetText = phrase.target,
            displayRussian = RussianText.display(phrase.target, phrase.stressed, state.showStressMarks),
            transliteration = if (state.showTransliteration) phrase.transliteration else "",
            translation = RussianText.primaryTranslation(phrase.en, phrase.bg, state.nativeLanguageMode),
            onPlayModel = { vm.play(phrase.target) },
            onPlaySlow = { vm.playSlow(phrase.target) },
            onDismiss = { speakingPhrase = null }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (state.isDueSession) "Spaced Review" else "Daily Warm-Up")
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
        } else {
            FlashcardDeck(
                phrases = state.phrases,
                showTransliteration = state.showTransliteration,
                showStressMarks = state.showStressMarks,
                nativeLanguageMode = state.nativeLanguageMode,
                playingText = state.playingText,
                onPlay = vm::play,
                onPlaySlow = vm::playSlow,
                onMarkMastered = { vm.recordReview(it, true) },
                onReviewResult = vm::recordReview,
                onSpeakPractice = { speakingPhrase = it },
                onExit = onBack,
                modifier = Modifier.padding(padding)
            )
        }
    }
}

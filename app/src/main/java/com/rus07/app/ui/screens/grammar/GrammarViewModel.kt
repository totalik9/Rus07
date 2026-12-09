package com.rus07.app.ui.screens.grammar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rus07.app.audio.AudioEngine
import com.rus07.app.data.GrammarRepository
import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.SpeechSpeed
import com.rus07.app.data.UserProgressRepository
import com.rus07.app.data.model.GrammarSection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GrammarState(
    val isLoading: Boolean = true,
    val title: String = "",
    val sections: List<GrammarSection> = emptyList(),
    val readSectionIds: Set<String> = emptySet(),
    val showStressMarks: Boolean = true,
    val nativeLanguageMode: NativeLanguageMode = NativeLanguageMode.BOTH,
    val playingText: String? = null
)

private data class LoadedGrammar(
    val loaded: Boolean = false,
    val title: String = "",
    val sections: List<GrammarSection> = emptyList()
)

@HiltViewModel
class GrammarViewModel @Inject constructor(
    private val repo: GrammarRepository,
    private val progressRepo: UserProgressRepository,
    private val audio: AudioEngine
) : ViewModel() {

    private val loaded = MutableStateFlow(LoadedGrammar())

    val state: StateFlow<GrammarState> = combine(
        loaded,
        progressRepo.progress,
        audio.playingText
    ) { content, progress, playingText ->
        GrammarState(
            isLoading = !content.loaded,
            title = content.title,
            sections = content.sections,
            readSectionIds = progress.readGrammarIds,
            showStressMarks = progress.showStressMarks,
            nativeLanguageMode = progress.nativeLanguageMode,
            playingText = playingText
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GrammarState()
    )

    init {
        viewModelScope.launch {
            val pack = runCatching { repo.packAsync() }.getOrNull()
            loaded.value = LoadedGrammar(
                loaded = true,
                title = pack?.title ?: "Начална руска граматика",
                sections = pack?.sections.orEmpty()
            )
        }
    }

    fun toggleSpeak(text: String) = audio.togglePlay(text)
    fun speakSlow(text: String) = audio.playTargetLanguage(text, rateOverride = SpeechSpeed.SLOW.rate)
    fun stopAudio() = audio.stop()
    fun toggleRead(sectionId: String) = progressRepo.toggleGrammarRead(sectionId)
}

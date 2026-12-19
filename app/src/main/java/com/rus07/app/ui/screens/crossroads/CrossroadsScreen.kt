package com.rus07.app.ui.screens.crossroads

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rus07.app.audio.AudioEngine
import com.rus07.app.data.ContentRepository
import com.rus07.app.data.CrossroadProgression
import com.rus07.app.data.ExpansionRepository
import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.SpeechSpeed
import com.rus07.app.data.UserProgressRepository
import com.rus07.app.data.model.CefrLevel
import com.rus07.app.data.model.CrossroadChallenge
import com.rus07.app.data.model.CrossroadChallengeKind
import com.rus07.app.data.model.CrossroadCheckpoint
import com.rus07.app.data.model.Lesson
import com.rus07.app.ui.components.LevelBadge
import com.rus07.app.ui.components.TileShape
import com.rus07.app.ui.theme.RusAmber
import com.rus07.app.ui.theme.RusColors
import com.rus07.app.ui.theme.RusRoyalGold
import com.rus07.app.ui.theme.RusTealAccent
import com.rus07.app.ui.theme.RusViolet
import com.rus07.app.ui.util.LangType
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
import kotlin.random.Random

data class CrossroadMistake(
    val challenge: CrossroadChallenge,
    val chosen: String
)

data class ActiveCrossroadQuestion(
    val challenge: CrossroadChallenge,
    val shuffledOptions: List<String>
)

data class CrossroadsUiState(
    val isLoading: Boolean = true,
    val checkpoints: List<CrossroadCheckpoint> = emptyList(),
    val levelPrepProgress: Map<CefrLevel, Pair<Int, Int>> = emptyMap(),
    val passedCrossroads: Map<String, Int> = emptyMap(),
    val activeCheckpoint: CrossroadCheckpoint? = null,
    val activeQuestions: List<ActiveCrossroadQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val selectedOption: String? = null,
    val correctCount: Int = 0,
    val mistakes: List<CrossroadMistake> = emptyList(),
    val finished: Boolean = false,
    val showStressMarks: Boolean = true,
    val nativeLanguageMode: NativeLanguageMode = NativeLanguageMode.BOTH,
    val playingText: String? = null
) {
    val currentQuestion: ActiveCrossroadQuestion? get() = activeQuestions.getOrNull(currentIndex)
    val totalQuestions: Int get() = activeQuestions.size
    val scorePercent: Int get() = if (totalQuestions > 0) (correctCount * 100 / totalQuestions) else 0
    val passThreshold: Int get() = activeCheckpoint?.passThresholdPercent ?: 80
    val didPass: Boolean get() = scorePercent >= passThreshold
    val highestUnlockedLevel: CefrLevel get() = CrossroadProgression.highestUnlockedLevel(passedCrossroads)
}

private data class LoadedCrossroadData(
    val loaded: Boolean = false,
    val checkpoints: List<CrossroadCheckpoint> = emptyList(),
    val lessons: List<Lesson> = emptyList()
)

private data class RunnerState(
    val activeCheckpoint: CrossroadCheckpoint? = null,
    val activeQuestions: List<ActiveCrossroadQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val selectedOption: String? = null,
    val correctCount: Int = 0,
    val mistakes: List<CrossroadMistake> = emptyList(),
    val finished: Boolean = false
)

@HiltViewModel
class CrossroadsViewModel @Inject constructor(
    private val contentRepo: ContentRepository,
    private val expansionRepo: ExpansionRepository,
    private val progressRepo: UserProgressRepository,
    private val audio: AudioEngine
) : ViewModel() {

    private val loaded = MutableStateFlow(LoadedCrossroadData())
    private val runner = MutableStateFlow(RunnerState())

    val state: StateFlow<CrossroadsUiState> = combine(
        loaded,
        runner,
        progressRepo.progress,
        audio.playingText
    ) { data, run, progress, playing ->
        val prepByLevel = CefrLevel.entries.associateWith { level ->
            val phrases = data.lessons.filter { it.cefr == level }.flatMap { it.phrases }
            phrases.count { it.target in progress.masteredPhrases } to phrases.size
        }
        CrossroadsUiState(
            isLoading = !data.loaded,
            checkpoints = data.checkpoints,
            levelPrepProgress = prepByLevel,
            passedCrossroads = progress.passedCrossroads,
            activeCheckpoint = run.activeCheckpoint,
            activeQuestions = run.activeQuestions,
            currentIndex = run.currentIndex,
            selectedOption = run.selectedOption,
            correctCount = run.correctCount,
            mistakes = run.mistakes,
            finished = run.finished,
            showStressMarks = progress.showStressMarks,
            nativeLanguageMode = progress.nativeLanguageMode,
            playingText = playing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CrossroadsUiState()
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val checkpoints = runCatching { expansionRepo.crossroads() }.getOrDefault(emptyList())
            val lessons = runCatching { contentRepo.pack().lessons }.getOrDefault(emptyList())
            loaded.value = LoadedCrossroadData(
                loaded = true,
                checkpoints = checkpoints,
                lessons = lessons
            )
        }
    }

    fun startCrossroad(checkpointId: String) {
        val currentPassed = progressRepo.progress.value.passedCrossroads
        if (!CrossroadProgression.isCrossroadAttemptable(checkpointId, currentPassed)) return
        val checkpoint = loaded.value.checkpoints.firstOrNull { it.id == checkpointId } ?: return
        audio.stop()
        val seed = System.nanoTime()
        val rng = Random(seed)
        val questions = checkpoint.challenges.map { challenge ->
            ActiveCrossroadQuestion(
                challenge = challenge,
                shuffledOptions = challenge.options.shuffled(rng)
            )
        }
        runner.value = RunnerState(
            activeCheckpoint = checkpoint,
            activeQuestions = questions,
            currentIndex = 0,
            selectedOption = null,
            correctCount = 0,
            mistakes = emptyList(),
            finished = false
        )
        val first = questions.firstOrNull()?.challenge
        if (first?.kind == CrossroadChallengeKind.LISTENING && first.audioText.isNotBlank()) {
            audio.playTargetLanguage(first.audioText)
        }
    }

    fun answer(option: String) {
        val r = runner.value
        val q = r.activeQuestions.getOrNull(r.currentIndex) ?: return
        if (r.selectedOption != null || r.finished) return
        val correct = option == q.challenge.correctOption
        runner.value = r.copy(
            selectedOption = option,
            correctCount = if (correct) r.correctCount + 1 else r.correctCount,
            mistakes = if (correct) r.mistakes else r.mistakes + CrossroadMistake(q.challenge, option)
        )
    }

    fun next() {
        val r = runner.value
        val checkpoint = r.activeCheckpoint ?: return
        val nextIdx = r.currentIndex + 1
        if (nextIdx >= r.activeQuestions.size) {
            audio.stop()
            val total = r.activeQuestions.size
            val pct = if (total > 0) (r.correctCount * 100 / total) else 0
            val passed = pct >= checkpoint.passThresholdPercent
            progressRepo.recordCrossroadResult(checkpoint.id, pct, passed)
            runner.value = r.copy(finished = true, selectedOption = null)
        } else {
            val nextQ = r.activeQuestions[nextIdx].challenge
            runner.value = r.copy(currentIndex = nextIdx, selectedOption = null)
            if (nextQ.kind == CrossroadChallengeKind.LISTENING && nextQ.audioText.isNotBlank()) {
                audio.playTargetLanguage(nextQ.audioText)
            }
        }
    }

    fun exitCrossroad() {
        audio.stop()
        runner.value = RunnerState()
    }

    fun speak(text: String) = audio.togglePlay(text)
    fun speakSlow(text: String) = audio.playTargetLanguage(text, rateOverride = SpeechSpeed.SLOW.rate)
    fun stopAudio() = audio.stop()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CrossroadsScreen(
    onBack: () -> Unit,
    onOpenLevelTopics: (String) -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenGrammar: (String) -> Unit,
    initialCrossroadId: String? = null,
    targetLevelCode: String? = null,
    vm: CrossroadsViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsState()
    var autoStarted by rememberSaveable { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    val inActiveCrossroad = state.activeCheckpoint != null && !state.finished

    fun handleBackAction() {
        when {
            inActiveCrossroad -> showExitConfirm = true
            state.activeCheckpoint != null -> vm.exitCrossroad()
            else -> onBack()
        }
    }

    BackHandler(enabled = state.activeCheckpoint != null) {
        handleBackAction()
    }

    if (showExitConfirm && state.activeCheckpoint != null) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Leave Crossroad?") },
            text = { Text("Your progress on this checkpoint will be lost.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExitConfirm = false
                        vm.exitCrossroad()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = RusColors.error)
                ) {
                    Text("Leave")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("Keep going")
                }
            }
        )
    }

    LaunchedEffect(state.isLoading, initialCrossroadId) {
        if (!state.isLoading && !autoStarted && !initialCrossroadId.isNullOrBlank()) {
            autoStarted = true
            if (CrossroadProgression.isCrossroadAttemptable(initialCrossroadId, state.passedCrossroads)) {
                vm.startCrossroad(initialCrossroadId)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { vm.stopAudio() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val active = state.activeCheckpoint
                    Text(
                        if (active != null) {
                            CrossroadProgression.shortLabel(active.id) + " Crossroad"
                        } else {
                            "Crossroads · Level Gates"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = ::handleBackAction) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.activeCheckpoint != null && !state.finished) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shape = TileShape,
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Text(
                                text = "${state.currentIndex + 1}/${state.totalQuestions}",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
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

            state.activeCheckpoint == null -> {
                CrossroadsHub(
                    state = state,
                    targetLevelCode = targetLevelCode,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    onStartCrossroad = vm::startCrossroad,
                    onOpenLevelTopics = onOpenLevelTopics
                )
            }

            state.finished -> {
                CrossroadVerdictView(
                    state = state,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    onRetry = { state.activeCheckpoint?.let { vm.startCrossroad(it.id) } },
                    onExitHub = vm::exitCrossroad,
                    onStartNextCrossroad = { nextId -> vm.startCrossroad(nextId) },
                    onOpenLevelTopics = onOpenLevelTopics,
                    onOpenLesson = onOpenLesson,
                    onOpenGrammar = onOpenGrammar,
                    onSpeak = vm::speak
                )
            }

            else -> {
                CrossroadRunnerView(
                    state = state,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    onAnswer = vm::answer,
                    onNext = vm::next,
                    onSpeak = vm::speak,
                    onSpeakSlow = vm::speakSlow
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CrossroadsHub(
    state: CrossroadsUiState,
    targetLevelCode: String?,
    modifier: Modifier,
    onStartCrossroad: (String) -> Unit,
    onOpenLevelTopics: (String) -> Unit
) {
    val targetLevel = targetLevelCode?.let { CefrLevel.fromCode(it) }
    val missingForTarget = if (targetLevel != null) {
        CrossroadProgression.missingCrossroadsForLevel(targetLevel, state.passedCrossroads)
    } else emptyList()
    val nextId = CrossroadProgression.nextRequiredCrossroadId(state.passedCrossroads)

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "hub_intro") {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = TileShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.AltRoute, contentDescription = null, modifier = Modifier.size(28.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Current unlocked level: ${state.highestUnlockedLevel.code} · ${state.highestUnlockedLevel.displayName}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "${state.passedCrossroads.size} of ${state.checkpoints.size} mandatory Crossroads passed",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                            )
                        }
                    }
                    Text(
                        text = "Every CEFR jump requires passing a Crossroad pit stop of non-negotiable Russian words, phrases, and sentences (80%+). Already advanced? Challenge each Crossroad in sequence (~2 min each) to verify your foundation and unlock your level right away.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f)
                    )
                }
            }
        }

        if (targetLevel != null && missingForTarget.isNotEmpty()) {
            item(key = "locked_target_callout") {
                val chain = missingForTarget.joinToString("  →  ") { CrossroadProgression.shortLabel(it) }
                Surface(
                    color = RusAmber.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.5.dp, RusAmber),
                    shape = TileShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = RusAmber)
                            Text(
                                text = "Level ${targetLevel.code} (${targetLevel.displayName}) is locked",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Text(
                            text = "Pass these Crossroads in order to prove the essentials and unlock ${targetLevel.code}: $chain",
                            style = MaterialTheme.typography.bodySmall
                        )
                        val firstNeeded = missingForTarget.first()
                        Button(
                            onClick = { onStartCrossroad(firstNeeded) },
                            shape = TileShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Start ${CrossroadProgression.shortLabel(firstNeeded)} Crossroad now")
                        }
                    }
                }
            }
        }

        items(state.checkpoints, key = { it.id }) { cp ->
            val passedPct = state.passedCrossroads[cp.id]
            val isPassed = passedPct != null
            val isAttemptable = CrossroadProgression.isCrossroadAttemptable(cp.id, state.passedCrossroads)
            val isNextActive = cp.id == nextId
            val (prepMastered, prepTotal) = state.levelPrepProgress[cp.sourceCefr] ?: (0 to 0)
            val accent = crossroadAccentColor(cp.sourceCefr)
            val subtitle = RussianText.primaryTranslation(cp.subtitleEn, cp.subtitleBg, state.nativeLanguageMode)

            Card(
                shape = TileShape,
                colors = CardDefaults.cardColors(
                    containerColor = if (isAttemptable || isPassed) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    }
                ),
                border = BorderStroke(
                    width = if (isNextActive) 2.dp else 1.dp,
                    color = when {
                        isPassed -> RusColors.success.copy(alpha = 0.65f)
                        isNextActive -> accent
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = when {
                                isPassed -> RusColors.success
                                isAttemptable -> accent
                                else -> MaterialTheme.colorScheme.outline
                            },
                            contentColor = if (isPassed) RusColors.onSuccess else Color.White,
                            shape = TileShape,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when {
                                        isPassed -> Icons.Filled.Check
                                        isAttemptable -> Icons.Filled.Flag
                                        else -> Icons.Filled.Lock
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LevelBadge(text = CrossroadProgression.shortLabel(cp.id))
                                if (isPassed) {
                                    Text(
                                        text = "✓ Passed $passedPct%",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = RusColors.success
                                    )
                                } else if (isNextActive) {
                                    Text(
                                        text = "NEXT PIT STOP",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = accent
                                    )
                                }
                            }
                            Text(
                                text = cp.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(top = 2.dp)
                            )
                            Text(
                                text = cp.titleRu,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (cp.essentials.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            cp.essentials.forEach { tag ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    shape = TileShape
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "${cp.sourceCefr.code} study prep: $prepMastered/$prepTotal core phrases · ${cp.challenges.size} checkpoint items · ${cp.passThresholdPercent}% to pass",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isAttemptable) {
                            Button(
                                onClick = { onStartCrossroad(cp.id) },
                                shape = TileShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (isPassed) "Retake Crossroad" else "Enter Crossroad")
                            }
                            if (isPassed && cp.unlocksCefr != null) {
                                OutlinedButton(
                                    onClick = { onOpenLevelTopics(cp.unlocksCefr!!.code) },
                                    shape = TileShape
                                ) {
                                    Text("Open ${cp.unlocksCefr!!.code}")
                                }
                            }
                        } else {
                            val prevIdx = cp.order - 1
                            OutlinedButton(
                                onClick = {},
                                enabled = false,
                                shape = TileShape,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pass Crossroad $prevIdx first")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CrossroadRunnerView(
    state: CrossroadsUiState,
    modifier: Modifier,
    onAnswer: (String) -> Unit,
    onNext: () -> Unit,
    onSpeak: (String) -> Unit,
    onSpeakSlow: (String) -> Unit
) {
    val activeQ = state.currentQuestion ?: return
    val challenge = activeQ.challenge
    val answered = state.selectedOption != null
    val progress = if (state.totalQuestions > 0) {
        (state.currentIndex + 1).toFloat() / state.totalQuestions.toFloat()
    } else 0f

    val promptInstruction = RussianText.primaryTranslation(
        challenge.promptEn,
        challenge.promptBg,
        state.nativeLanguageMode
    )
    val note = RussianText.primaryTranslation(
        challenge.essentialNoteEn,
        challenge.essentialNoteBg,
        state.nativeLanguageMode
    )
    val displayRu = RussianText.display(challenge.promptRu, challenge.promptStressed, state.showStressMarks)
    val canSpeakBeforeAnswer = challenge.kind != CrossroadChallengeKind.SENTENCE
    val isPlaying = state.playingText == challenge.audioText

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "progress") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LevelBadge(text = challenge.kind.label.uppercase())
                    Text(
                        text = "Score: ${state.correctCount}/${state.currentIndex + if (answered) 1 else 0} · Need ${state.passThreshold}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    strokeCap = StrokeCap.Butt,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(TileShape)
                )
            }
        }

        item(key = "prompt_card") {
            Card(
                shape = TileShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = promptInstruction,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (challenge.kind == CrossroadChallengeKind.LISTENING) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { onSpeak(challenge.audioText) },
                                shape = TileShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Play Russian audio"
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(if (isPlaying) "Stop" else "Listen to Russian")
                            }
                            FilledTonalButton(
                                onClick = { onSpeakSlow(challenge.audioText) },
                                shape = TileShape
                            ) {
                                Icon(Icons.Filled.SlowMotionVideo, contentDescription = "Slow playback", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("0.65×")
                            }
                        }
                        if (answered) {
                            Text(
                                text = challenge.audioText,
                                style = LangType.russianHero(MaterialTheme.typography.titleMedium).copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        Text(
                            text = displayRu,
                            style = LangType.russianHero(MaterialTheme.typography.headlineSmall).copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (canSpeakBeforeAnswer || answered) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = { onSpeak(challenge.audioText) },
                                    shape = TileShape
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Listen",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (answered) "Hear full sentence" else "Hear Russian")
                                }
                                OutlinedButton(
                                    onClick = { onSpeakSlow(challenge.audioText) },
                                    shape = TileShape
                                ) {
                                    Text("0.65×")
                                }
                            }
                        }
                    }
                }
            }
        }

        items(activeQ.shuffledOptions, key = { "${challenge.id}_$it" }) { option ->
            val isSelected = state.selectedOption == option
            val isCorrectOption = option == challenge.correctOption
            val borderColor = when {
                !answered -> MaterialTheme.colorScheme.outlineVariant
                isCorrectOption -> RusColors.success
                isSelected -> RusColors.error
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            }
            val bgColor = when {
                !answered -> MaterialTheme.colorScheme.surface
                isCorrectOption -> RusColors.success.copy(alpha = 0.14f)
                isSelected -> RusColors.error.copy(alpha = 0.14f)
                else -> MaterialTheme.colorScheme.surface
            }

            Surface(
                onClick = { if (!answered) onAnswer(option) },
                color = bgColor,
                border = BorderStroke(if (answered && (isCorrectOption || isSelected)) 2.dp else 1.dp, borderColor),
                shape = TileShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (state.showStressMarks) option else RussianText.stripStress(option),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = if (answered && isCorrectOption) FontWeight.Bold else FontWeight.Medium
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    if (answered && isCorrectOption) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = "Correct", tint = RusColors.success)
                    } else if (answered && isSelected) {
                        Icon(Icons.Filled.Close, contentDescription = "Incorrect", tint = RusColors.error)
                    }
                }
            }
        }

        if (answered) {
            item(key = "essential_note") {
                val gotItRight = state.selectedOption == challenge.correctOption
                val feedbackColor = if (gotItRight) RusColors.success else RusColors.error
                Surface(
                    color = feedbackColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, feedbackColor),
                    shape = TileShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (gotItRight) "✓ Essential confirmed" else "✗ Essential gap spotted",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = feedbackColor
                        )
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            item(key = "next_btn") {
                Button(
                    onClick = onNext,
                    shape = TileShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        if (state.currentIndex + 1 >= state.totalQuestions) "Finish Crossroad" else "Next Essential"
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun CrossroadVerdictView(
    state: CrossroadsUiState,
    modifier: Modifier,
    onRetry: () -> Unit,
    onExitHub: () -> Unit,
    onStartNextCrossroad: (String) -> Unit,
    onOpenLevelTopics: (String) -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenGrammar: (String) -> Unit,
    onSpeak: (String) -> Unit
) {
    val cp = state.activeCheckpoint ?: return
    val passed = state.didPass
    val nextCrossroadId = CrossroadProgression.nextCrossroadAfter(cp.id)

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "verdict_banner") {
            val verdictBg = if (passed) RusColors.success else RusColors.error
            val verdictFg = if (passed) RusColors.onSuccess else RusColors.onError
            Surface(
                color = verdictBg,
                contentColor = verdictFg,
                shape = TileShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = when {
                            passed && cp.unlocksCefr == null -> Icons.Filled.EmojiEvents
                            passed -> Icons.Filled.LockOpen
                            else -> Icons.Filled.Lock
                        },
                        contentDescription = null,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = when {
                            passed && cp.unlocksCefr != null -> "Crossroad Passed · ${cp.unlocksCefr!!.code} Unlocked!"
                            passed -> "C1 Mastery Summit Passed!"
                            else -> "Crossroad Not Passed Yet"
                        },
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${state.correctCount} / ${state.totalQuestions} correct (${state.scorePercent}%) · Required: ${state.passThreshold}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = verdictFg.copy(alpha = 0.92f)
                    )
                    if (!passed) {
                        Text(
                            text = "Review the missed essentials below — each links straight to its lesson & grammar guide — then try again.",
                            style = MaterialTheme.typography.bodySmall,
                            color = verdictFg.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        item(key = "verdict_actions") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (passed) {
                    cp.unlocksCefr?.let { unlocked ->
                        Button(
                            onClick = { onOpenLevelTopics(unlocked.code) },
                            shape = TileShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Filled.School, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Start ${unlocked.code} (${unlocked.displayName}) Topics")
                        }
                    }
                    if (nextCrossroadId != null) {
                        FilledTonalButton(
                            onClick = { onStartNextCrossroad(nextCrossroadId) },
                            shape = TileShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Testing up? Challenge ${CrossroadProgression.shortLabel(nextCrossroadId)} Crossroad")
                        }
                    }
                } else {
                    Button(
                        onClick = onRetry,
                        shape = TileShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Retry Crossroad")
                    }
                }

                OutlinedButton(
                    onClick = onExitHub,
                    shape = TileShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Back to Crossroads Roadmap")
                }
            }
        }

        if (state.mistakes.isNotEmpty()) {
            item(key = "mistakes_header") {
                Text(
                    text = "Missed essentials to strengthen (${state.mistakes.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(state.mistakes, key = { it.challenge.id }) { mistake ->
                val ch = mistake.challenge
                val note = RussianText.primaryTranslation(ch.essentialNoteEn, ch.essentialNoteBg, state.nativeLanguageMode)
                Card(
                    shape = TileShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, RusColors.error.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = ch.audioText,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onSpeak(ch.audioText) }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Hear essential Russian",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Text(
                            text = "Your answer: ${mistake.chosen}",
                            style = MaterialTheme.typography.bodySmall,
                            color = RusColors.error
                        )
                        Text(
                            text = "Correct: ${ch.correctOption}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = RusColors.success
                        )
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(
                                onClick = { onOpenLesson(ch.relatedLessonId) },
                                label = { Text("Study Lesson") },
                                leadingIcon = { Icon(Icons.Filled.School, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                shape = TileShape
                            )
                            AssistChip(
                                onClick = { onOpenGrammar(ch.relatedGrammarId) },
                                label = { Text("Grammar Rule") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                shape = TileShape
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun crossroadAccentColor(level: CefrLevel): Color = when (level) {
    CefrLevel.A1 -> RusAmber
    CefrLevel.A2 -> RusTealAccent
    CefrLevel.B1 -> RusViolet
    CefrLevel.B2 -> RusRoyalGold
    CefrLevel.C1 -> RusRoyalGold
}

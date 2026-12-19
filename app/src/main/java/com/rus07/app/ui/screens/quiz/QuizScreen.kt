package com.rus07.app.ui.screens.quiz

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.rus07.app.data.CrossroadProgression
import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.NextLessonStep
import com.rus07.app.ui.components.AnimatedGifView
import com.rus07.app.ui.components.BgContrastBanner
import com.rus07.app.ui.components.EmptyStateView
import com.rus07.app.ui.components.PillShape
import com.rus07.app.ui.components.TileShape
import com.rus07.app.ui.theme.RusAmber
import com.rus07.app.ui.theme.RusColors
import com.rus07.app.ui.util.LangType
import com.rus07.app.ui.util.RussianText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScreen(
    onBack: () -> Unit,
    initialLessonId: String? = null,
    initialDictLevel: String? = null,
    onOpenLesson: (String) -> Unit = {},
    onOpenCrossroad: (String) -> Unit = {},
    vm: QuizViewModel = hiltViewModel()
) {
    LaunchedEffect(initialLessonId, initialDictLevel) {
        vm.initialize(initialLessonId, initialDictLevel)
    }
    DisposableEffect(Unit) {
        onDispose { vm.stopAudio() }
    }

    val state by vm.state.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(state.lessonTitle?.let { "Quiz · $it" } ?: "Test yourself")
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
            state.finished -> {
                ResultView(
                    state = state,
                    onSpeak = vm::speak,
                    onRetryMissed = vm::retryMissed,
                    onRestart = { vm.startNewQuiz() },
                    onOpenLesson = { id ->
                        vm.stopAudio()
                        onOpenLesson(id)
                    },
                    onOpenCrossroad = { id ->
                        vm.stopAudio()
                        onOpenCrossroad(id)
                    },
                    onBack = onBack,
                    modifier = Modifier.padding(padding)
                )
            }
            state.currentQuestion == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    QuizControlsBar(
                        mode = state.mode,
                        scope = state.scope,
                        nativeLanguageMode = state.nativeLanguageMode,
                        showScope = state.lessonTitle == null,
                        onSelectMode = vm::selectMode,
                        onSelectScope = vm::selectScope
                    )
                    EmptyStateView(
                        title = if (state.scope == QuizScope.SAVED) "No saved items yet" else "No quiz questions available",
                        subtitle = if (state.scope == QuizScope.SAVED) {
                            "Bookmark phrases, dictionary words, or dialogues first, or switch scope to All."
                        } else {
                            "Switch quiz scope to start practicing."
                        },
                        actionLabel = "Use all phrases",
                        onAction = { vm.selectScope(QuizScope.ALL) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            else -> {
                QuestionView(
                    state = state,
                    question = state.currentQuestion!!,
                    onSelectMode = vm::selectMode,
                    onSelectScope = vm::selectScope,
                    onSpeak = vm::speak,
                    onSpeakSlow = vm::speakSlow,
                    onAnswer = vm::answer,
                    onSubmitWordBuilder = vm::submitWordBuilder,
                    onSubmitTyped = vm::submitTypedAnswer,
                    onNext = vm::next,
                    modifier = Modifier.padding(padding)
                )
            }
        }
    }
}

private fun quizModeLabel(mode: QuizMode, langMode: NativeLanguageMode): String {
    if (langMode != NativeLanguageMode.BULGARIAN) return mode.label
    return when (mode) {
        QuizMode.RU_TO_EN -> "RU → БГ"
        QuizMode.EN_TO_RU -> "БГ → RU"
        else -> mode.label
    }
}

@Composable
private fun QuizControlsBar(
    mode: QuizMode,
    scope: QuizScope,
    nativeLanguageMode: NativeLanguageMode,
    showScope: Boolean,
    onSelectMode: (QuizMode) -> Unit,
    onSelectScope: (QuizScope) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(QuizMode.entries.size) { idx ->
                val m = QuizMode.entries[idx]
                FilterChip(
                    selected = mode == m,
                    onClick = { onSelectMode(m) },
                    label = { Text(quizModeLabel(m, nativeLanguageMode)) },
                    shape = TileShape
                )
            }
        }
        if (showScope) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(QuizScope.entries.size) { idx ->
                    val s = QuizScope.entries[idx]
                    FilterChip(
                        selected = scope == s,
                        onClick = { onSelectScope(s) },
                        label = { Text(s.label) },
                        shape = TileShape
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionView(
    state: QuizState,
    question: QuizQuestion,
    onSelectMode: (QuizMode) -> Unit,
    onSelectScope: (QuizScope) -> Unit,
    onSpeak: (String) -> Unit,
    onSpeakSlow: (String) -> Unit,
    onAnswer: (String) -> Unit,
    onSubmitWordBuilder: (List<String>) -> Unit,
    onSubmitTyped: (String) -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val questionNumber = state.currentIndex + 1
    val total = state.totalQuestions
    val selected = state.selectedAnswer
    val progress = if (total > 0) questionNumber.toFloat() / total.toFloat() else 0f
    val isPlaying = state.playingText == question.phrase.target
    val displayRussian = RussianText.display(question.phrase.target, question.phrase.stressed, state.showStressMarks)
    val primaryGloss = RussianText.primaryTranslation(question.phrase.en, question.phrase.bg, state.nativeLanguageMode)

    // State scoped per question index
    val pickedTileIndices = remember(state.currentIndex, question.mode, question.phrase.target) {
        mutableStateListOf<Int>()
    }
    var typedText by remember(state.currentIndex, question.mode, question.phrase.target) {
        mutableStateOf("")
    }
    var hintRevealed by remember(state.currentIndex, question.mode, question.phrase.target) {
        mutableStateOf(false)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "quiz_controls") {
            QuizControlsBar(
                mode = state.mode,
                scope = state.scope,
                nativeLanguageMode = state.nativeLanguageMode,
                showScope = state.lessonTitle == null,
                onSelectMode = onSelectMode,
                onSelectScope = onSelectScope
            )
        }

        item(key = "quiz_progress") {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Question $questionNumber / $total",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Score: ${state.correctCount}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(6.dp))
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

        item(key = "quiz_prompt_card") {
            Card(
                shape = TileShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    when (question.mode) {
                        QuizMode.LISTENING -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AnimatedGifView(
                                    assetPath = "gifs/sound_wave.gif",
                                    contentDescription = null,
                                    animate = isPlaying,
                                    modifier = Modifier.size(44.dp)
                                )
                                val meaningLangLabel = if (state.nativeLanguageMode == NativeLanguageMode.BULGARIAN && question.phrase.bg.isNotBlank()) {
                                    "Bulgarian"
                                } else {
                                    "English"
                                }
                                Text(
                                    text = "Listen carefully and pick the $meaningLangLabel meaning",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = { onSpeak(question.phrase.target) },
                                    shape = TileShape
                                ) {
                                    Icon(
                                        if (isPlaying) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isPlaying) "Stop" else "Play audio")
                                }
                                OutlinedButton(
                                    onClick = { onSpeakSlow(question.phrase.target) },
                                    shape = TileShape
                                ) {
                                    Icon(
                                        Icons.Filled.SlowMotionVideo,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Slow")
                                }
                            }
                            if (selected != null) {
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = displayRussian,
                                    style = LangType.russianHero(MaterialTheme.typography.titleMedium)
                                        .copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (state.showTransliteration && question.phrase.transliteration.isNotBlank()) {
                                    Text(
                                        text = question.phrase.transliteration,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        QuizMode.RU_TO_EN -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (question.phrase.gif.isNotBlank()) {
                                    AnimatedGifView(
                                        assetPath = question.phrase.gif,
                                        contentDescription = null,
                                        animate = true,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .padding(end = 10.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = displayRussian,
                                        style = LangType.russianHero(MaterialTheme.typography.titleMedium)
                                            .copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (state.showTransliteration && question.phrase.transliteration.isNotBlank()) {
                                        Text(
                                            text = question.phrase.transliteration,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    }
                                    val meaningLangLabel = if (state.nativeLanguageMode == NativeLanguageMode.BULGARIAN && question.phrase.bg.isNotBlank()) {
                                        "Bulgarian"
                                    } else {
                                        "English"
                                    }
                                    Text(
                                        text = "Pick the $meaningLangLabel meaning",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 6.dp)
                                    )
                                }
                                IconButton(onClick = { onSpeak(question.phrase.target) }) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Hear Russian",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        QuizMode.CLOZE -> {
                            Text(
                                text = question.prompt,
                                style = LangType.russianHero(MaterialTheme.typography.titleMedium)
                                    .copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Meaning: $primaryGloss",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            Text(
                                text = "Pick the missing Russian word",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                            if (selected != null) {
                                Spacer(Modifier.height(10.dp))
                                FilledTonalButton(
                                    onClick = { onSpeak(question.audioTarget) },
                                    shape = TileShape
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Hear full phrase")
                                }
                            }
                        }

                        QuizMode.EN_TO_RU, QuizMode.WORD_BUILDER, QuizMode.TYPING -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (question.phrase.gif.isNotBlank()) {
                                    AnimatedGifView(
                                        assetPath = question.phrase.gif,
                                        contentDescription = null,
                                        animate = true,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .padding(end = 10.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = primaryGloss,
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = when (question.mode) {
                                            QuizMode.EN_TO_RU -> "Pick the Russian translation"
                                            QuizMode.WORD_BUILDER -> "Tap the Russian tiles in the right order"
                                            QuizMode.TYPING -> "Type the Russian translation in Cyrillic"
                                            else -> ""
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                            if (selected != null) {
                                Spacer(Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayRussian,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = RusColors.success
                                        )
                                        if (state.showTransliteration && question.phrase.transliteration.isNotBlank()) {
                                            Text(
                                                text = question.phrase.transliteration,
                                                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick = { onSpeak(question.phrase.target) },
                                        shape = TileShape
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Hear")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        when (question.mode) {
            QuizMode.WORD_BUILDER -> {
                item(key = "word_builder_body") {
                    val chosenWords = pickedTileIndices.map { question.scrambledTiles[it] }
                    val isCorrect = state.selectedAnswerCorrect
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Answer tray
                        Surface(
                            color = when (isCorrect) {
                                true -> RusColors.success.copy(alpha = 0.14f)
                                false -> RusColors.error.copy(alpha = 0.14f)
                                null -> MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                1.5.dp,
                                when (isCorrect) {
                                    true -> RusColors.success
                                    false -> RusColors.error
                                    null -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                }
                            ),
                            shape = TileShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                if (chosenWords.isEmpty()) {
                                    Text(
                                        text = "Tap tiles below to build the Russian phrase…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pickedTileIndices.forEachIndexed { pos, tileIdx ->
                                            Surface(
                                                onClick = {
                                                    if (selected == null) {
                                                        pickedTileIndices.removeAt(pos)
                                                    }
                                                },
                                                color = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                                shape = PillShape
                                            ) {
                                                Text(
                                                    text = question.scrambledTiles[tileIdx],
                                                    style = MaterialTheme.typography.titleMedium,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Tile bank
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            question.scrambledTiles.forEachIndexed { idx, tile ->
                                val used = idx in pickedTileIndices
                                Surface(
                                    onClick = {
                                        if (selected == null && !used) {
                                            pickedTileIndices.add(idx)
                                        }
                                    },
                                    color = if (used) {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    contentColor = if (used) {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    shape = TileShape
                                ) {
                                    Text(
                                        text = tile,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        if (selected == null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { if (pickedTileIndices.isNotEmpty()) pickedTileIndices.removeAt(pickedTileIndices.lastIndex) },
                                    enabled = pickedTileIndices.isNotEmpty(),
                                    shape = TileShape
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Undo", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Undo")
                                }
                                Button(
                                    onClick = { onSubmitWordBuilder(chosenWords) },
                                    enabled = chosenWords.isNotEmpty(),
                                    shape = TileShape,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Check answer")
                                }
                            }
                        }
                    }
                }
            }

            QuizMode.TYPING -> {
                item(key = "typing_body") {
                    val isCorrect = state.selectedAnswerCorrect
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = typedText,
                            onValueChange = { if (selected == null) typedText = it },
                            enabled = selected == null,
                            label = { Text("Type Russian Cyrillic…") },
                            placeholder = {
                                if (hintRevealed && question.phrase.transliteration.isNotBlank()) {
                                    Text("Hint: ${question.phrase.transliteration}")
                                } else {
                                    Text("e.g. Привет")
                                }
                            },
                            singleLine = true,
                            shape = TileShape,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (selected == null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = {
                                    hintRevealed = true
                                    onSpeak(question.phrase.target)
                                }) {
                                    Icon(Icons.Filled.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Audio & letter hint")
                                }
                                Button(
                                    onClick = { onSubmitTyped(typedText) },
                                    enabled = typedText.isNotBlank(),
                                    shape = TileShape
                                ) {
                                    Text("Check")
                                }
                            }
                            if (hintRevealed) {
                                val firstChars = RussianText.stripStress(question.phrase.target).take(3)
                                Text(
                                    text = "Starts with \"$firstChars…\" · ${question.phrase.transliteration}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RusAmber
                                )
                            }
                        } else {
                            Surface(
                                color = if (isCorrect == true) RusColors.success else RusColors.error,
                                contentColor = if (isCorrect == true) RusColors.onSuccess else RusColors.onError,
                                shape = TileShape,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isCorrect == true) Icons.Filled.Check else Icons.Filled.Close,
                                        contentDescription = null
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = if (isCorrect == true) {
                                            "Отлично! Correct."
                                        } else {
                                            "Expected: ${question.phrase.target}"
                                        },
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                itemsIndexed(
                    items = question.options,
                    key = { idx, opt -> "q_${state.currentIndex}_opt_${idx}_$opt" }
                ) { _, option ->
                    val correct = option == question.correctOption
                    val isSelected = option == selected
                    val (bg, fg, border) = when {
                        selected == null -> Triple(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.onSurface,
                            MaterialTheme.colorScheme.outlineVariant
                        )
                        correct -> Triple(RusColors.success, RusColors.onSuccess, RusColors.success)
                        isSelected -> Triple(RusColors.error, RusColors.onError, RusColors.error)
                        else -> Triple(
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.onSurfaceVariant,
                            MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                    Surface(
                        color = bg,
                        contentColor = fg,
                        border = BorderStroke(1.dp, border),
                        shape = TileShape,
                        onClick = { if (selected == null) onAnswer(option) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = option,
                                modifier = Modifier.weight(1f),
                                style = if (question.mode == QuizMode.EN_TO_RU) {
                                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                } else {
                                    MaterialTheme.typography.bodyLarge
                                }
                            )
                            if (selected != null && correct) {
                                Icon(Icons.Filled.Check, contentDescription = "Correct")
                            } else if (selected != null && isSelected && !correct) {
                                Icon(Icons.Filled.Close, contentDescription = "Wrong")
                            }
                        }
                    }
                }
            }
        }

        if (selected != null) {
            if (question.trapExplanation.isNotBlank() && state.nativeLanguageMode != NativeLanguageMode.ENGLISH) {
                item(key = "quiz_trap_feedback") {
                    val hitTrap = question.trapOption != null && selected == question.trapOption
                    val bannerText = when {
                        hitTrap -> "⚠ False-friend trap! ${question.trapExplanation}"
                        question.trapOption != null -> "⚠ Лъжлив приятел · ${question.trapExplanation}"
                        else -> question.trapExplanation
                    }
                    BgContrastBanner(
                        text = bannerText,
                        isWarning = hitTrap || question.trapOption != null || question.trapExplanation.startsWith("⚠")
                    )
                }
            }
            item(key = "quiz_next") {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onNext,
                    shape = TileShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(if (questionNumber == total) "See result" else "Next question")
                }
            }
        }
    }
}

@Composable
private fun ResultView(
    state: QuizState,
    onSpeak: (String) -> Unit,
    onRetryMissed: () -> Unit,
    onRestart: () -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenCrossroad: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pct = state.scorePercent
    val verdict = when {
        pct == 100 -> "Отлично! Perfect score."
        pct >= 80 -> "Очень хорошо! Strong recall."
        pct >= 60 -> "Хорошо! Keep practicing."
        else -> "Review the phrases below and try again."
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "result_summary") {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = TileShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Quiz complete", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "${state.correctCount} / ${state.totalQuestions}",
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Text(
                        text = "$pct% correct · Best: ${maxOf(state.bestQuizPercent, pct)}%",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = verdict,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        if (state.mistakes.isNotEmpty()) {
            item(key = "mistakes_header") {
                Text(
                    text = "Review missed phrases (${state.mistakes.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            itemsIndexed(
                items = state.mistakes,
                key = { idx, m -> "mistake_${idx}_${m.phrase.target}" }
            ) { _, mistake ->
                Card(
                    shape = TileShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, RusColors.error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = RussianText.display(mistake.phrase.target, mistake.phrase.stressed, state.showStressMarks),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (state.showTransliteration && mistake.phrase.transliteration.isNotBlank()) {
                                Text(
                                    text = mistake.phrase.transliteration,
                                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "Answer: ${mistake.expected}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = RusColors.success,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            Text(
                                text = "Your answer: ${mistake.chosen}",
                                style = MaterialTheme.typography.bodySmall,
                                color = RusColors.error
                            )
                        }
                        IconButton(onClick = { onSpeak(mistake.phrase.target) }) {
                            Icon(
                                imageVector = if (state.playingText == mistake.phrase.target) {
                                    Icons.Filled.Stop
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = "Hear Russian",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        item(key = "result_actions") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (val step = state.nextStep) {
                    is NextLessonStep.NextLesson -> {
                        Button(
                            onClick = { onOpenLesson(step.lesson.id) },
                            shape = TileShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Next lesson: ${step.lesson.title}")
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    is NextLessonStep.TakeCrossroad -> {
                        val crLabel = CrossroadProgression.shortLabel(step.crossroadId)
                        Button(
                            onClick = { onOpenCrossroad(step.crossroadId) },
                            shape = TileShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RusAmber,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Take $crLabel Crossroad")
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    else -> Unit
                }

                if (state.mistakes.isNotEmpty()) {
                    Button(
                        onClick = onRetryMissed,
                        shape = TileShape,
                        colors = ButtonDefaults.buttonColors(containerColor = RusAmber),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Retry missed (${state.mistakes.size})")
                    }
                }
                if (state.nextStep is NextLessonStep.NextLesson || state.nextStep is NextLessonStep.TakeCrossroad) {
                    FilledTonalButton(
                        onClick = onRestart,
                        shape = TileShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Quiz this lesson again")
                    }
                } else {
                    Button(
                        onClick = onRestart,
                        shape = TileShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("New quiz")
                    }
                }
                OutlinedButton(
                    onClick = onBack,
                    shape = TileShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(if (state.lessonId != null) "Back to lesson" else "Back to Home")
                }
            }
        }
    }
}

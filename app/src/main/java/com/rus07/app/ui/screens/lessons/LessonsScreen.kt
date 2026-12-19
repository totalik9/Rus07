package com.rus07.app.ui.screens.lessons

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.rus07.app.data.ContentRepository
import com.rus07.app.data.CrossroadProgression
import com.rus07.app.data.LessonProgression
import com.rus07.app.data.NextLessonStep
import com.rus07.app.data.UserProgressRepository
import com.rus07.app.data.model.CefrLevel
import com.rus07.app.data.model.Lesson
import com.rus07.app.ui.components.AnimatedGifView
import com.rus07.app.ui.components.CompactSearchBar
import com.rus07.app.ui.components.EmptyStateView
import com.rus07.app.ui.components.LevelBadge
import com.rus07.app.ui.components.TileShape
import com.rus07.app.ui.theme.RusAmber
import com.rus07.app.ui.theme.RusColors
import com.rus07.app.ui.theme.RusRoyalGold
import com.rus07.app.ui.theme.RusTealAccent
import com.rus07.app.ui.theme.RusViolet
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LessonsUiState(
    val lessons: List<Lesson> = emptyList(),
    val masteredPhrases: Set<String> = emptySet(),
    val passedCrossroads: Map<String, Int> = emptyMap(),
    val nextStep: NextLessonStep? = null
)

@HiltViewModel
class LessonsViewModel @Inject constructor(
    private val repo: ContentRepository,
    private val progressRepo: UserProgressRepository
) : ViewModel() {
    private val loadedLessons = MutableStateFlow<List<Lesson>>(emptyList())

    val state: StateFlow<LessonsUiState> = combine(
        loadedLessons,
        progressRepo.progress
    ) { lessons, progress ->
        LessonsUiState(
            lessons = lessons,
            masteredPhrases = progress.masteredPhrases,
            passedCrossroads = progress.passedCrossroads,
            nextStep = LessonProgression.recommendedNextStep(
                allLessons = lessons,
                lastLessonId = progress.lastLessonId,
                masteredPhrases = progress.masteredPhrases,
                passedCrossroads = progress.passedCrossroads
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LessonsUiState()
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            loadedLessons.value = repo.pack().lessons
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonsScreen(
    onLessonClick: (String) -> Unit,
    onOpenCrossroads: (crossroadId: String?, targetLevel: String?) -> Unit,
    initialLevel: String? = null,
    vm: LessonsViewModel = hiltViewModel()
) {
    val uiState by vm.state.collectAsState()
    var selectedLevel by rememberSaveable { mutableStateOf(initialLevel) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(initialLevel) {
        if (initialLevel != null) {
            selectedLevel = initialLevel
        }
    }

    val levelsToShow = if (selectedLevel == null) {
        CefrLevel.entries.toList()
    } else {
        listOfNotNull(CefrLevel.entries.firstOrNull { it.code == selectedLevel })
    }

    val query = searchQuery.trim().lowercase()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Topics") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "search_and_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Search topics or phrases…"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedLevel == null,
                                onClick = { selectedLevel = null },
                                label = { Text("All") },
                                shape = TileShape
                            )
                        }
                        items(CefrLevel.entries) { lvl ->
                            FilterChip(
                                selected = selectedLevel == lvl.code,
                                onClick = { selectedLevel = lvl.code },
                                label = { Text("${lvl.code} ${lvl.displayName}") },
                                shape = TileShape
                            )
                        }
                    }
                }
            }

            val nextLessonId = (uiState.nextStep as? NextLessonStep.NextLesson)?.lesson?.id
            val nextCrossroadId = (uiState.nextStep as? NextLessonStep.TakeCrossroad)?.crossroadId

            var totalMatches = 0
            levelsToShow.forEach { level ->
                val levelLessons = uiState.lessons
                    .filter { it.cefr == level }
                    .filter { lesson ->
                        query.isEmpty() ||
                            lesson.title.lowercase().contains(query) ||
                            lesson.descriptionEn.lowercase().contains(query) ||
                            lesson.phrases.any {
                                it.target.lowercase().contains(query) ||
                                    it.en.lowercase().contains(query) ||
                                    it.transliteration.lowercase().contains(query)
                            }
                    }

                if (levelLessons.isNotEmpty()) {
                    totalMatches += levelLessons.size
                    val levelUnlocked = CrossroadProgression.isLevelUnlocked(level, uiState.passedCrossroads)
                    val levelTotal = levelLessons.sumOf { it.phrases.size }
                    val levelMastered = levelLessons.sumOf { lesson ->
                        lesson.phrases.count { it.target in uiState.masteredPhrases }
                    }
                    item(key = "header_${level.code}") {
                        LevelHeader(
                            level = level,
                            mastered = levelMastered,
                            total = levelTotal,
                            unlocked = levelUnlocked
                        )
                    }
                    items(levelLessons, key = { it.id }) { lesson ->
                        val masteredCount = lesson.phrases.count { it.target in uiState.masteredPhrases }
                        LessonRowCard(
                            lesson = lesson,
                            masteredCount = masteredCount,
                            unlocked = levelUnlocked,
                            isNextUp = levelUnlocked && lesson.id == nextLessonId,
                            onClick = {
                                if (levelUnlocked) {
                                    onLessonClick(lesson.id)
                                } else {
                                    onOpenCrossroads(null, level.code)
                                }
                            }
                        )
                    }
                    if (query.isEmpty()) {
                        val crossroadId = CrossroadProgression.crossroadAfterLevel(level)
                        val passedPct = uiState.passedCrossroads[crossroadId]
                        val attemptable = CrossroadProgression.isCrossroadAttemptable(crossroadId, uiState.passedCrossroads)
                        item(key = "pitstop_$crossroadId") {
                            CrossroadPitStopCard(
                                crossroadId = crossroadId,
                                fromLevel = level,
                                passedPercent = passedPct,
                                attemptable = attemptable,
                                isNextUp = crossroadId == nextCrossroadId,
                                onClick = {
                                    if (attemptable) {
                                        onOpenCrossroads(crossroadId, null)
                                    } else {
                                        onOpenCrossroads(null, level.code)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            if (uiState.lessons.isNotEmpty() && totalMatches == 0) {
                item(key = "empty_topics") {
                    EmptyStateView(
                        title = "No matching topics",
                        subtitle = "Try another keyword or clear your level filter.",
                        actionLabel = "Reset filters",
                        onAction = {
                            searchQuery = ""
                            selectedLevel = null
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LevelHeader(level: CefrLevel, mastered: Int, total: Int, unlocked: Boolean) {
    val bg = if (!unlocked) {
        MaterialTheme.colorScheme.surfaceVariant
    } else when (level) {
        CefrLevel.A1 -> MaterialTheme.colorScheme.primary
        CefrLevel.A2 -> MaterialTheme.colorScheme.secondary
        CefrLevel.B1 -> RusTealAccent
        CefrLevel.B2 -> RusViolet
        CefrLevel.C1 -> RusRoyalGold
    }
    val fg = if (!unlocked) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else when (level) {
        CefrLevel.A1 -> MaterialTheme.colorScheme.onPrimary
        CefrLevel.A2 -> MaterialTheme.colorScheme.onSecondary
        CefrLevel.B1, CefrLevel.B2, CefrLevel.C1 -> Color.White
    }
    Surface(
        color = bg,
        contentColor = fg,
        border = if (!unlocked) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        shape = TileShape
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${level.code} · ${level.displayName}",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = if (unlocked) {
                        "$mastered of $total phrases learned"
                    } else {
                        "Locked · Pass preceding Crossroads to unlock ${level.code}"
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (!unlocked) {
                Icon(
                    Icons.Filled.Lock,
                    contentDescription = "Locked level",
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun CrossroadPitStopCard(
    crossroadId: String,
    fromLevel: CefrLevel,
    passedPercent: Int?,
    attemptable: Boolean,
    isNextUp: Boolean = false,
    onClick: () -> Unit
) {
    val passed = passedPercent != null
    val label = CrossroadProgression.shortLabel(crossroadId)
    val nextLevelText = when (fromLevel) {
        CefrLevel.A1 -> "unlock A2"
        CefrLevel.A2 -> "unlock B1"
        CefrLevel.B1 -> "unlock B2"
        CefrLevel.B2 -> "unlock C1"
        CefrLevel.C1 -> "earn the C1 Mastery Seal"
    }
    val containerColor = when {
        passed -> RusColors.success.copy(alpha = 0.12f)
        attemptable -> RusAmber.copy(alpha = 0.15f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }
    val borderColor = when {
        passed -> RusColors.success
        attemptable -> RusAmber
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val accent = when {
        passed -> RusColors.success
        attemptable -> RusAmber
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onClick,
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(if (attemptable && !passed) 1.5.dp else 1.dp, borderColor),
        shape = TileShape,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = when {
                    passed -> Icons.Filled.CheckCircle
                    attemptable -> Icons.Filled.Flag
                    else -> Icons.AutoMirrored.Filled.AltRoute
                },
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(26.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isNextUp && !passed) {
                        LevelBadge(
                            text = "NEXT UP",
                            containerColor = RusAmber,
                            contentColor = Color.White
                        )
                    }
                    Text(
                        text = "PIT STOP · CROSSROAD $label",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent
                    )
                }
                Text(
                    text = when {
                        passed -> "Passed ($passedPercent%) · Essentials verified"
                        attemptable -> "Pass 12 essential words, phrases & sentences (80%+) to $nextLevelText"
                        else -> "Locked pit stop · Pass earlier Crossroads first"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open Crossroad",
                tint = accent
            )
        }
    }
}

@Composable
private fun LessonRowCard(
    lesson: Lesson,
    masteredCount: Int,
    unlocked: Boolean,
    isNextUp: Boolean = false,
    onClick: () -> Unit
) {
    val total = lesson.phrases.size
    val completed = unlocked && total > 0 && masteredCount >= total
    val progress = if (unlocked && total > 0) masteredCount.toFloat() / total.toFloat() else 0f

    Surface(
        onClick = onClick,
        color = when {
            !unlocked -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            isNextUp -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f)
            else -> MaterialTheme.colorScheme.surface
        },
        contentColor = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(
            width = if (isNextUp) 1.5.dp else 1.dp,
            color = when {
                isNextUp -> MaterialTheme.colorScheme.primary
                completed -> RusColors.success.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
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
                        animate = false,
                        modifier = Modifier
                            .size(44.dp)
                            .padding(end = 10.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    if (isNextUp) {
                        LevelBadge(
                            text = if (masteredCount > 0) "CONTINUE · NEXT UP" else "NEXT UP",
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = lesson.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        if (completed) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = "Completed",
                                tint = RusColors.success,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (lesson.descriptionEn.isNotBlank()) {
                        Text(
                            text = if (unlocked) lesson.descriptionEn else "Unlock ${lesson.cefr.code} via Crossroads to study this topic",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                Icon(
                    imageVector = if (unlocked) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.Filled.Lock,
                    contentDescription = if (unlocked) "Open topic" else "Locked topic",
                    tint = if (isNextUp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = if (completed) RusColors.success else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Butt,
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(TileShape)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (unlocked) "$masteredCount/$total" else "Locked",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (completed) RusColors.success else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

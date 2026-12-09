package com.rus07.app.ui.screens.grammar

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Abc
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.model.GrammarExample
import com.rus07.app.data.model.GrammarQuickCheck
import com.rus07.app.data.model.GrammarSection
import com.rus07.app.ui.components.AnimatedGifView
import com.rus07.app.ui.components.CompactSearchBar
import com.rus07.app.ui.components.EmptyStateView
import com.rus07.app.ui.components.LevelBadge
import com.rus07.app.ui.components.PillShape
import com.rus07.app.ui.components.TileShape
import com.rus07.app.ui.theme.RusAmber
import com.rus07.app.ui.theme.RusErrorLight
import com.rus07.app.ui.theme.RusSuccessLight
import com.rus07.app.ui.util.RussianText
import kotlin.random.Random

private enum class GrammarFilter(val labelEn: String, val labelBg: String) {
    ALL("All", "Всички"),
    A1("A1", "A1"),
    A2("A2", "A2"),
    B1("B1", "B1"),
    B2("B2", "B2"),
    C1("C1", "C1"),
    UNREAD("Unread", "Непрочетени")
}

private val CaseLabSectionIds = setOf(
    "cases-intro", "case-nominative", "case-genitive", "case-dative",
    "case-accusative", "case-instrumental", "case-prepositional",
    "verbs-present", "verbs-past", "verbs-future", "verb-aspect",
    "verbs-of-motion", "aspect-advanced"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrammarScreen(
    onBack: () -> Unit,
    initialSectionId: String? = null,
    onOpenAlphabet: (() -> Unit)? = null,
    onOpenCaseLab: (() -> Unit)? = null,
    vm: GrammarViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(GrammarFilter.ALL) }
    val expandedIds = remember { mutableStateMapOf<String, Boolean>() }
    var allExpanded by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()

    DisposableEffect(Unit) {
        onDispose { vm.stopAudio() }
    }

    LaunchedEffect(initialSectionId, state.sections) {
        if (!initialSectionId.isNullOrBlank() && state.sections.isNotEmpty()) {
            expandedIds[initialSectionId] = true
            val idx = state.sections.indexOfFirst { it.id == initialSectionId }
            if (idx >= 0) {
                listState.animateScrollToItem(idx + 1)
            }
        }
    }

    val isEnglishPrimary = state.nativeLanguageMode == NativeLanguageMode.ENGLISH

    val normalized = query.trim().lowercase()
    val filtered = state.sections.filter { s ->
        val matchesFilter = when (filter) {
            GrammarFilter.ALL -> true
            GrammarFilter.A1 -> s.level.equals("A1", ignoreCase = true)
            GrammarFilter.A2 -> s.level.equals("A2", ignoreCase = true)
            GrammarFilter.B1 -> s.level.equals("B1", ignoreCase = true)
            GrammarFilter.B2 -> s.level.equals("B2", ignoreCase = true)
            GrammarFilter.C1 -> s.level.equals("C1", ignoreCase = true)
            GrammarFilter.UNREAD -> s.id !in state.readSectionIds
        }
        val matchesQuery = normalized.isEmpty() ||
            s.title.lowercase().contains(normalized) ||
            s.titleEn.lowercase().contains(normalized) ||
            s.body.lowercase().contains(normalized) ||
            s.bodyEn.lowercase().contains(normalized) ||
            s.examples.any {
                it.ru.lowercase().contains(normalized) ||
                    it.bg.lowercase().contains(normalized) ||
                    it.en.lowercase().contains(normalized)
            }
        matchesFilter && matchesQuery
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (isEnglishPrimary) "Russian Grammar"
                        else if (state.title.isNotEmpty()) state.title
                        else "Граматика"
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.sections.isNotEmpty()) {
                        IconButton(onClick = {
                            allExpanded = !allExpanded
                            state.sections.forEach { expandedIds[it.id] = allExpanded }
                        }) {
                            Icon(
                                imageVector = if (allExpanded) Icons.Filled.UnfoldLess else Icons.Filled.UnfoldMore,
                                contentDescription = if (allExpanded) "Collapse all" else "Expand all"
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
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "grammar_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val readProgress = if (state.sections.isNotEmpty()) {
                            state.readSectionIds.size.toFloat() / state.sections.size.toFloat()
                        } else 0f
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = TileShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isEnglishPrimary) "Grammar mastery (A1–C1)" else "Овладяна граматика (A1–C1)",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "${state.readSectionIds.size} / ${state.sections.size}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { readProgress },
                                    strokeCap = StrokeCap.Butt,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(TileShape)
                                )
                                Text(
                                    text = if (isEnglishPrimary) {
                                        "Every guide includes a cheat-sheet formula, watch-out pitfall, audio examples & interactive quick check."
                                    } else {
                                        "Всеки урок включва формула, честа грешка, аудио примери и интерактивна проверка."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        CompactSearchBar(
                            query = query,
                            onQueryChange = { query = it },
                            placeholder = if (isEnglishPrimary) {
                                "Search topic, case, verb…"
                            } else {
                                "Търси тема, падеж, глагол…"
                            }
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(GrammarFilter.entries.size) { idx ->
                                val f = GrammarFilter.entries[idx]
                                FilterChip(
                                    selected = filter == f,
                                    onClick = { filter = f },
                                    label = { Text(if (isEnglishPrimary) f.labelEn else f.labelBg) },
                                    shape = TileShape
                                )
                            }
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item(key = "grammar_empty") {
                        EmptyStateView(
                            title = if (isEnglishPrimary) "No matching topics" else "Няма намерени теми",
                            subtitle = if (isEnglishPrimary) {
                                "Try another keyword or clear the filter."
                            } else {
                                "Опитайте с друга ключова дума или премахнете филтъра."
                            },
                            actionLabel = if (isEnglishPrimary) "Show all" else "Покажи всички",
                            onAction = {
                                query = ""
                                filter = GrammarFilter.ALL
                            }
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { section ->
                        val isExpanded = expandedIds[section.id]
                            ?: (normalized.isNotEmpty() ||
                                section.id == initialSectionId ||
                                (initialSectionId == null && section.id == state.sections.firstOrNull()?.id))
                        GrammarCard(
                            section = section,
                            isExpanded = isExpanded,
                            isRead = section.id in state.readSectionIds,
                            showStressMarks = state.showStressMarks,
                            nativeLanguageMode = state.nativeLanguageMode,
                            playingText = state.playingText,
                            onToggleExpand = { expandedIds[section.id] = !isExpanded },
                            onToggleRead = { vm.toggleRead(section.id) },
                            onMarkMastered = {
                                if (section.id !in state.readSectionIds) {
                                    vm.toggleRead(section.id)
                                }
                            },
                            onSpeak = vm::toggleSpeak,
                            onSpeakSlow = vm::speakSlow,
                            onOpenAlphabet = if (section.id == "alphabet") onOpenAlphabet else null,
                            onOpenCaseLab = if (section.id in CaseLabSectionIds) onOpenCaseLab else null
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GrammarCard(
    section: GrammarSection,
    isExpanded: Boolean,
    isRead: Boolean,
    showStressMarks: Boolean,
    nativeLanguageMode: NativeLanguageMode,
    playingText: String?,
    onToggleExpand: () -> Unit,
    onToggleRead: () -> Unit,
    onMarkMastered: () -> Unit,
    onSpeak: (String) -> Unit,
    onSpeakSlow: (String) -> Unit,
    onOpenAlphabet: (() -> Unit)?,
    onOpenCaseLab: (() -> Unit)?
) {
    val primaryTitle = when (nativeLanguageMode) {
        NativeLanguageMode.ENGLISH -> section.titleEn.ifBlank { section.title }
        NativeLanguageMode.BULGARIAN -> section.title
        NativeLanguageMode.BOTH -> section.titleEn.ifBlank { section.title }
    }
    val secondaryTitle = if (nativeLanguageMode == NativeLanguageMode.BOTH && section.titleEn.isNotBlank()) {
        section.title
    } else null

    Card(
        shape = TileShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isRead) RusSuccessLight.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (section.gif.isNotBlank()) {
                    AnimatedGifView(
                        assetPath = section.gif,
                        contentDescription = primaryTitle,
                        animate = isExpanded,
                        modifier = Modifier
                            .size(40.dp)
                            .padding(end = 10.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LevelBadge(text = section.level)
                        if (isRead) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = "Read",
                                tint = RusSuccessLight,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = primaryTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    if (secondaryTitle != null) {
                        Text(
                            text = secondaryTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))

                    if (section.pattern.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            shape = TileShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (nativeLanguageMode == NativeLanguageMode.BULGARIAN) "КЛЮЧОВА ФОРМУЛА" else "KEY PATTERN",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = if (showStressMarks) section.pattern else RussianText.stripStress(section.pattern),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                )
                            }
                        }
                    }

                    when (nativeLanguageMode) {
                        NativeLanguageMode.ENGLISH -> {
                            Text(
                                text = section.bodyEn.ifBlank { section.body },
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        NativeLanguageMode.BULGARIAN -> {
                            Text(
                                text = section.body,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        NativeLanguageMode.BOTH -> {
                            if (section.bodyEn.isNotBlank()) {
                                Text(
                                    text = section.bodyEn,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "БГ: ${section.body}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text(text = section.body, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }

                    val pitfall = RussianText.primaryTranslation(section.pitfallEn, section.pitfallBg, nativeLanguageMode)
                    if (pitfall.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = RusAmber.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, RusAmber.copy(alpha = 0.6f)),
                            shape = TileShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Filled.WarningAmber,
                                    contentDescription = null,
                                    tint = RusAmber,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .padding(top = 1.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = if (nativeLanguageMode == NativeLanguageMode.BULGARIAN) "ВНИМАНИЕ · ЧЕСТА ГРЕШКА" else "WATCH OUT · COMMON MISTAKE",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = RusAmber
                                    )
                                    Text(
                                        text = if (showStressMarks) pitfall else RussianText.stripStress(pitfall),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    if (onOpenAlphabet != null) {
                        Spacer(Modifier.height(12.dp))
                        FilledTonalButton(
                            onClick = onOpenAlphabet,
                            shape = TileShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Abc, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open interactive Cyrillic alphabet trainer")
                        }
                    } else if (onOpenCaseLab != null) {
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = onOpenCaseLab,
                            shape = TileShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Construction, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Practice in Case & Verb Lab")
                        }
                    }

                    if (section.examples.isNotEmpty()) {
                        Text(
                            text = if (nativeLanguageMode == NativeLanguageMode.BULGARIAN) "Примери" else "Examples",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            section.examples.forEach { ex ->
                                ExampleRow(
                                    ex = ex,
                                    showStressMarks = showStressMarks,
                                    nativeLanguageMode = nativeLanguageMode,
                                    isPlaying = playingText == ex.ru,
                                    onSpeak = { onSpeak(ex.ru) },
                                    onSpeakSlow = { onSpeakSlow(ex.ru) }
                                )
                            }
                        }
                    }

                    section.quickCheck?.let { qc ->
                        Spacer(Modifier.height(14.dp))
                        InlineQuickCheckBox(
                            sectionId = section.id,
                            quickCheck = qc,
                            showStressMarks = showStressMarks,
                            nativeLanguageMode = nativeLanguageMode,
                            onSpeak = onSpeak,
                            onSolvedCorrectly = onMarkMastered
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Surface(
                            onClick = onToggleRead,
                            shape = PillShape,
                            color = if (isRead) RusSuccessLight.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (isRead) RusSuccessLight else MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isRead) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        isRead && nativeLanguageMode == NativeLanguageMode.ENGLISH -> "Read"
                                        isRead -> "Прочетено"
                                        nativeLanguageMode == NativeLanguageMode.ENGLISH -> "Mark as read"
                                        else -> "Отбележи като прочетено"
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExampleRow(
    ex: GrammarExample,
    showStressMarks: Boolean,
    nativeLanguageMode: NativeLanguageMode,
    isPlaying: Boolean,
    onSpeak: () -> Unit,
    onSpeakSlow: () -> Unit
) {
    val displayRu = RussianText.display(ex.ru, ex.stressed, showStressMarks)
    val primaryGloss = RussianText.primaryTranslation(ex.en.ifBlank { ex.bg }, ex.bg, nativeLanguageMode)
    val secondaryBg = if (ex.en.isNotBlank()) RussianText.secondaryBulgarian(ex.bg, nativeLanguageMode) else null

    Surface(
        onClick = onSpeak,
        color = if (isPlaying) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        border = if (isPlaying) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        shape = TileShape,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayRu,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
                if (ex.ipa.isNotBlank()) {
                    Text(
                        text = "/${ex.ipa}/",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = primaryGloss,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 2.dp)
                )
                if (secondaryBg != null) {
                    Text(
                        text = "БГ: $secondaryBg",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onSpeakSlow, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Filled.SlowMotionVideo,
                    contentDescription = "Hear slowly",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onSpeak, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = if (isPlaying) "Stop" else "Hear Russian",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun InlineQuickCheckBox(
    sectionId: String,
    quickCheck: GrammarQuickCheck,
    showStressMarks: Boolean,
    nativeLanguageMode: NativeLanguageMode,
    onSpeak: (String) -> Unit,
    onSolvedCorrectly: () -> Unit
) {
    val shuffledOptions = remember(sectionId, quickCheck.options) {
        quickCheck.options.shuffled(Random(sectionId.hashCode()))
    }
    var selected by rememberSaveable(sectionId) { mutableStateOf<String?>(null) }
    val answered = selected != null
    val isCorrect = selected == quickCheck.correctOption
    val prompt = RussianText.primaryTranslation(quickCheck.promptEn, quickCheck.promptBg, nativeLanguageMode)
    val explanation = RussianText.primaryTranslation(quickCheck.explanationEn, quickCheck.explanationBg, nativeLanguageMode)
    val sentence = RussianText.display(quickCheck.sentenceRu, quickCheck.sentenceStressed, showStressMarks)

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            width = 1.dp,
            color = when {
                !answered -> MaterialTheme.colorScheme.outlineVariant
                isCorrect -> RusSuccessLight
                else -> RusErrorLight
            }
        ),
        shape = TileShape,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Filled.Quiz,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (nativeLanguageMode == NativeLanguageMode.BULGARIAN) "БЪРЗА ПРОВЕРКА" else "QUICK CHECK",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(text = prompt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = sentence,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                shuffledOptions.forEach { option ->
                    val chosen = selected == option
                    val rightOption = option == quickCheck.correctOption
                    val bg = when {
                        !answered -> MaterialTheme.colorScheme.surface
                        rightOption -> RusSuccessLight.copy(alpha = 0.16f)
                        chosen -> RusErrorLight.copy(alpha = 0.16f)
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val border = when {
                        !answered -> MaterialTheme.colorScheme.outlineVariant
                        rightOption -> RusSuccessLight
                        chosen -> RusErrorLight
                        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    }
                    Surface(
                        onClick = {
                            if (!answered) {
                                selected = option
                                if (option == quickCheck.correctOption) {
                                    onSolvedCorrectly()
                                }
                            }
                        },
                        color = bg,
                        border = BorderStroke(if (answered && (rightOption || chosen)) 1.5.dp else 1.dp, border),
                        shape = TileShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (showStressMarks) option else RussianText.stripStress(option),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (answered && rightOption) FontWeight.Bold else FontWeight.Normal
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            if (answered && rightOption) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = "Correct", tint = RusSuccessLight, modifier = Modifier.size(18.dp))
                            } else if (answered && chosen) {
                                Icon(Icons.Filled.Close, contentDescription = "Incorrect", tint = RusErrorLight, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            if (answered) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isCorrect) "✓ Correct · Rule mastered" else "✗ Not quite — review the rule",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isCorrect) RusSuccessLight else RusErrorLight,
                        modifier = Modifier.weight(1f)
                    )
                    if (quickCheck.audioText.isNotBlank()) {
                        IconButton(
                            onClick = { onSpeak(quickCheck.audioText) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Hear complete sentence",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (!isCorrect) {
                        IconButton(
                            onClick = { selected = null },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = "Try again",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                if (explanation.isNotBlank()) {
                    Text(
                        text = if (showStressMarks) explanation else RussianText.stripStress(explanation),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

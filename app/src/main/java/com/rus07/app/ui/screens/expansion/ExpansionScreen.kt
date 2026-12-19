package com.rus07.app.ui.screens.expansion

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.model.CefrLevel
import com.rus07.app.data.model.Phrase
import com.rus07.app.data.model.PhraseEntry
import com.rus07.app.data.model.WordEntry
import com.rus07.app.ui.components.BgContrastBanner
import com.rus07.app.ui.components.CognateStatusBadge
import com.rus07.app.ui.components.CompactSearchBar
import com.rus07.app.ui.components.EmptyStateView
import com.rus07.app.ui.components.FlashcardDeck
import com.rus07.app.ui.components.LevelBadge
import com.rus07.app.ui.components.PillShape
import com.rus07.app.ui.components.TileShape
import com.rus07.app.ui.theme.RusAmber
import com.rus07.app.ui.theme.RusColors
import com.rus07.app.ui.theme.RusTealAccent
import com.rus07.app.ui.util.DictionaryMorphology
import com.rus07.app.ui.util.LangType
import com.rus07.app.ui.util.RussianText

private enum class PosFilter(val label: String, val rawPos: String?) {
    ALL("All", null),
    FALSE_FRIENDS("⚠ Traps", "false_friends"),
    COGNATES("Cognates", "cognates"),
    TO_LEARN("To Learn", "to_learn"),
    KNOWN("Known", "known"),
    SAVED("Saved", "saved"),
    ROOTS("Root Families", "roots"),
    NOUN("Nouns", "noun"),
    VERB("Verbs", "verb"),
    ADJECTIVE("Adjectives", "adjective"),
    ADVERB("Adverbs", "adverb"),
    PRONOUN("Pronouns", "pronoun"),
    OTHER("Other", "other")
}

private enum class DictSort(val label: String) {
    FREQUENCY("Freq #"),
    ALPHABETICAL("А–Я")
}

private val CorePosSet = setOf("noun", "verb", "adjective", "adverb", "pronoun")

private val DialogueTitles = mapOf(
    1 to "A1 · Meeting & Greetings",
    2 to "A1 · Home, Family & Age",
    3 to "A1 · Time & Daily Schedule",
    4 to "A1 · At the Café",
    5 to "A2 · Getting Around",
    6 to "A2 · Shopping",
    7 to "A2 · Doctor & Pharmacy",
    8 to "B1 · Job Interview & Career",
    9 to "B1 · Renting an Apartment",
    10 to "B2 · Business Negotiation",
    11 to "B2 · Cinema Debate & Idioms",
    12 to "C1 · Executive Crisis Resolution"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpansionScreen(
    onBack: () -> Unit,
    onQuizDictionaryLevel: (String) -> Unit = {},
    vm: ExpansionViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var cefrFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var posFilter by rememberSaveable { mutableStateOf(PosFilter.ALL) }
    var sortMode by rememberSaveable { mutableStateOf(DictSort.FREQUENCY) }
    var rootFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var inspectedWordTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var flashcardDrillWords by remember { mutableStateOf<List<Phrase>?>(null) }
    var roleplayHideB by rememberSaveable { mutableStateOf(false) }
    val revealedRoleplayLines = remember { mutableStateMapOf<String, Boolean>() }

    BackHandler(enabled = flashcardDrillWords != null) {
        vm.stopAudio()
        flashcardDrillWords = null
    }

    DisposableEffect(Unit) {
        onDispose { vm.stopAudio() }
    }

    var debouncedQuery by remember { mutableStateOf(searchQuery) }
    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            debouncedQuery = ""
        } else {
            delay(120L)
            debouncedQuery = searchQuery
        }
    }
    val normalized = remember(debouncedQuery) { DictionaryMorphology.normalizeSearch(debouncedQuery) }
    val bgQueryCandidates = remember(normalized) { DictionaryMorphology.bulgarianLemmaCandidates(normalized) }

    val wordLookupMap = state.wordLookupMap
    val wordRankMap = remember(state.indexedWords) {
        state.indexedWords.associate { it.word.target to it.rank }
    }

    val cefrScopeWords = remember(state.words, cefrFilter) {
        if (cefrFilter == null) state.words else state.words.filter { it.cefr.equals(cefrFilter, ignoreCase = true) }
    }
    val cefrKnownCount = remember(cefrScopeWords, state.masteredPhrases) {
        cefrScopeWords.count { it.target in state.masteredPhrases }
    }

    val needsMastered = posFilter == PosFilter.TO_LEARN || posFilter == PosFilter.KNOWN
    val needsBookmarks = posFilter == PosFilter.SAVED
    val activeMastered = if (needsMastered) state.masteredPhrases else emptySet()
    val activeBookmarks = if (needsBookmarks) state.bookmarkedItems else emptySet()
    val sourceIndexed = if (sortMode == DictSort.ALPHABETICAL) state.indexedWordsAlpha else state.indexedWords

    val filteredWords by produceState(
        initialValue = sourceIndexed,
        sourceIndexed,
        cefrFilter,
        posFilter,
        rootFilter,
        normalized,
        bgQueryCandidates,
        activeMastered,
        activeBookmarks
    ) {
        value = withContext(Dispatchers.Default) {
            sourceIndexed.filter { item ->
                val w = item.word
                val matchesCefr = cefrFilter == null || w.cefr.equals(cefrFilter, ignoreCase = true)
                val matchesRoot = rootFilter == null || w.rootFamily == rootFilter
                val matchesPos = when (posFilter) {
                    PosFilter.ALL -> true
                    PosFilter.FALSE_FRIENDS -> w.isFalseFriend
                    PosFilter.COGNATES -> w.isCognate
                    PosFilter.TO_LEARN -> w.target !in activeMastered
                    PosFilter.KNOWN -> w.target in activeMastered
                    PosFilter.SAVED -> w.target in activeBookmarks
                    PosFilter.ROOTS -> w.rootFamily.isNotBlank()
                    PosFilter.OTHER -> w.pos.lowercase() !in CorePosSet
                    else -> w.pos.equals(posFilter.rawPos, ignoreCase = true)
                }
                val matchesQuery = normalized.isEmpty() ||
                    item.searchBlob.contains(normalized) ||
                    (bgQueryCandidates.isNotEmpty() && item.bgLemmaSet.any { it in bgQueryCandidates })
                matchesCefr && matchesRoot && matchesPos && matchesQuery
            }
        }
    }

    val filteredPhrases = remember(state.phrases, cefrFilter, normalized) {
        state.phrases.filter { p ->
            val matchesCefr = cefrFilter == null || p.level.equals(cefrFilter, ignoreCase = true)
            val matchesQuery = normalized.isEmpty() ||
                DictionaryMorphology.normalizeSearch(p.target).contains(normalized) ||
                DictionaryMorphology.normalizeSearch(p.en).contains(normalized) ||
                DictionaryMorphology.normalizeSearch(p.bg).contains(normalized) ||
                DictionaryMorphology.normalizeSearch(p.transliteration).contains(normalized)
            matchesCefr && matchesQuery
        }
    }

    val inspectedWord = inspectedWordTarget?.let { t ->
        state.words.firstOrNull { it.target == t } ?: wordLookupMap[DictionaryMorphology.normalizeSearch(t)]
    }
    if (inspectedWord != null) {
        WordInspectorSheet(
            word = inspectedWord,
            frequencyRank = wordRankMap[inspectedWord.target] ?: 0,
            totalWords = state.words.size,
            allWords = state.words,
            wordLookupMap = wordLookupMap,
            lessons = state.lessons,
            dialogues = state.phrases,
            stories = state.stories,
            isBookmarked = inspectedWord.target in state.bookmarkedItems,
            isMastered = inspectedWord.target in state.masteredPhrases,
            inSrsQueue = inspectedWord.target in state.srsCards,
            showTransliteration = state.showTransliteration,
            showStressMarks = state.showStressMarks,
            nativeLanguageMode = state.nativeLanguageMode,
            playingText = state.playingText,
            onSpeak = vm::toggleSpeak,
            onSpeakSlow = vm::speakSlow,
            onToggleBookmark = { vm.toggleBookmark(inspectedWord.target) },
            onToggleMastered = { vm.toggleMastered(inspectedWord.target) },
            onQueueSrs = { vm.queueForSrs(inspectedWord.target) },
            onInspectOther = { nextTarget -> inspectedWordTarget = nextTarget },
            onFilterByRoot = { root ->
                rootFilter = root
                inspectedWordTarget = null
            },
            onDismiss = { inspectedWordTarget = null }
        )
    }

    val groupedDialogues = remember(filteredPhrases) {
        filteredPhrases.groupBy { it.lesson }.toSortedMap()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (flashcardDrillWords != null) "Dictionary Drill" else "Dictionary & dialogues")
                },
                navigationIcon = {
                    IconButton(onClick = {
                        vm.stopAudio()
                        if (flashcardDrillWords != null) {
                            flashcardDrillWords = null
                        } else {
                            onBack()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        val drillDeck = flashcardDrillWords
        if (drillDeck != null) {
            FlashcardDeck(
                phrases = drillDeck,
                showTransliteration = state.showTransliteration,
                showStressMarks = state.showStressMarks,
                nativeLanguageMode = state.nativeLanguageMode,
                playingText = state.playingText,
                onPlay = vm::toggleSpeak,
                onPlaySlow = vm::speakSlow,
                onMarkMastered = { vm.recordReview(it, true) },
                onReviewResult = vm::recordReview,
                onExit = { flashcardDrillWords = null },
                modifier = Modifier.padding(padding)
            )
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Words (${state.words.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Dialogues (${state.phrases.size})") }
                )
            }

            if (state.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                val listState = rememberLazyListState()
                LaunchedEffect(rootFilter) {
                    if (rootFilter != null) {
                        listState.animateScrollToItem(0)
                    }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "expansion_search") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompactSearchBar(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                placeholder = if (selectedTab == 0) {
                                    "Search 3,000 words (RU, Latin, EN, БГ, root)…"
                                } else {
                                    "Search dialogue lines…"
                                }
                            )

                            // CEFR level chips (A1 -> C1)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = cefrFilter == null,
                                        onClick = { cefrFilter = null },
                                        label = { Text("All A1–C1") },
                                        shape = TileShape
                                    )
                                }
                                items(CefrLevel.entries.size) { idx ->
                                    val lvl = CefrLevel.entries[idx]
                                    FilterChip(
                                        selected = cefrFilter == lvl.code,
                                        onClick = { cefrFilter = lvl.code },
                                        label = { Text(lvl.code) },
                                        shape = TileShape
                                    )
                                }
                            }

                            if (selectedTab == 0) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(PosFilter.entries.size) { idx ->
                                        val filter = PosFilter.entries[idx]
                                        FilterChip(
                                            selected = posFilter == filter,
                                            onClick = { posFilter = filter },
                                            label = { Text(filter.label) },
                                            shape = TileShape
                                        )
                                    }
                                }

                                if (rootFilter != null) {
                                    Surface(
                                        onClick = { rootFilter = null },
                                        color = RusTealAccent.copy(alpha = 0.16f),
                                        contentColor = RusTealAccent,
                                        shape = TileShape
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Filled.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                "Root family: $rootFilter (${filteredWords.size} words)",
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Icon(Icons.Filled.Close, contentDescription = "Clear root filter", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }

                                val masteryProgress = if (cefrScopeWords.isNotEmpty()) {
                                    cefrKnownCount.toFloat() / cefrScopeWords.size.toFloat()
                                } else 0f
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    shape = TileShape,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${cefrFilter ?: "A1–C1"} Vocabulary Mastery",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                            )
                                            Text(
                                                text = "$cefrKnownCount / ${cefrScopeWords.size} known",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { masteryProgress },
                                            strokeCap = StrokeCap.Butt,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .clip(TileShape)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            val sample = filteredWords.shuffled().take(20).map { item ->
                                                val w = item.word
                                                Phrase(
                                                    en = w.en,
                                                    target = w.target,
                                                    stressed = w.stressed,
                                                    transliteration = w.transliteration,
                                                    bg = w.definitionBg,
                                                    bgContrast = if (w.bgContrastNote.isNotBlank()) "⚠ ${w.bgContrastNote}" else "",
                                                    register = w.cefr
                                                )
                                            }
                                            if (sample.isNotEmpty()) {
                                                flashcardDrillWords = sample
                                            }
                                        },
                                        enabled = filteredWords.isNotEmpty(),
                                        shape = TileShape,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Style, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Drill flashcards")
                                    }
                                    OutlinedButton(
                                        onClick = { onQuizDictionaryLevel(cefrFilter ?: "ALL") },
                                        shape = TileShape,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Quiz, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Quiz ${cefrFilter ?: "words"}")
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Showing ${filteredWords.size} of ${state.words.size} words",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Surface(
                                        onClick = {
                                            sortMode = if (sortMode == DictSort.FREQUENCY) DictSort.ALPHABETICAL else DictSort.FREQUENCY
                                        },
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        shape = PillShape
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Text("Sort: ${sortMode.label}", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = roleplayHideB,
                                        onClick = {
                                            roleplayHideB = !roleplayHideB
                                            revealedRoleplayLines.clear()
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled.VisibilityOff,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text("Roleplay: hide Speaker B") },
                                        shape = TileShape
                                    )
                                    Text(
                                        text = "${groupedDialogues.size} scenes",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (selectedTab == 0) {
                        if (filteredWords.isEmpty()) {
                            item(key = "words_empty") {
                                EmptyStateView(
                                    title = "No matching words",
                                    subtitle = "Try another keyword or clear your CEFR, POS, or root filter.",
                                    actionLabel = "Reset filters",
                                    onAction = {
                                        searchQuery = ""
                                        cefrFilter = null
                                        posFilter = PosFilter.ALL
                                        rootFilter = null
                                    }
                                )
                            }
                        } else {
                            itemsIndexed(
                                items = filteredWords,
                                key = { index, item -> "word_${index}_${item.word.target}" }
                            ) { _, item ->
                                val word = item.word
                                WordStudyCard(
                                    word = word,
                                    frequencyRank = item.rank,
                                    aspectPartner = item.aspectPartner,
                                    showTransliteration = state.showTransliteration,
                                    showStressMarks = state.showStressMarks,
                                    nativeLanguageMode = state.nativeLanguageMode,
                                    isBookmarked = word.target in state.bookmarkedItems,
                                    isMastered = word.target in state.masteredPhrases,
                                    playingText = state.playingText,
                                    onSpeak = vm::toggleSpeak,
                                    onSpeakSlow = vm::speakSlow,
                                    onToggleBookmark = { vm.toggleBookmark(word.target) },
                                    onToggleMastered = { vm.toggleMastered(word.target) },
                                    onSelectRoot = { root -> rootFilter = if (rootFilter == root) null else root },
                                    onOpenDetails = { inspectedWordTarget = word.target },
                                    onOpenPartner = { p -> inspectedWordTarget = p }
                                )
                            }
                        }
                    } else {
                        if (groupedDialogues.isEmpty()) {
                            item(key = "dialogues_empty") {
                                EmptyStateView(
                                    title = "No matching dialogues",
                                    subtitle = "Try clearing the search query or level filter.",
                                    actionLabel = "Reset filters",
                                    onAction = {
                                        searchQuery = ""
                                        cefrFilter = null
                                    }
                                )
                            }
                        } else {
                            groupedDialogues.forEach { (lessonNum, lines) ->
                                item(key = "dlg_header_$lessonNum") {
                                    val sceneTitle = DialogueTitles[lessonNum] ?: "Dialogue $lessonNum"
                                    val scenePlaying = state.isPlayingSequence && lines.any { it.target == state.playingText }
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        shape = TileShape,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = sceneTitle,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                modifier = Modifier.weight(1f)
                                            )
                                            FilledTonalButton(
                                                onClick = { vm.playDialogue(lines.map { it.target }) },
                                                shape = TileShape
                                            ) {
                                                Icon(
                                                    imageVector = if (scenePlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(if (scenePlaying) "Stop" else "Play scene", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }

                                itemsIndexed(
                                    items = lines,
                                    key = { idx, p -> "dlg_${lessonNum}_${idx}_${p.target}" }
                                ) { idx, phrase ->
                                    val speaker = phrase.speaker.ifBlank { if (idx % 2 == 0) "A" else "B" }
                                    val isHidden = roleplayHideB && speaker == "B" && revealedRoleplayLines[phrase.target] != true
                                    DialogueBubbleCard(
                                        phrase = phrase,
                                        speaker = speaker,
                                        isHidden = isHidden,
                                        showTransliteration = state.showTransliteration,
                                        showStressMarks = state.showStressMarks,
                                        nativeLanguageMode = state.nativeLanguageMode,
                                        isPlaying = state.playingText == phrase.target,
                                        isBookmarked = phrase.target in state.bookmarkedItems,
                                        onTapCard = {
                                            if (isHidden) {
                                                revealedRoleplayLines[phrase.target] = true
                                                vm.toggleSpeak(phrase.target)
                                            } else {
                                                vm.toggleSpeak(phrase.target)
                                            }
                                        },
                                        onSpeakSlow = { vm.speakSlow(phrase.target) },
                                        onToggleBookmark = { vm.toggleBookmark(phrase.target) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordStudyCard(
    word: WordEntry,
    frequencyRank: Int,
    aspectPartner: String?,
    showTransliteration: Boolean,
    showStressMarks: Boolean,
    nativeLanguageMode: NativeLanguageMode,
    isBookmarked: Boolean,
    isMastered: Boolean,
    playingText: String?,
    onSpeak: (String) -> Unit,
    onSpeakSlow: (String) -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleMastered: () -> Unit,
    onSelectRoot: (String) -> Unit,
    onOpenDetails: () -> Unit,
    onOpenPartner: (String) -> Unit
) {
    val isWordPlaying = playingText == word.target
    val isExamplePlaying = word.example.isNotBlank() && playingText == word.example
    val bgColor by animateColorAsState(
        targetValue = if (isWordPlaying || isExamplePlaying) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "wordCardBg"
    )
    val displayRussian = RussianText.display(word.target, word.stressed, showStressMarks)
    val primaryGloss = RussianText.primaryTranslation(word.en, word.definitionBg, nativeLanguageMode)
    val secondaryBg = RussianText.secondaryBulgarian(word.definitionBg, nativeLanguageMode)

    Card(
        shape = TileShape,
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = BorderStroke(
            width = if (isWordPlaying || isExamplePlaying) 2.dp else 1.dp,
            color = when {
                isWordPlaying || isExamplePlaying -> MaterialTheme.colorScheme.primary
                isMastered -> RusColors.success.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSpeak(word.target) }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LevelBadge(text = word.cefr)
                        if (frequencyRank > 0) {
                            Text(
                                text = "#$frequencyRank",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (word.pos.isNotBlank()) {
                            LevelBadge(
                                text = word.pos,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        if (nativeLanguageMode != NativeLanguageMode.ENGLISH) {
                            CognateStatusBadge(word = word)
                        }
                        if (word.ipa.isNotBlank()) {
                            Text(
                                text = "/${word.ipa}/",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = displayRussian,
                        style = LangType.russianHero(MaterialTheme.typography.titleMedium)
                            .copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )

                    if (showTransliteration && word.transliteration.isNotBlank()) {
                        Text(
                            text = word.transliteration,
                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = primaryGloss,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        modifier = Modifier.padding(top = 2.dp)
                    )

                    if (word.grammarNote.isNotBlank()) {
                        Text(
                            text = if (showStressMarks) word.grammarNote else RussianText.stripStress(word.grammarNote),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }

                    if (secondaryBg != null) {
                        Text(
                            text = "БГ: $secondaryBg",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    if (word.bgContrastNote.isNotBlank() && nativeLanguageMode != NativeLanguageMode.ENGLISH) {
                        BgContrastBanner(
                            text = "⚠ ${word.bgContrastNote}",
                            isWarning = true,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark word",
                            tint = if (isBookmarked) RusAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    FilledTonalIconButton(
                        onClick = { onSpeak(word.target) },
                        shape = TileShape,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (isWordPlaying) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            contentColor = if (isWordPlaying) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    ) {
                        Icon(
                            imageVector = if (isWordPlaying) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isWordPlaying) "Stop" else "Hear word"
                        )
                    }
                }
            }

            if (word.example.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    onClick = { onSpeak(word.example) },
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = TileShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = word.example,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (isExamplePlaying) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Hear example",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = { onSpeakSlow(word.target) },
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.SlowMotionVideo,
                            contentDescription = "Hear slowly",
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Slow", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Surface(
                    onClick = onToggleMastered,
                    shape = PillShape,
                    color = if (isMastered) RusColors.success.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (isMastered) RusColors.success else MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isMastered) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                            contentDescription = "Mark known",
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isMastered) "Known" else "Mark known", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Surface(
                    onClick = onOpenDetails,
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Inspect", style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (aspectPartner != null) {
                    Surface(
                        onClick = { onOpenPartner(aspectPartner) },
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(aspectPartner, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (word.rootFamily.isNotBlank()) {
                    Surface(
                        onClick = { onSelectRoot(word.rootFamily) },
                        shape = PillShape,
                        color = RusTealAccent.copy(alpha = 0.14f),
                        contentColor = RusTealAccent
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.AccountTree, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Root: ${word.rootFamily}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun WordInspectorSheet(
    word: WordEntry,
    frequencyRank: Int,
    totalWords: Int,
    allWords: List<WordEntry>,
    wordLookupMap: Map<String, WordEntry>,
    lessons: List<com.rus07.app.data.model.Lesson>,
    dialogues: List<PhraseEntry>,
    stories: List<com.rus07.app.data.model.GradedReading>,
    isBookmarked: Boolean,
    isMastered: Boolean,
    inSrsQueue: Boolean,
    showTransliteration: Boolean,
    showStressMarks: Boolean,
    nativeLanguageMode: NativeLanguageMode,
    playingText: String?,
    onSpeak: (String) -> Unit,
    onSpeakSlow: (String) -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleMastered: () -> Unit,
    onQueueSrs: () -> Unit,
    onInspectOther: (String) -> Unit,
    onFilterByRoot: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val displayRu = RussianText.display(word.target, word.stressed, showStressMarks)
    val primaryGloss = RussianText.primaryTranslation(word.en, word.definitionBg, nativeLanguageMode)
    val secondaryBg = RussianText.secondaryBulgarian(word.definitionBg, nativeLanguageMode)
    val aspectPartner = remember(word.grammarNote) {
        DictionaryMorphology.extractAspectPartner(word.grammarNote)
            ?.let { p -> wordLookupMap[DictionaryMorphology.normalizeSearch(p)] }
    }
    val declensionRows = remember(word) { DictionaryMorphology.nounDeclensionPreview(word) }
    val rootSiblings = remember(word.rootFamily, allWords) {
        if (word.rootFamily.isBlank()) emptyList()
        else allWords.filter { it.rootFamily == word.rootFamily && it.target != word.target }.take(8)
    }
    val contextualSentences = remember(word.target, lessons, dialogues, stories) {
        DictionaryMorphology.findContextualSentences(word, lessons, dialogues, stories, maxResults = 3)
    }
    var queuedJustNow by remember(word.target) { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LevelBadge(text = word.cefr)
                if (word.pos.isNotBlank()) {
                    LevelBadge(
                        text = word.pos,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                if (nativeLanguageMode != NativeLanguageMode.ENGLISH) {
                    CognateStatusBadge(word = word)
                }
                if (frequencyRank > 0) {
                    Text(
                        text = "Rank #$frequencyRank of $totalWords",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = displayRu,
                    style = LangType.russianHero(MaterialTheme.typography.headlineMedium).copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                if (showTransliteration && word.transliteration.isNotBlank()) {
                    Text(
                        text = word.transliteration + if (word.ipa.isNotBlank()) "  ·  /${word.ipa}/" else "",
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = primaryGloss,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.padding(top = 4.dp)
                )
                if (secondaryBg != null) {
                    Text(
                        text = "БГ: $secondaryBg",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (word.grammarNote.isNotBlank()) {
                    Text(
                        text = if (showStressMarks) word.grammarNote else RussianText.stripStress(word.grammarNote),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (word.bgContrastNote.isNotBlank() && nativeLanguageMode != NativeLanguageMode.ENGLISH) {
                    BgContrastBanner(
                        text = "⚠ Лъжлив приятел · ${word.bgContrastNote}",
                        isWarning = true,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onSpeak(word.target) },
                    shape = TileShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (playingText == word.target) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (playingText == word.target) "Stop" else "Listen")
                }
                FilledTonalButton(
                    onClick = { onSpeakSlow(word.target) },
                    shape = TileShape
                ) {
                    Icon(Icons.Filled.SlowMotionVideo, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("0.65×")
                }
                FilledTonalIconButton(onClick = onToggleBookmark, shape = TileShape) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = "Bookmark",
                        tint = if (isBookmarked) RusAmber else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onToggleMastered,
                    shape = TileShape,
                    border = BorderStroke(1.dp, if (isMastered) RusColors.success else MaterialTheme.colorScheme.outline),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isMastered) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = if (isMastered) RusColors.success else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isMastered) "Known ✓" else "Mark Known")
                }
                val alreadyInSrs = queuedJustNow || inSrsQueue
                FilledTonalButton(
                    onClick = {
                        onQueueSrs()
                        queuedJustNow = true
                    },
                    enabled = !alreadyInSrs,
                    shape = TileShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (alreadyInSrs) "In SRS Queue" else "Add to SRS")
                }
            }

            if (aspectPartner != null) {
                Surface(
                    onClick = { onInspectOther(aspectPartner.target) },
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    shape = TileShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "VERB ASPECT PARTNER",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "${RussianText.display(aspectPartner.target, aspectPartner.stressed, showStressMarks)} — ${aspectPartner.en}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = "Open aspect partner")
                    }
                }
            }

            if (declensionRows.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = TileShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "SINGULAR CASE FORMS (QUICK GUIDE)",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        declensionRows.forEachIndexed { idx, (label, form) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(form, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                            }
                            if (idx < declensionRows.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }

            if (word.example.isNotBlank() || contextualSentences.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "IN CONTEXT",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (word.example.isNotBlank()) {
                        Surface(
                            onClick = { onSpeak(word.example) },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = TileShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(word.example, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Hear example", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    contextualSentences.forEach { ctx ->
                        Surface(
                            onClick = { onSpeak(ctx.ru) },
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = TileShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ctx.sourceLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(
                                        text = RussianText.display(ctx.ru, ctx.stressed, showStressMarks),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = RussianText.primaryTranslation(ctx.en, ctx.bg, nativeLanguageMode),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Hear sentence", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            if (word.rootFamily.isNotBlank() && rootSiblings.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ROOT FAMILY · ${word.rootFamily}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = RusTealAccent
                        )
                        Surface(
                            onClick = { onFilterByRoot(word.rootFamily) },
                            shape = PillShape,
                            color = RusTealAccent.copy(alpha = 0.14f),
                            contentColor = RusTealAccent
                        ) {
                            Text(
                                "Filter all",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rootSiblings.forEach { sib ->
                            Surface(
                                onClick = { onInspectOther(sib.target) },
                                shape = TileShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                Text(
                                    text = "${RussianText.display(sib.target, sib.stressed, showStressMarks)} (${sib.cefr})",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            val relatedWords = remember(word.semanticNeighbors, wordLookupMap) {
                word.semanticNeighbors.mapNotNull { t -> wordLookupMap[DictionaryMorphology.normalizeSearch(t)] }
            }
            if (relatedWords.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "RELATED WORDS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        relatedWords.forEach { rel ->
                            Surface(
                                onClick = { onInspectOther(rel.target) },
                                shape = TileShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                Text(
                                    text = "${RussianText.display(rel.target, rel.stressed, showStressMarks)} · ${RussianText.primaryTranslation(rel.en, rel.definitionBg, nativeLanguageMode)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DialogueBubbleCard(
    phrase: PhraseEntry,
    speaker: String,
    isHidden: Boolean,
    showTransliteration: Boolean,
    showStressMarks: Boolean,
    nativeLanguageMode: NativeLanguageMode,
    isPlaying: Boolean,
    isBookmarked: Boolean,
    onTapCard: () -> Unit,
    onSpeakSlow: () -> Unit,
    onToggleBookmark: () -> Unit
) {
    val isSpeakerB = speaker == "B"
    val displayRussian = RussianText.display(phrase.target, phrase.stressed, showStressMarks)
    val primaryGloss = RussianText.primaryTranslation(phrase.en, phrase.bg, nativeLanguageMode)
    val secondaryBg = RussianText.secondaryBulgarian(phrase.bg, nativeLanguageMode)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (isSpeakerB) 24.dp else 0.dp,
                end = if (isSpeakerB) 0.dp else 24.dp
            )
    ) {
        Card(
            shape = TileShape,
            colors = CardDefaults.cardColors(
                containerColor = when {
                    isPlaying -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    isSpeakerB -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.surface
                }
            ),
            border = BorderStroke(
                width = if (isPlaying) 2.dp else 1.dp,
                color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onTapCard)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        LevelBadge(
                            text = if (isSpeakerB) "Speaker B (You)" else "Speaker A",
                            containerColor = if (isSpeakerB) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            contentColor = if (isSpeakerB) {
                                MaterialTheme.colorScheme.onSecondary
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(bottom = 4.dp)
                        )

                        if (isHidden) {
                            Text(
                                text = "Tap to reveal & hear your Russian line",
                                style = MaterialTheme.typography.titleSmall.copy(fontStyle = FontStyle.Italic),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            Text(
                                text = "Cue: $primaryGloss",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        } else {
                            Text(
                                text = displayRussian,
                                style = LangType.russianHero(MaterialTheme.typography.titleMedium)
                                    .copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (showTransliteration && phrase.transliteration.isNotBlank()) {
                                Text(
                                    text = phrase.transliteration,
                                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            Text(
                                text = primaryGloss,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            if (secondaryBg != null) {
                                Text(
                                    text = "БГ: $secondaryBg",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (phrase.bgContrast.isNotBlank() && nativeLanguageMode != NativeLanguageMode.ENGLISH) {
                                BgContrastBanner(
                                    text = phrase.bgContrast,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }
                    }

                    if (!isHidden) {
                        Spacer(Modifier.width(8.dp))
                        FilledTonalIconButton(
                            onClick = onTapCard,
                            shape = TileShape,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (isPlaying) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                contentColor = if (isPlaying) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                }
                            )
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isPlaying) "Stop" else "Hear line"
                            )
                        }
                    }
                }

                if (!isHidden) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onSpeakSlow,
                            shape = PillShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.SlowMotionVideo, contentDescription = "Slow", modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Slow", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        IconButton(onClick = onToggleBookmark, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark",
                                tint = if (isBookmarked) RusAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

package com.rus07.app.ui.screens.alphabet

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.rus07.app.audio.AudioEngine
import com.rus07.app.data.SpeechSpeed
import com.rus07.app.ui.components.AnimatedGifView
import com.rus07.app.ui.components.LevelBadge
import com.rus07.app.ui.components.TileShape
import com.rus07.app.ui.theme.RusAmber
import com.rus07.app.ui.theme.RusErrorLight
import com.rus07.app.ui.theme.RusSuccessLight
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

enum class LetterCategory(val label: String) {
    VOWEL("Vowel"),
    CONSONANT("Consonant"),
    SIGN("Sign")
}

data class RussianLetter(
    val upper: String,
    val lower: String,
    val soundHint: String,
    val ipa: String,
    val category: LetterCategory,
    val exampleRu: String,
    val exampleEn: String,
    val exampleBg: String,
    val falseFriendNote: String = ""
) {
    val isFalseFriend: Boolean get() = falseFriendNote.isNotBlank()
}

val RussianAlphabet: List<RussianLetter> = listOf(
    RussianLetter("А", "а", "a (father)", "a", LetterCategory.VOWEL, "арбу́з", "watermelon", "диня"),
    RussianLetter("Б", "б", "b (book)", "b", LetterCategory.CONSONANT, "брат", "brother", "брат"),
    RussianLetter("В", "в", "v (vine)", "v", LetterCategory.CONSONANT, "вода́", "water", "вода", "Looks like Latin B, sounds like V"),
    RussianLetter("Г", "г", "g (go)", "ɡ", LetterCategory.CONSONANT, "го́род", "city", "град"),
    RussianLetter("Д", "д", "d (day)", "d", LetterCategory.CONSONANT, "дом", "house", "къща"),
    RussianLetter("Е", "е", "ye (yes)", "je", LetterCategory.VOWEL, "еда́", "food", "храна", "Sounds like 'ye' (not plain 'e')"),
    RussianLetter("Ё", "ё", "yo (yonder)", "jo", LetterCategory.VOWEL, "ёлка", "fir tree", "елха"),
    RussianLetter("Ж", "ж", "zh (measure)", "ʐ", LetterCategory.CONSONANT, "жизнь", "life", "живот"),
    RussianLetter("З", "з", "z (zoo)", "z", LetterCategory.CONSONANT, "зима́", "winter", "зима"),
    RussianLetter("И", "и", "ee (meet)", "i", LetterCategory.VOWEL, "и́мя", "name", "име"),
    RussianLetter("Й", "й", "y (boy)", "j", LetterCategory.CONSONANT, "чай", "tea", "чай"),
    RussianLetter("К", "к", "k (key)", "k", LetterCategory.CONSONANT, "ко́фе", "coffee", "кафе"),
    RussianLetter("Л", "л", "l (lamp)", "l", LetterCategory.CONSONANT, "ла́мпа", "lamp", "лампа"),
    RussianLetter("М", "м", "m (mom)", "m", LetterCategory.CONSONANT, "ма́ма", "mom", "мама"),
    RussianLetter("Н", "н", "n (noon)", "n", LetterCategory.CONSONANT, "нос", "nose", "нос", "Looks like Latin H, sounds like N"),
    RussianLetter("О", "о", "o / a", "o", LetterCategory.VOWEL, "окно́", "window", "прозорец"),
    RussianLetter("П", "п", "p (pen)", "p", LetterCategory.CONSONANT, "па́па", "dad", "тате"),
    RussianLetter("Р", "р", "r (rolled)", "r", LetterCategory.CONSONANT, "река́", "river", "река", "Looks like Latin P, sounds like rolled R"),
    RussianLetter("С", "с", "s (sun)", "s", LetterCategory.CONSONANT, "суп", "soup", "супа", "Looks like Latin C, always sounds like S"),
    RussianLetter("Т", "т", "t (top)", "t", LetterCategory.CONSONANT, "три", "three", "три"),
    RussianLetter("У", "у", "oo (moon)", "u", LetterCategory.VOWEL, "у́тро", "morning", "сутрин", "Looks like Latin Y, sounds like 'oo'"),
    RussianLetter("Ф", "ф", "f (film)", "f", LetterCategory.CONSONANT, "фильм", "film", "филм"),
    RussianLetter("Х", "х", "kh (Bach)", "x", LetterCategory.CONSONANT, "хлеб", "bread", "хляб", "Looks like Latin X, sounds like breathy 'kh'"),
    RussianLetter("Ц", "ц", "ts (cats)", "ts", LetterCategory.CONSONANT, "центр", "center", "център"),
    RussianLetter("Ч", "ч", "ch (chair)", "tɕ", LetterCategory.CONSONANT, "час", "hour", "час"),
    RussianLetter("Ш", "ш", "sh (hard)", "ʂ", LetterCategory.CONSONANT, "шко́ла", "school", "училище"),
    RussianLetter("Щ", "щ", "shch (soft)", "ɕː", LetterCategory.CONSONANT, "счёт", "bill", "сметка"),
    RussianLetter("Ъ", "ъ", "hard sign", "—", LetterCategory.SIGN, "объе́кт", "object", "обект"),
    RussianLetter("Ы", "ы", "y (deep i)", "ɨ", LetterCategory.VOWEL, "сыр", "cheese", "сирене"),
    RussianLetter("Ь", "ь", "soft sign", "ʲ", LetterCategory.SIGN, "день", "day", "ден"),
    RussianLetter("Э", "э", "e (met)", "ɛ", LetterCategory.VOWEL, "э́то", "this", "това"),
    RussianLetter("Ю", "ю", "yu (you)", "ju", LetterCategory.VOWEL, "юг", "south", "юг"),
    RussianLetter("Я", "я", "ya (yard)", "ja", LetterCategory.VOWEL, "я́блоко", "apple", "ябълка")
)

private enum class AlphabetFilter(val label: String) {
    ALL("All (33)"),
    FALSE_FRIENDS("False friends (7)"),
    VOWELS("Vowels"),
    CONSONANTS("Consonants"),
    SIGNS("Signs")
}

@HiltViewModel
class AlphabetViewModel @Inject constructor(
    private val audio: AudioEngine
) : ViewModel() {
    val playingText: StateFlow<String?> = audio.playingText

    fun speak(text: String) = audio.playTargetLanguage(text)
    fun speakSlow(text: String) = audio.playTargetLanguage(text, rateOverride = SpeechSpeed.SLOW.rate)
    fun stopAudio() = audio.stop()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlphabetScreen(
    onBack: () -> Unit,
    vm: AlphabetViewModel = hiltViewModel()
) {
    val playingText by vm.playingText.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableStateOf(AlphabetFilter.ALL) }
    var selectedLetter by remember { mutableStateOf(RussianAlphabet.first()) }

    DisposableEffect(Unit) {
        onDispose { vm.stopAudio() }
    }

    val visibleLetters = remember(filter) {
        when (filter) {
            AlphabetFilter.ALL -> RussianAlphabet
            AlphabetFilter.FALSE_FRIENDS -> RussianAlphabet.filter { it.isFalseFriend }
            AlphabetFilter.VOWELS -> RussianAlphabet.filter { it.category == LetterCategory.VOWEL }
            AlphabetFilter.CONSONANTS -> RussianAlphabet.filter { it.category == LetterCategory.CONSONANT }
            AlphabetFilter.SIGNS -> RussianAlphabet.filter { it.category == LetterCategory.SIGN }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cyrillic Alphabet") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Letters (33)") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Sound Drill") }
                )
            }

            if (selectedTab == 0) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(span = { GridItemSpan(3) }) {
                        LetterDetailCard(
                            letter = selectedLetter,
                            isPlaying = playingText == selectedLetter.exampleRu,
                            onSpeakWord = { vm.speak(selectedLetter.exampleRu) },
                            onSpeakSlow = { vm.speakSlow(selectedLetter.exampleRu) }
                        )
                    }

                    item(span = { GridItemSpan(3) }) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AlphabetFilter.entries.size) { idx ->
                                val f = AlphabetFilter.entries[idx]
                                FilterChip(
                                    selected = filter == f,
                                    onClick = { filter = f },
                                    label = { Text(f.label) },
                                    shape = TileShape
                                )
                            }
                        }
                    }

                    items(visibleLetters, key = { it.upper }) { letter ->
                        val isSelected = letter.upper == selectedLetter.upper
                        Surface(
                            onClick = {
                                selectedLetter = letter
                                vm.speak(letter.exampleRu)
                            },
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    letter.isFalseFriend -> RusAmber.copy(alpha = 0.65f)
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            shape = TileShape
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${letter.upper} ${letter.lower}",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (letter.isFalseFriend) {
                                        Spacer(Modifier.width(3.dp))
                                        Icon(
                                            Icons.Filled.WarningAmber,
                                            contentDescription = "False friend",
                                            tint = RusAmber,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${letter.upper} ${letter.lower}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = letter.soundHint.substringBefore(" "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            } else {
                AlphabetSoundDrill(
                    playingText = playingText,
                    onSpeak = vm::speak
                )
            }
        }
    }
}

@Composable
private fun LetterDetailCard(
    letter: RussianLetter,
    isPlaying: Boolean,
    onSpeakWord: () -> Unit,
    onSpeakSlow: () -> Unit
) {
    Card(
        shape = TileShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedGifView(
                    assetPath = "gifs/sound_wave.gif",
                    contentDescription = null,
                    animate = isPlaying,
                    modifier = Modifier
                        .size(54.dp)
                        .padding(end = 12.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${letter.upper} ${letter.lower}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${letter.upper} ${letter.lower}",
                            style = MaterialTheme.typography.headlineSmall.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LevelBadge(text = letter.category.label)
                    }
                    Text(
                        text = "Sound: ${letter.soundHint} · /${letter.ipa}/",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    Text(
                        text = "Example: ${letter.exampleRu} — ${letter.exampleEn} (БГ: ${letter.exampleBg})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            if (letter.isFalseFriend) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = RusAmber.copy(alpha = 0.14f),
                    shape = TileShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = RusAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "False friend: ${letter.falseFriendNote}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onSpeakWord, shape = TileShape, modifier = Modifier.weight(1f)) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Hear ${letter.exampleRu}")
                }
                FilledTonalButton(onClick = onSpeakSlow, shape = TileShape) {
                    Text("Slow")
                }
            }
        }
    }
}

@Composable
private fun AlphabetSoundDrill(
    playingText: String?,
    onSpeak: (String) -> Unit
) {
    val drillPool = remember { RussianAlphabet.filter { it.category != LetterCategory.SIGN } }
    var round by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var currentTarget by remember(round) { mutableStateOf(drillPool.random()) }
    var options by remember(round) {
        val distractors = drillPool.filter { it.upper != currentTarget.upper }.shuffled().take(3)
        mutableStateOf((distractors + currentTarget).shuffled())
    }
    var selectedUpper by remember(round) { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Quick sound match", style = MaterialTheme.typography.titleMedium)
            Text(
                "Score: $score / $round",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Card(
            shape = TileShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedGifView(
                    assetPath = "gifs/sound_wave.gif",
                    contentDescription = null,
                    animate = playingText == currentTarget.exampleRu,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${currentTarget.upper} ${currentTarget.lower}",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Which sound matches this Russian letter?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = { onSpeak(currentTarget.exampleRu) },
                    shape = TileShape
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Hear example word")
                }
            }
        }

        options.forEach { opt ->
            val isCorrect = opt.upper == currentTarget.upper
            val isPicked = opt.upper == selectedUpper
            val (bg, fg) = when {
                selectedUpper == null -> MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.onSurface
                isCorrect -> RusSuccessLight to Color.White
                isPicked -> RusErrorLight to Color.White
                else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(
                onClick = {
                    if (selectedUpper == null) {
                        selectedUpper = opt.upper
                        if (isCorrect) score++
                        onSpeak(currentTarget.exampleRu)
                    }
                },
                color = bg,
                contentColor = fg,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = TileShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${opt.soundHint}   /${opt.ipa}/",
                            style = MaterialTheme.typography.titleSmall
                        )
                        if (selectedUpper != null && isCorrect) {
                            Text(
                                text = "Example: ${opt.exampleRu} (${opt.exampleEn})",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    if (selectedUpper != null && isCorrect) {
                        Icon(Icons.Filled.Check, contentDescription = "Correct")
                    } else if (selectedUpper != null && isPicked && !isCorrect) {
                        Icon(Icons.Filled.Close, contentDescription = "Wrong")
                    }
                }
            }
        }

        if (selectedUpper != null) {
            Button(
                onClick = { round++ },
                shape = TileShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Next letter")
            }
        }
    }
}

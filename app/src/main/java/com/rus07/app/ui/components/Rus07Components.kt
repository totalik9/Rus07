package com.rus07.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.rus07.app.audio.TtsStatus
import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.model.Phrase
import com.rus07.app.data.model.WordEntry
import com.rus07.app.ui.theme.RusAmber
import com.rus07.app.ui.theme.RusColors
import com.rus07.app.ui.theme.RusTealAccent
import com.rus07.app.ui.util.LangType
import com.rus07.app.ui.util.RussianText
import com.rus07.app.ui.util.WordLookupHelper
import kotlin.math.roundToInt

val TileShape = RoundedCornerShape(3.dp)
val PillShape = RoundedCornerShape(4.dp)

@Composable
fun BgContrastBanner(
    text: String,
    modifier: Modifier = Modifier,
    isWarning: Boolean = text.startsWith("⚠")
) {
    if (text.isBlank()) return
    val accent = if (isWarning) RusColors.error else MaterialTheme.colorScheme.secondary
    Surface(
        color = accent.copy(alpha = if (isWarning) 0.11f else 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        shape = PillShape,
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = if (isWarning) RusColors.error else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun CognateStatusBadge(
    word: WordEntry,
    modifier: Modifier = Modifier
) {
    when {
        word.isFalseFriend -> LevelBadge(
            text = "⚠ False Friend",
            containerColor = RusColors.error.copy(alpha = 0.14f),
            contentColor = RusColors.error,
            modifier = modifier
        )
        word.isCognate -> LevelBadge(
            text = "Близка дума",
            containerColor = RusTealAccent.copy(alpha = 0.14f),
            contentColor = RusTealAccent,
            modifier = modifier
        )
    }
}

@Composable
fun PhraseStudyCard(
    phrase: Phrase,
    isPlaying: Boolean,
    isMastered: Boolean,
    isBookmarked: Boolean,
    showTransliteration: Boolean,
    onPlay: () -> Unit,
    onPlaySlow: () -> Unit,
    onToggleMastered: () -> Unit,
    onToggleBookmark: () -> Unit,
    modifier: Modifier = Modifier,
    levelTag: String? = null,
    showStressMarks: Boolean = true,
    nativeLanguageMode: NativeLanguageMode = NativeLanguageMode.BOTH,
    onSpeakPractice: (() -> Unit)? = null,
    onLookupWords: (() -> Unit)? = null
) {
    val containerColor by animateColorAsState(
        targetValue = if (isPlaying) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "phraseCardBg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isPlaying -> MaterialTheme.colorScheme.primary
            isMastered -> RusColors.success.copy(alpha = 0.5f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        label = "phraseCardBorder"
    )

    val displayRussian = RussianText.display(phrase.target, phrase.stressed, showStressMarks)
    val primaryGloss = RussianText.primaryTranslation(phrase.en, phrase.bg, nativeLanguageMode)
    val secondaryBg = RussianText.secondaryBulgarian(phrase.bg, nativeLanguageMode)

    Card(
        shape = TileShape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (isPlaying) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                if (phrase.gif.isNotBlank()) {
                    AnimatedGifView(
                        assetPath = phrase.gif,
                        contentDescription = phrase.en,
                        animate = isPlaying,
                        modifier = Modifier
                            .size(46.dp)
                            .padding(end = 10.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    if (levelTag != null || phrase.register.isNotBlank()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            if (levelTag != null) {
                                LevelBadge(text = levelTag)
                            }
                            if (phrase.register.isNotBlank() && phrase.register != "Neutral") {
                                LevelBadge(
                                    text = phrase.register,
                                    containerColor = RusAmber.copy(alpha = 0.16f),
                                    contentColor = RusAmber
                                )
                            }
                        }
                    }
                    Text(
                        text = displayRussian,
                        style = LangType.russianHero(MaterialTheme.typography.titleMedium)
                            .copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (showTransliteration && phrase.transliteration.isNotBlank()) {
                        Text(
                            text = phrase.transliteration,
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    Text(
                        text = primaryGloss,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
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
                    if (phrase.bgContrast.isNotBlank() && nativeLanguageMode != NativeLanguageMode.ENGLISH) {
                        BgContrastBanner(
                            text = phrase.bgContrast,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                FilledTonalIconButton(
                    onClick = onPlay,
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
                        contentDescription = if (isPlaying) "Stop speaking" else "Hear Russian"
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onPlaySlow,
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
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Slow", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    if (onSpeakPractice != null) {
                        Surface(
                            onClick = onSpeakPractice,
                            shape = PillShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Mic,
                                    contentDescription = "Practice speaking",
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text("Speak", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    if (onLookupWords != null) {
                        Surface(
                            onClick = onLookupWords,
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
                                    contentDescription = "Word lookup",
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text("Words", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = onToggleMastered,
                        shape = PillShape,
                        color = if (isMastered) {
                            RusColors.success.copy(alpha = 0.14f)
                        } else {
                            Color.Transparent
                        },
                        contentColor = if (isMastered) {
                            RusColors.success
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isMastered) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                contentDescription = if (isMastered) "Mastered" else "Mark as learned",
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isMastered) "Learned" else "Learn",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    Spacer(Modifier.width(4.dp))

                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark phrase",
                            tint = if (isBookmarked) RusAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CompactSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyMedium) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                }
            }
        },
        singleLine = true,
        shape = TileShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun LevelBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = TileShape,
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun TtsWarningBanner(
    status: TtsStatus,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = status == TtsStatus.MISSING_RUSSIAN_VOICE || status == TtsStatus.UNAVAILABLE,
        modifier = modifier
    ) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            shape = TileShape,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (status == TtsStatus.MISSING_RUSSIAN_VOICE) {
                            "Russian voice pack not installed"
                        } else {
                            "System speech engine unavailable"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = "Install a Russian (ru-RU) voice in Android Text-to-Speech settings to hear pronunciation.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                TextButton(onClick = onOpenSettings) {
                    Text("Settings")
                }
            }
        }
    }
}

@Composable
fun EmptyStateView(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            FilledTonalButton(onClick = onAction, shape = TileShape) {
                Text(actionLabel)
            }
        }
    }
}

/**
 * Tap-a-word dictionary lookup sheet: breaks a Russian phrase into Cyrillic tokens
 * and shows matching entries from the bundled 349-word dictionary with IPA & audio.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WordLookupSheet(
    phrase: Phrase,
    dictionary: List<WordEntry>,
    showStressMarks: Boolean,
    nativeLanguageMode: NativeLanguageMode,
    playingText: String?,
    onSpeak: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = remember(phrase.target) { RussianText.extractCyrillicWords(phrase.target) }
    var selectedToken by remember(phrase.target) { mutableStateOf(tokens.firstOrNull().orEmpty()) }
    val matches = remember(selectedToken, dictionary) {
        WordLookupHelper.lookup(selectedToken, dictionary)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Tap a word to inspect",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = RussianText.display(phrase.target, phrase.stressed, showStressMarks),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 2.dp)
            )
            if (phrase.bgContrast.isNotBlank() && nativeLanguageMode != NativeLanguageMode.ENGLISH) {
                BgContrastBanner(
                    text = phrase.bgContrast,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tokens.forEach { token ->
                    FilterChip(
                        selected = token == selectedToken,
                        onClick = {
                            selectedToken = token
                            onSpeak(token)
                        },
                        label = { Text(token) },
                        shape = TileShape
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(12.dp))

            if (matches.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = TileShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedToken,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Not listed separately in the 3,000-word dictionary — tap the speaker to hear it.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onSpeak(selectedToken) }) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Hear word")
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    matches.forEach { entry ->
                        Surface(
                            onClick = { onSpeak(entry.target) },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = TileShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = RussianText.display(entry.target, entry.stressed, showStressMarks),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (entry.pos.isNotBlank()) {
                                            LevelBadge(text = entry.pos)
                                        }
                                        if (nativeLanguageMode != NativeLanguageMode.ENGLISH) {
                                            CognateStatusBadge(word = entry)
                                        }
                                        if (entry.ipa.isNotBlank()) {
                                            Text(
                                                text = "/${entry.ipa}/",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = RussianText.primaryTranslation(entry.en, entry.definitionBg, nativeLanguageMode),
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                    RussianText.secondaryBulgarian(entry.definitionBg, nativeLanguageMode)?.let { bg ->
                                        Text(
                                            text = "БГ: $bg",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (entry.bgContrastNote.isNotBlank() && nativeLanguageMode != NativeLanguageMode.ENGLISH) {
                                        BgContrastBanner(
                                            text = "⚠ ${entry.bgContrastNote}",
                                            isWarning = true,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    }
                                    if (entry.example.isNotBlank()) {
                                        Text(
                                            text = entry.example,
                                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    }
                                }
                                IconButton(onClick = { onSpeak(entry.target) }) {
                                    Icon(
                                        imageVector = if (playingText == entry.target) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Hear word",
                                        tint = MaterialTheme.colorScheme.primary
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

/**
 * Interactive active-recall flashcard deck with:
 * - Animated GIF visual cues (when bundled for the phrase)
 * - Front-side reversal toggle (RU -> Meaning or Meaning -> RU)
 * - Smooth 3D flip animation + horizontal swipe gestures (right = Got it, left = Retry)
 * - Automatic re-queuing of "Still learning" cards until mastered
 * - SRS review callback and optional speaking practice button
 */
@Composable
fun FlashcardDeck(
    phrases: List<Phrase>,
    showTransliteration: Boolean,
    playingText: String?,
    onPlay: (String) -> Unit,
    onPlaySlow: (String) -> Unit,
    onMarkMastered: (String) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    showStressMarks: Boolean = true,
    nativeLanguageMode: NativeLanguageMode = NativeLanguageMode.BOTH,
    onReviewResult: ((target: String, remembered: Boolean) -> Unit)? = null,
    onSpeakPractice: ((Phrase) -> Unit)? = null,
    fallbackGif: String = "",
    primaryNextLabel: String? = null,
    onPrimaryNext: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    exitLabel: String = "Back"
) {
    if (phrases.isEmpty()) {
        EmptyStateView(
            title = "No cards to practice",
            subtitle = "Choose a lesson or clear your filters to start flashcards.",
            actionLabel = "Back to list",
            onAction = onExit,
            modifier = modifier.fillMaxSize()
        )
        return
    }

    var queue by remember(phrases) { mutableStateOf(phrases) }
    var revealed by remember(phrases) { mutableStateOf(false) }
    var reverseMode by remember(phrases) { mutableStateOf(false) }
    var masteredThisSession by remember(phrases) { mutableIntStateOf(0) }
    var requeuedCount by remember(phrases) { mutableIntStateOf(0) }
    var dragOffsetX by remember(phrases) { mutableFloatStateOf(0f) }

    val totalOriginal = phrases.size

    if (queue.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = TileShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Session complete!", style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "$masteredThisSession / $totalOriginal mastered",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (requeuedCount > 0) {
                            "You re-drilled $requeuedCount tricky card${if (requeuedCount == 1) "" else "s"} and updated your spaced-repetition schedule."
                        } else {
                            "Perfect recall! Your spaced-repetition schedule has been updated."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            if (primaryNextLabel != null && onPrimaryNext != null) {
                Button(
                    onClick = onPrimaryNext,
                    shape = TileShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(primaryNextLabel)
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                FilledTonalButton(
                    onClick = onSecondaryAction,
                    shape = TileShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Text(secondaryActionLabel)
                }
                Spacer(Modifier.height(10.dp))
            }
            if (primaryNextLabel != null && onPrimaryNext != null) {
                OutlinedButton(
                    onClick = {
                        queue = phrases.shuffled()
                        revealed = false
                        masteredThisSession = 0
                        requeuedCount = 0
                        dragOffsetX = 0f
                    },
                    shape = TileShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Shuffle & practice again")
                }
            } else {
                Button(
                    onClick = {
                        queue = phrases.shuffled()
                        revealed = false
                        masteredThisSession = 0
                        requeuedCount = 0
                        dragOffsetX = 0f
                    },
                    shape = TileShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Shuffle & practice again")
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onExit,
                shape = TileShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(exitLabel)
            }
        }
        return
    }

    val current = queue.first()
    val displayRussian = RussianText.display(current.target, current.stressed, showStressMarks)
    val primaryGloss = RussianText.primaryTranslation(current.en, current.bg, nativeLanguageMode)
    val secondaryBg = RussianText.secondaryBulgarian(current.bg, nativeLanguageMode)
    val cardGif = current.gif.ifBlank { fallbackGif }
    val progress = masteredThisSession.toFloat() / totalOriginal.toFloat()

    fun markGotIt() {
        if (onReviewResult != null) {
            onReviewResult(current.target, true)
        } else {
            onMarkMastered(current.target)
        }
        masteredThisSession++
        revealed = false
        dragOffsetX = 0f
        queue = queue.drop(1)
    }

    fun markStillLearning() {
        onReviewResult?.invoke(current.target, false)
        requeuedCount++
        revealed = false
        dragOffsetX = 0f
        // Re-queue to the back of the session so missed cards are drilled again
        val rest = queue.drop(1)
        queue = rest + current
    }

    val flipRotation by animateFloatAsState(
        targetValue = if (revealed) 180f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "flashcardFlip"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${queue.size} left · $masteredThisSession/$totalOriginal done",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    onClick = {
                        reverseMode = !reverseMode
                        revealed = false
                    },
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (reverseMode) "Meaning → RU" else "RU → Meaning",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(TileShape),
                strokeCap = StrokeCap.Butt
            )
        }

        val swipeBorderColor = when {
            dragOffsetX > 80f -> RusColors.success
            dragOffsetX < -80f -> RusColors.error
            playingText == current.target -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outlineVariant
        }

        Card(
            onClick = { revealed = !revealed },
            shape = TileShape,
            border = BorderStroke(
                width = if (playingText == current.target || kotlin.math.abs(dragOffsetX) > 80f) 2.dp else 1.dp,
                color = swipeBorderColor
            ),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 16.dp)
                .offset { IntOffset(dragOffsetX.roundToInt(), 0) }
                .graphicsLayer {
                    rotationY = flipRotation
                    cameraDistance = 12f * density
                }
                .pointerInput(current.target, revealed) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                dragOffsetX > 140f -> markGotIt()
                                dragOffsetX < -140f -> markStillLearning()
                                else -> dragOffsetX = 0f
                            }
                        },
                        onDragCancel = { dragOffsetX = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            dragOffsetX = (dragOffsetX + dragAmount).coerceIn(-240f, 240f)
                        }
                    )
                }
        ) {
            // Un-mirror content past 90 degrees so back face reads naturally
            val showingBack = flipRotation > 90f
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (showingBack) rotationY = 180f
                    }
                    .padding(22.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (cardGif.isNotBlank()) {
                        AnimatedGifView(
                            assetPath = cardGif,
                            contentDescription = current.en,
                            animate = true,
                            modifier = Modifier.size(72.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                    }

                    if (!reverseMode) {
                        // Front: Russian; Back: Russian + Transliteration + Meaning
                        Text(
                            text = displayRussian,
                            style = LangType.russianHero(MaterialTheme.typography.headlineSmall)
                                .copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(14.dp))
                        FlashcardAudioRow(
                            isPlaying = playingText == current.target,
                            onPlay = { onPlay(current.target) },
                            onPlaySlow = { onPlaySlow(current.target) },
                            onSpeakPractice = onSpeakPractice?.let { cb -> { cb(current) } }
                        )

                        Spacer(Modifier.height(20.dp))
                        if (showingBack) {
                            if (showTransliteration && current.transliteration.isNotBlank()) {
                                Text(
                                    text = current.transliteration,
                                    style = MaterialTheme.typography.titleMedium.copy(fontStyle = FontStyle.Italic),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                shape = TileShape
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = primaryGloss,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        textAlign = TextAlign.Center
                                    )
                                    if (secondaryBg != null) {
                                        Text(
                                            text = secondaryBg,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }
                            }
                            if (current.bgContrast.isNotBlank() && nativeLanguageMode != NativeLanguageMode.ENGLISH) {
                                Spacer(Modifier.height(10.dp))
                                BgContrastBanner(text = current.bgContrast)
                            }
                        } else {
                            TapHintRow("Tap to flip · Swipe right = Got it")
                        }
                    } else {
                        // Reverse mode: Front = Meaning; Back = Russian + Audio
                        Text(
                            text = primaryGloss,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        if (secondaryBg != null) {
                            Text(
                                text = secondaryBg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }

                        Spacer(Modifier.height(20.dp))
                        if (showingBack) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                shape = TileShape
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = displayRussian,
                                        style = LangType.russianHero(MaterialTheme.typography.headlineSmall)
                                            .copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                        textAlign = TextAlign.Center
                                    )
                                    if (showTransliteration && current.transliteration.isNotBlank()) {
                                        Text(
                                            text = current.transliteration,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            FlashcardAudioRow(
                                isPlaying = playingText == current.target,
                                onPlay = { onPlay(current.target) },
                                onPlaySlow = { onPlaySlow(current.target) },
                                onSpeakPractice = onSpeakPractice?.let { cb -> { cb(current) } }
                            )
                            if (current.bgContrast.isNotBlank() && nativeLanguageMode != NativeLanguageMode.ENGLISH) {
                                Spacer(Modifier.height(10.dp))
                                BgContrastBanner(text = current.bgContrast)
                            }
                        } else {
                            TapHintRow("Recall in Russian · Tap to flip")
                        }
                    }
                }
            }
        }

        if (revealed) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { markStillLearning() },
                    shape = TileShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Again (re-queue)")
                }
                Button(
                    onClick = { markGotIt() },
                    shape = TileShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RusColors.success,
                        contentColor = RusColors.onSuccess
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Got it!")
                }
            }
        } else {
            Button(
                onClick = { revealed = true },
                shape = TileShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Show answer")
            }
        }
    }
}

@Composable
private fun FlashcardAudioRow(
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onPlaySlow: () -> Unit,
    onSpeakPractice: (() -> Unit)?
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = onPlay, shape = TileShape) {
            Icon(
                if (isPlaying) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(if (isPlaying) "Stop" else "Listen")
        }
        OutlinedButton(onClick = onPlaySlow, shape = TileShape) {
            Icon(Icons.Filled.SlowMotionVideo, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Slow")
        }
        if (onSpeakPractice != null) {
            OutlinedButton(onClick = onSpeakPractice, shape = TileShape) {
                Icon(Icons.Filled.Mic, contentDescription = "Practice speaking", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun TapHintRow(label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Filled.TouchApp,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

package com.rus07.app.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Abc
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.rus07.app.data.CrossroadProgression
import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.NextLessonStep
import com.rus07.app.data.model.CefrLevel
import com.rus07.app.data.model.Phrase
import com.rus07.app.ui.components.AnimatedGifView
import com.rus07.app.ui.components.LevelBadge
import com.rus07.app.ui.components.TileShape
import com.rus07.app.ui.components.TtsWarningBanner
import com.rus07.app.ui.theme.RusAmber
import com.rus07.app.ui.theme.RusColors
import com.rus07.app.ui.theme.RusRoyalGold
import com.rus07.app.ui.theme.RusTealAccent
import com.rus07.app.ui.theme.RusViolet
import com.rus07.app.ui.util.LangType
import com.rus07.app.ui.util.RussianText

@Composable
fun HomeScreen(
    onLevelClick: (String) -> Unit,
    onLessonClick: (String) -> Unit,
    onPracticeClick: () -> Unit,
    onExpansionClick: () -> Unit,
    onQuizClick: () -> Unit,
    onGrammarClick: () -> Unit,
    onAlphabetClick: () -> Unit,
    onReviewClick: () -> Unit,
    onCaseLabClick: () -> Unit,
    onReaderClick: () -> Unit,
    onExamClick: () -> Unit,
    onCrossroadsClick: (crossroadId: String?, targetLevel: String?) -> Unit,
    vm: HomeViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        item(span = { GridItemSpan(2) }) {
            HeaderTile(
                mastered = state.masteredCount,
                total = state.phraseCount,
                streakDays = state.streakDays,
                todayReviews = state.todayReviews,
                dailyGoal = state.dailyGoal
            )
        }

        item(span = { GridItemSpan(2) }) {
            TtsWarningBanner(
                status = state.ttsStatus,
                onOpenSettings = { vm.openTtsSettings(context) }
            )
        }

        state.nextStep?.let { step ->
            item(span = { GridItemSpan(2) }) {
                NextLessonHeroTile(
                    step = step,
                    onOpenLesson = onLessonClick,
                    onOpenCrossroad = { id -> onCrossroadsClick(id, null) }
                )
            }
        }

        item(span = { GridItemSpan(2) }) {
            val reviewTitle = if (state.dueReviewCount > 0) {
                "Due for spaced review (${state.dueReviewCount})"
            } else {
                "Daily warm-up review"
            }
            val reviewSub = if (state.dueReviewCount > 0) {
                "Strengthen memory right before you forget"
            } else {
                "Drill 10 fresh phrases to build your review queue"
            }
            ActionTile(
                icon = Icons.Filled.AutoAwesome,
                title = reviewTitle,
                subtitle = reviewSub,
                containerColor = if (state.dueReviewCount > 0) RusAmber else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (state.dueReviewCount > 0) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                onClick = onReviewClick
            )
        }

        if (state.nextStep !is NextLessonStep.TakeCrossroad) {
            item(span = { GridItemSpan(2) }) {
                val nextId = state.nextCrossroadId
                val nextLabel = nextId?.let { CrossroadProgression.shortLabel(it) }
                ActionTile(
                    icon = Icons.AutoMirrored.Filled.AltRoute,
                    title = if (nextLabel != null) {
                        "Next pit stop: $nextLabel Crossroad"
                    } else {
                        "All 5 Crossroads passed · C1 Summit"
                    },
                    subtitle = if (nextLabel != null) {
                        "${state.passedCrossroads.size}/5 passed · Pass essential words & sentences to unlock the next level (or test up fast)"
                    } else {
                        "Every mandatory CEFR gate unlocked · Review or retake any Crossroad"
                    },
                    containerColor = if (nextLabel != null) RusAmber else MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = if (nextLabel != null) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = { onCrossroadsClick(null, null) }
                )
            }
        }

        item(span = { GridItemSpan(2) }) {
            Text(
                text = "CEFR pathway (A1 → C1)",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 6.dp, start = 2.dp)
            )
        }

        items(
            items = state.levels,
            key = { it.level.code },
            span = { info ->
                if (info.level == CefrLevel.C1) GridItemSpan(2) else GridItemSpan(1)
            }
        ) { info ->
            LevelTile(
                info = info,
                passedExamPercent = state.passedExams[info.level.code],
                nextCrossroadLabel = state.nextCrossroadId?.let { CrossroadProgression.shortLabel(it) },
                onClick = {
                    if (info.isUnlocked) {
                        onLevelClick(info.level.code)
                    } else {
                        onCrossroadsClick(null, info.level.code)
                    }
                }
            )
        }

        state.dailyPhrase?.let { phrase ->
            item(span = { GridItemSpan(2) }) {
                DailyPhraseTile(
                    phrase = phrase,
                    showTransliteration = state.showTransliteration,
                    showStressMarks = state.showStressMarks,
                    nativeLanguageMode = state.nativeLanguageMode,
                    isPlaying = state.playingText == phrase.target,
                    onSpeak = { vm.speak(phrase.target) }
                )
            }
        }

        item(span = { GridItemSpan(2) }) {
            Text(
                text = "Study & practice",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 6.dp, start = 2.dp)
            )
        }

        item(span = { GridItemSpan(2) }) {
            ActionTile(
                icon = Icons.Filled.EmojiEvents,
                title = "CEFR mastery exams (A1–C1)",
                subtitle = "${state.passedExams.size}/5 levels passed · 16-question ТРКИ mock exams (Vocab, Listening, Grammar, Reading)",
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                onClick = onExamClick
            )
        }

        item(span = { GridItemSpan(2) }) {
            ActionTile(
                icon = Icons.Filled.AutoStories,
                title = "Graded reading & listening (A1–C1)",
                subtitle = "${state.readStoryCount}/${state.storyCount} stories read · Immersion mode, audio & comprehension checks",
                containerColor = RusViolet,
                contentColor = Color.White,
                onClick = onReaderClick
            )
        }

        item(span = { GridItemSpan(2) }) {
            ActionTile(
                icon = Icons.Filled.Construction,
                title = "Case & verb conjugation lab",
                subtitle = "6-case noun tables, aspect pairs & interactive A2–C1 grammar drill",
                containerColor = RusRoyalGold,
                contentColor = Color.White,
                onClick = onCaseLabClick
            )
        }

        item(span = { GridItemSpan(2) }) {
            ActionTile(
                icon = Icons.Filled.Abc,
                title = "Cyrillic alphabet & sounds",
                subtitle = "33 letters, false-friend alerts, cursive preview & sound drill",
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                onClick = onAlphabetClick
            )
        }

        item(span = { GridItemSpan(2) }) {
            ActionTile(
                icon = Icons.Filled.Style,
                title = "Quick practice & flashcards",
                subtitle = if (state.phraseCount > 0) {
                    "Search, filter, flip & swipe all ${state.phraseCount} core phrases"
                } else {
                    "Review all common words and phrases"
                },
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
                onClick = onPracticeClick
            )
        }

        item(span = { GridItemSpan(2) }) {
            ActionTile(
                icon = Icons.AutoMirrored.Filled.LibraryBooks,
                title = "Dictionary & roleplay dialogues",
                subtitle = "${state.wordCount} annotated words · ${state.dialogueCount} conversation lines",
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                onClick = onExpansionClick
            )
        }

        item(span = { GridItemSpan(2) }) {
            val quizSubtitle = if (state.quizSessions > 0) {
                "Best score ${state.bestQuizPercent}% · Reading, Listening, Word Builder & Typing"
            } else {
                "Multiple-choice, listening, word-tile builder & typing quizzes"
            }
            ActionTile(
                icon = Icons.Filled.Quiz,
                title = "Test yourself",
                subtitle = quizSubtitle,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                onClick = onQuizClick
            )
        }

        item(span = { GridItemSpan(2) }) {
            val grammarTitle = if (state.nativeLanguageMode == NativeLanguageMode.ENGLISH) {
                "Russian Grammar"
            } else {
                "Граматика · Grammar"
            }
            val grammarSubtitle = if (state.nativeLanguageMode == NativeLanguageMode.ENGLISH) {
                "Cases, verbs, aspect & gender · ${state.readGrammarCount}/${state.grammarCount} read"
            } else {
                "Падежи, глаголи, форми · ${state.readGrammarCount}/${state.grammarCount} прочетени"
            }
            ActionTile(
                icon = Icons.AutoMirrored.Filled.MenuBook,
                title = grammarTitle,
                subtitle = grammarSubtitle,
                containerColor = RusTealAccent,
                contentColor = Color.White,
                onClick = onGrammarClick
            )
        }

        item(span = { GridItemSpan(2) }) {
            StatsTile(
                masteredCount = state.masteredCount,
                phraseCount = state.phraseCount,
                bookmarkCount = state.bookmarkCount,
                quizSessions = state.quizSessions
            )
        }
    }
}

@Composable
private fun HeaderTile(
    mastered: Int,
    total: Int,
    streakDays: Int,
    todayReviews: Int,
    dailyGoal: Int
) {
    val progress = if (total > 0) mastered.toFloat() / total.toFloat() else 0f
    val goalProgress = (todayReviews.toFloat() / dailyGoal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val goalMet = todayReviews >= dailyGoal

    Surface(
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = TileShape,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Rus07",
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Text(
                        text = "Learn useful Russian, one tile at a time.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                    )
                }

                if (streakDays > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f),
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = TileShape
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.LocalFireDepartment,
                                contentDescription = "Study streak",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${streakDays}d",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (goalMet) "Daily goal reached!" else "Today's goal",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                )
                Text(
                    text = "$todayReviews / $dailyGoal reviews",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            Spacer(Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { goalProgress },
                color = if (goalMet) Color(0xFFA5F3BC) else MaterialTheme.colorScheme.onPrimary,
                trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f),
                strokeCap = StrokeCap.Butt,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(TileShape)
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Core mastery",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                )
                Text(
                    text = "$mastered / $total phrases",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            Spacer(Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = MaterialTheme.colorScheme.onPrimary,
                trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f),
                strokeCap = StrokeCap.Butt,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(TileShape)
            )
        }
    }
}

@Composable
private fun NextLessonHeroTile(
    step: NextLessonStep,
    onOpenLesson: (String) -> Unit,
    onOpenCrossroad: (String) -> Unit
) {
    when (step) {
        is NextLessonStep.NextLesson -> {
            val lesson = step.lesson
            val total = step.totalPhrases
            val progress = if (total > 0) step.masteredCount.toFloat() / total.toFloat() else 0f
            val eyebrow = if (step.isInProgress) {
                "CONTINUE LESSON · ${lesson.cefr.code} (${step.indexInLevel} OF ${step.totalInLevel})"
            } else {
                "NEXT LESSON · ${lesson.cefr.code} (${step.indexInLevel} OF ${step.totalInLevel})"
            }
            val buttonLabel = if (step.isInProgress) "Continue lesson" else "Start next lesson"

            Surface(
                onClick = { onOpenLesson(lesson.id) },
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                shape = TileShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (lesson.gif.isNotBlank()) {
                            AnimatedGifView(
                                assetPath = lesson.gif,
                                contentDescription = lesson.title,
                                animate = true,
                                modifier = Modifier.size(50.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = eyebrow,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                LevelBadge(
                                    text = lesson.cefr.code,
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            Text(
                                text = lesson.title,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                            Text(
                                text = "${step.masteredCount} of $total phrases learned",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }

                    if (step.isInProgress) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f),
                            strokeCap = StrokeCap.Butt,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(TileShape)
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onOpenLesson(lesson.id) },
                        shape = TileShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(buttonLabel, style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        is NextLessonStep.TakeCrossroad -> {
            val label = CrossroadProgression.shortLabel(step.crossroadId)
            val unlockCopy = if (step.unlocksLevel != null) {
                "Pass 12 essentials (80%+) to unlock ${step.unlocksLevel.code} lessons"
            } else {
                "Pass the final C1 Summit to earn your Mastery Seal"
            }
            Surface(
                onClick = { onOpenCrossroad(step.crossroadId) },
                color = RusAmber.copy(alpha = 0.14f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.5.dp, RusAmber),
                shape = TileShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Flag,
                            contentDescription = null,
                            tint = RusAmber,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "ALL ${step.fromLevel.code} LESSONS COMPLETE · NEXT STEP",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = RusAmber
                        )
                    }
                    Text(
                        text = "Take $label Crossroad",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Text(
                        text = unlockCopy,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onOpenCrossroad(step.crossroadId) },
                        shape = TileShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RusAmber,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Text(
                            text = if (step.unlocksLevel != null) {
                                "Unlock ${step.unlocksLevel.code} lessons"
                            } else {
                                "Start C1 Summit"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        NextLessonStep.CourseComplete -> {
            Surface(
                color = RusColors.success.copy(alpha = 0.14f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.5.dp, RusColors.success),
                shape = TileShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = RusColors.success,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ALL A1–C1 LESSONS MASTERED",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = RusColors.success
                        )
                        Text(
                            text = "Keep your Russian sharp with spaced review & mastery exams.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelTile(
    info: LevelInfo,
    passedExamPercent: Int? = null,
    nextCrossroadLabel: String? = null,
    onClick: () -> Unit
) {
    val unlocked = info.isUnlocked
    val tileColor = if (!unlocked) {
        MaterialTheme.colorScheme.surfaceVariant
    } else when (info.level) {
        CefrLevel.A1 -> MaterialTheme.colorScheme.primaryContainer
        CefrLevel.A2 -> MaterialTheme.colorScheme.secondary
        CefrLevel.B1 -> RusTealAccent
        CefrLevel.B2 -> RusViolet
        CefrLevel.C1 -> RusRoyalGold
    }
    val textColor = if (!unlocked) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else when (info.level) {
        CefrLevel.A1 -> MaterialTheme.colorScheme.onPrimaryContainer
        CefrLevel.A2 -> MaterialTheme.colorScheme.onSecondary
        CefrLevel.B1, CefrLevel.B2, CefrLevel.C1 -> Color.White
    }
    val levelIcon = if (!unlocked) {
        Icons.Filled.Lock
    } else when (info.level) {
        CefrLevel.A1 -> Icons.Filled.School
        CefrLevel.A2 -> Icons.Filled.Book
        CefrLevel.B1 -> Icons.Filled.Psychology
        CefrLevel.B2 -> Icons.Filled.WorkspacePremium
        CefrLevel.C1 -> Icons.Filled.EmojiEvents
    }
    val progress = if (info.phraseCount > 0) {
        info.masteredCount.toFloat() / info.phraseCount.toFloat()
    } else 0f

    Surface(
        onClick = onClick,
        color = tileColor,
        contentColor = textColor,
        border = if (!unlocked) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        shape = TileShape,
        modifier = Modifier
            .fillMaxWidth()
            .height(if (info.level == CefrLevel.C1) 126.dp else 156.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = levelIcon,
                        contentDescription = if (unlocked) null else "Locked level",
                        modifier = Modifier.size(26.dp)
                    )
                    Column {
                        Text(
                            text = info.level.code,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = info.level.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = textColor.copy(alpha = 0.9f)
                        )
                    }
                }
                if (unlocked && passedExamPercent != null) {
                    Surface(
                        color = textColor.copy(alpha = 0.2f),
                        contentColor = textColor,
                        shape = TileShape
                    ) {
                        Text(
                            text = "✓ $passedExamPercent%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                } else if (!unlocked) {
                    Surface(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f),
                        contentColor = textColor,
                        shape = TileShape
                    ) {
                        Text(
                            text = "LOCKED",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = if (unlocked) {
                    "${info.lessonCount} topics · ${info.masteredCount}/${info.phraseCount}"
                } else {
                    "Pass ${nextCrossroadLabel ?: "Crossroad"} to unlock"
                },
                style = MaterialTheme.typography.labelSmall
            )
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { if (unlocked) progress else 0f },
                color = textColor,
                trackColor = textColor.copy(alpha = 0.25f),
                strokeCap = StrokeCap.Butt,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(TileShape)
            )
        }
    }
}

@Composable
private fun DailyPhraseTile(
    phrase: Phrase,
    showTransliteration: Boolean,
    showStressMarks: Boolean,
    nativeLanguageMode: NativeLanguageMode,
    isPlaying: Boolean,
    onSpeak: () -> Unit
) {
    val displayRussian = RussianText.display(phrase.target, phrase.stressed, showStressMarks)
    val primaryGloss = RussianText.primaryTranslation(phrase.en, phrase.bg, nativeLanguageMode)
    val secondaryBg = RussianText.secondaryBulgarian(phrase.bg, nativeLanguageMode)

    Surface(
        onClick = onSpeak,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            width = if (isPlaying) 2.dp else 1.dp,
            color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        shape = TileShape,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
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
                Text(
                    text = "PHRASE OF THE DAY",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = displayRussian,
                    style = LangType.russianHero(MaterialTheme.typography.titleMedium)
                        .copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 2.dp)
                )
                if (showTransliteration && phrase.transliteration.isNotBlank()) {
                    Text(
                        text = phrase.transliteration,
                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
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
            IconButton(onClick = onSpeak) {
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
private fun ActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    border: BorderStroke? = null
) {
    Surface(
        onClick = onClick,
        color = containerColor,
        contentColor = contentColor,
        border = border,
        shape = TileShape,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp)
            ) {
                Text(text = title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.88f),
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = contentColor.copy(alpha = 0.75f)
            )
        }
    }
}

@Composable
private fun StatsTile(
    masteredCount: Int,
    phraseCount: Int,
    bookmarkCount: Int,
    quizSessions: Int
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = TileShape,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(vertical = 16.dp, horizontal = 8.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Stat("Mastered", "$masteredCount/$phraseCount")
            Stat("Saved", bookmarkCount.toString())
            Stat("Quizzes", quizSessions.toString())
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

package com.rus07.app.ui.screens.settings

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsVoice
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rus07.app.BuildConfig
import com.rus07.app.audio.AudioEngine
import com.rus07.app.audio.TtsStatus
import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.SpeechSpeed
import com.rus07.app.data.ThemeMode
import com.rus07.app.data.UserProgress
import com.rus07.app.data.UserProgressRepository
import com.rus07.app.notifications.StudyReminderScheduler
import com.rus07.app.ui.components.TileShape
import com.rus07.app.ui.theme.RusErrorLight
import com.rus07.app.ui.theme.RusSuccessLight
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class SettingsUiState(
    val progress: UserProgress = UserProgress(),
    val ttsStatus: TtsStatus = TtsStatus.INITIALIZING
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val progressRepo: UserProgressRepository,
    private val audio: AudioEngine
) : ViewModel() {

    val state: StateFlow<SettingsUiState> = combine(
        progressRepo.progress,
        audio.ttsStatus
    ) { progress, ttsStatus ->
        SettingsUiState(progress = progress, ttsStatus = ttsStatus)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun setThemeMode(mode: ThemeMode) = progressRepo.setThemeMode(mode)
    fun setSpeechSpeed(speed: SpeechSpeed) = progressRepo.setSpeechSpeed(speed)
    fun setShowTransliteration(show: Boolean) = progressRepo.setShowTransliteration(show)
    fun setShowStressMarks(show: Boolean) = progressRepo.setShowStressMarks(show)
    fun setNativeLanguageMode(mode: NativeLanguageMode) = progressRepo.setNativeLanguageMode(mode)
    fun setDailyGoal(goal: Int) = progressRepo.setDailyGoal(goal)
    fun setReminder(context: Context, enabled: Boolean, hour: Int, minute: Int = 0) {
        progressRepo.setReminder(enabled, hour, minute)
        if (enabled) {
            StudyReminderScheduler.scheduleDaily(context, hour, minute)
        } else {
            StudyReminderScheduler.cancel(context)
        }
    }
    fun exportProgressJson(): String = progressRepo.exportProgressJson()
    fun importProgressJson(raw: String): Result<Unit> = progressRepo.importProgressJson(raw)
    fun resetProgress() = progressRepo.resetProgress()
    fun testRussianVoice() = audio.playTargetLanguage("Привет! Добро пожаловать в Rus07.")
    fun refreshVoiceStatus() = audio.refreshVoiceStatus()
    fun openTtsSettings(context: Context) {
        audio.openTtsSettings(context)
    }
}

private val GoalChoices = listOf(5, 10, 15, 20)
private val ReminderHours = listOf(9, 13, 19, 21)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: SettingsViewModel = hiltViewModel()) {
    val state by vm.state.collectAsState()
    val progress = state.progress
    val context = LocalContext.current

    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var importInput by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.setReminder(context, enabled = true, hour = progress.reminderHour)
            statusMessage = "Daily study reminder scheduled for ${"%02d:00".format(progress.reminderHour)}."
        } else {
            vm.setReminder(context, enabled = false, hour = progress.reminderHour)
            statusMessage = "Notification permission denied — reminder stays off."
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset learning progress?") },
            text = {
                Text("This clears your learned phrases, spaced-repetition schedule, bookmarks, grammar checkmarks, quiz scores, and study streak. Theme and audio settings are kept.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.resetProgress()
                        showResetDialog = false
                        statusMessage = "Learning progress cleared."
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = RusErrorLight)
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Restore progress from JSON") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste a previously exported Rus07 JSON backup below:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = importInput,
                        onValueChange = { importInput = it },
                        minLines = 4,
                        maxLines = 8,
                        placeholder = { Text("{\"version\": 2, ...}") },
                        shape = TileShape,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val res = vm.importProgressJson(importInput)
                        if (res.isSuccess) {
                            showImportDialog = false
                            importInput = ""
                            statusMessage = "Progress restored successfully."
                        } else {
                            statusMessage = "Invalid backup JSON — check the pasted text."
                        }
                    }
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Settings & About") },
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            statusMessage?.let { msg ->
                item(key = "status_banner") {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = TileShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            item(key = "section_audio") {
                SettingsSectionCard(title = "Russian speech (TTS)") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            val ready = state.ttsStatus == TtsStatus.READY
                            Icon(
                                imageVector = if (ready) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = if (ready) RusSuccessLight else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when (state.ttsStatus) {
                                    TtsStatus.READY -> "Russian (ru-RU) voice ready"
                                    TtsStatus.INITIALIZING -> "Checking speech engine…"
                                    TtsStatus.MISSING_RUSSIAN_VOICE -> "Russian voice missing"
                                    TtsStatus.UNAVAILABLE -> "Speech engine unavailable"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                            )
                        }
                        IconButton(onClick = vm::refreshVoiceStatus) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh TTS status")
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Speech speed",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SpeechSpeed.entries.forEach { speed ->
                            FilterChip(
                                selected = progress.speechSpeed == speed,
                                onClick = { vm.setSpeechSpeed(speed) },
                                label = { Text(speed.shortLabel) },
                                shape = TileShape
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = vm::testRussianVoice,
                            shape = TileShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Test voice")
                        }
                        OutlinedButton(
                            onClick = { vm.openTtsSettings(context) },
                            shape = TileShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.SettingsVoice, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("TTS settings")
                        }
                    }
                }
            }

            item(key = "section_study") {
                SettingsSectionCard(title = "Study preferences") {
                    Text(
                        text = "Translation & grammar language",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NativeLanguageMode.entries.forEach { mode ->
                            FilterChip(
                                selected = progress.nativeLanguageMode == mode,
                                onClick = { vm.setNativeLanguageMode(mode) },
                                label = { Text(mode.label) },
                                shape = TileShape
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show stress marks (ударе́ние)", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Mark stressed vowels like спаси́бо and хоро́шая",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = progress.showStressMarks,
                            onCheckedChange = vm::setShowStressMarks
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show Latin transliteration", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Reading hints like privet under Cyrillic phrases",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = progress.showTransliteration,
                            onCheckedChange = vm::setShowTransliteration
                        )
                    }
                }
            }

            item(key = "section_goals") {
                SettingsSectionCard(title = "Daily goal & reminders") {
                    Text(
                        text = "Daily review target",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(GoalChoices) { goal ->
                            FilterChip(
                                selected = progress.dailyGoal == goal,
                                onClick = { vm.setDailyGoal(goal) },
                                label = { Text("$goal / day") },
                                shape = TileShape
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Daily reminder", style = MaterialTheme.typography.bodyLarge)
                            }
                            Text(
                                if (progress.reminderEnabled) {
                                    "Scheduled around ${"%02d:00".format(progress.reminderHour)} daily"
                                } else {
                                    "Off — turn on for a gentle study nudge"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = progress.reminderEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        vm.setReminder(context, true, progress.reminderHour)
                                        statusMessage = "Daily reminder scheduled for ${"%02d:00".format(progress.reminderHour)}."
                                    } else {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    vm.setReminder(context, false, progress.reminderHour)
                                    statusMessage = "Daily reminder turned off."
                                }
                            }
                        )
                    }

                    if (progress.reminderEnabled) {
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ReminderHours) { hr ->
                                FilterChip(
                                    selected = progress.reminderHour == hr,
                                    onClick = {
                                        vm.setReminder(context, true, hr)
                                        statusMessage = "Reminder updated to ${"%02d:00".format(hr)}."
                                    },
                                    label = { Text("%02d:00".format(hr)) },
                                    shape = TileShape
                                )
                            }
                        }
                    }
                }
            }

            item(key = "section_appearance") {
                SettingsSectionCard(title = "Appearance") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = progress.themeMode == mode,
                                onClick = { vm.setThemeMode(mode) },
                                label = { Text(mode.label) },
                                shape = TileShape
                            )
                        }
                    }
                }
            }

            item(key = "section_progress") {
                SettingsSectionCard(title = "Progress & backup") {
                    Text(
                        text = "${progress.masteredPhrases.size} phrases learned · ${progress.passedCrossroads.size}/5 crossroads · ${progress.srsCards.size} SRS cards · ${progress.readStoryIds.size} stories · ${progress.readGrammarIds.size} grammar · ${progress.quizSessionsCompleted} quizzes",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val json = vm.exportProgressJson()
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("Rus07 Progress Backup", json))
                                statusMessage = "Progress backup JSON copied to clipboard."
                            },
                            shape = TileShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy JSON")
                        }
                        OutlinedButton(
                            onClick = { showImportDialog = true },
                            shape = TileShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showResetDialog = true },
                        shape = TileShape,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = RusErrorLight),
                        border = BorderStroke(1.dp, RusErrorLight.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reset progress")
                    }
                }
            }

            item(key = "section_about") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = TileShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("About Rus07", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Text("Rus07 v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Offline Russian A1 → C1 mastery app for Android 13+ with spaced repetition, animated GIF cues, Cyrillic trainer, Case & Verb Lab, graded reading, speaking practice, roleplay dialogues, and bilingual grammar.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ListItem(
                            headlineContent = { Text("Offline design") },
                            supportingContent = { Text("30 lessons (300 phrases), 5 mandatory Crossroads gates (60 essential checks), 3,000 CEFR-graded dictionary words (OpenRussian CC BY-SA 4.0), 26 GIFs, 60 dialogue lines, 10 graded stories, 5 CEFR exams, and 36 bilingual grammar guides.") }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ListItem(
                            headlineContent = { Text("Requirements") },
                            supportingContent = { Text("Android 13 (API 33) or higher · Full CEFR A1 Starter through C1 Advanced") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = TileShape,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

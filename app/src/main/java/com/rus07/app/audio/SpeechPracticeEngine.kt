package com.rus07.app.audio

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.rus07.app.ui.components.AnimatedGifView
import com.rus07.app.ui.components.PillShape
import com.rus07.app.ui.components.TileShape
import com.rus07.app.ui.theme.RusColors
import com.rus07.app.ui.util.LangType
import com.rus07.app.ui.util.RussianText

data class WordMatch(
    val word: String,
    val matched: Boolean
)

data class PronunciationResult(
    val heardText: String,
    val words: List<WordMatch>,
    val scorePercent: Int
)

/**
 * Pure word-by-word pronunciation matcher for Russian speaking drills.
 */
object PronunciationMatcher {
    fun evaluate(expected: String, spoken: String): PronunciationResult {
        val expectedWords = RussianText.normalizeForMatch(expected)
            .split(" ")
            .filter { it.isNotBlank() }
        val spokenSet = RussianText.normalizeForMatch(spoken)
            .split(" ")
            .filter { it.isNotBlank() }
            .toSet()

        if (expectedWords.isEmpty()) {
            return PronunciationResult(spoken, emptyList(), 100)
        }

        val matches = expectedWords.map { word ->
            val ok = word in spokenSet || spokenSet.any { candidate ->
                levenshtein(word, candidate) <= if (word.length >= 5) 1 else 0
            }
            WordMatch(word = word, matched = ok)
        }
        val matchedCount = matches.count { it.matched }
        val pct = (matchedCount * 100) / expectedWords.size
        return PronunciationResult(
            heardText = spoken,
            words = matches,
            scorePercent = pct
        )
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in a.indices) {
            curr[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = minOf(curr[j] + 1, prev[j + 1] + 1, prev[j] + cost)
            }
            curr.copyInto(prev)
        }
        return prev[b.length]
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SpeakingPracticeSheet(
    targetText: String,
    displayRussian: String,
    transliteration: String,
    translation: String,
    onPlayModel: () -> Unit,
    onPlaySlow: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var isListening by remember { mutableStateOf(false) }
    var partialText by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<PronunciationResult?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val recognitionAvailable = remember(context) {
        SpeechRecognizer.isRecognitionAvailable(context) ||
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
    }

    val recognizer = remember(context) {
        if (!recognitionAvailable) {
            null
        } else {
            runCatching {
                if (SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                } else {
                    SpeechRecognizer.createSpeechRecognizer(context)
                }
            }.getOrNull()
        }
    }

    DisposableEffect(recognizer) {
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                errorMessage = null
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
            }

            override fun onError(error: Int) {
                isListening = false
                errorMessage = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — speak clearly and try again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard — tap Speak and try again."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "Russian (ru-RU) speech recognition pack is not installed on this device."
                    else -> "Speech recognition couldn't complete (code $error)."
                }
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val best = matches.firstOrNull().orEmpty()
                if (best.isBlank()) {
                    errorMessage = "Didn't catch any Russian words — try again."
                } else {
                    // Pick the candidate with the highest similarity to the target phrase
                    val evaluated = matches.map { PronunciationMatcher.evaluate(targetText, it) }
                        .maxByOrNull { it.scorePercent }
                    result = evaluated
                    partialText = ""
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (partial.isNotBlank()) {
                    partialText = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            runCatching { recognizer?.destroy() }
        }
    }

    fun startListening() {
        val rec = recognizer ?: run {
            errorMessage = "Speech recognition service is unavailable on this device."
            return
        }
        result = null
        partialText = ""
        errorMessage = null
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        }
        runCatching {
            isListening = true
            rec.startListening(intent)
        }.onFailure {
            isListening = false
            errorMessage = "Could not start speech recognizer."
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startListening()
        } else {
            errorMessage = "Allow microphone access to practice Russian speaking."
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Speaking practice",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(Modifier.height(10.dp))

            AnimatedGifView(
                assetPath = "gifs/sound_wave.gif",
                contentDescription = null,
                animate = isListening,
                modifier = Modifier.size(56.dp)
            )

            Spacer(Modifier.height(10.dp))
            Text(
                text = displayRussian,
                style = LangType.russianHero(MaterialTheme.typography.titleMedium)
                    .copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            if (transliteration.isNotBlank()) {
                Text(
                    text = transliteration,
                    style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = translation,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onPlayModel, shape = TileShape) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Hear model")
                }
                OutlinedButton(onClick = onPlaySlow, shape = TileShape) {
                    Icon(Icons.Filled.SlowMotionVideo, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Slow")
                }
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    if (isListening) {
                        runCatching { recognizer?.stopListening() }
                        isListening = false
                    } else {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            startListening()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                },
                shape = TileShape,
                colors = if (isListening) {
                    ButtonDefaults.buttonColors(
                        containerColor = RusColors.error,
                        contentColor = RusColors.onError
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(if (isListening) "Listening… tap to stop" else "Speak Russian")
            }

            if (partialText.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Hearing: $partialText",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            errorMessage?.let { err ->
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = TileShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            result?.let { res ->
                Spacer(Modifier.height(14.dp))
                val good = res.scorePercent >= 75
                val successColor = RusColors.success
                val errorColor = RusColors.error
                Surface(
                    color = if (good) successColor.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, if (good) successColor else MaterialTheme.colorScheme.outlineVariant),
                    shape = TileShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (good) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = successColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(
                                    text = if (good) "Отлично! ${res.scorePercent}% match" else "${res.scorePercent}% match — try again",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (good) successColor else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Heard: \"${res.heardText}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (res.words.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                res.words.forEach { wm ->
                                    Surface(
                                        color = if (wm.matched) successColor.copy(alpha = 0.18f) else errorColor.copy(alpha = 0.16f),
                                        contentColor = if (wm.matched) successColor else errorColor,
                                        shape = PillShape
                                    ) {
                                        Text(
                                            text = wm.word,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
}

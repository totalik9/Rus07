package com.rus07.app.data

import android.content.Context
import com.rus07.app.data.model.CrossroadCheckpoint
import com.rus07.app.data.model.GradedReading
import com.rus07.app.data.model.PhraseEntry
import com.rus07.app.data.model.WordEntry
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Loads supplemental Russian study material — 349 annotated high-frequency words,
 * 60 A1-C1 roleplay dialogue lines across 12 scenes, and 10 graded A1-C1 reading texts —
 * from assets/content/expansion/.
 */
@Singleton
class ExpansionRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json
) {
    @Volatile private var cachedWords: List<WordEntry>? = null
    @Volatile private var cachedPhrases: List<PhraseEntry>? = null
    @Volatile private var cachedReadings: List<GradedReading>? = null
    @Volatile private var cachedCrossroads: List<CrossroadCheckpoint>? = null

    fun words(): List<WordEntry> = cachedWords ?: synchronized(this) {
        cachedWords ?: loadList("content/expansion/words.json", WordEntry.serializer())
            .also { cachedWords = it }
    }

    fun phrases(): List<PhraseEntry> = cachedPhrases ?: synchronized(this) {
        cachedPhrases ?: loadList("content/expansion/phrases.json", PhraseEntry.serializer())
            .also { cachedPhrases = it }
    }

    fun readings(): List<GradedReading> = cachedReadings ?: synchronized(this) {
        cachedReadings ?: loadList("content/expansion/readings.json", GradedReading.serializer())
            .also { cachedReadings = it }
    }

    fun crossroads(): List<CrossroadCheckpoint> = cachedCrossroads ?: synchronized(this) {
        cachedCrossroads ?: loadList("content/expansion/crossroads.json", CrossroadCheckpoint.serializer())
            .sortedBy { it.order }
            .also { cachedCrossroads = it }
    }

    suspend fun wordsAsync(): List<WordEntry> = withContext(Dispatchers.IO) { words() }
    suspend fun phrasesAsync(): List<PhraseEntry> = withContext(Dispatchers.IO) { phrases() }
    suspend fun readingsAsync(): List<GradedReading> = withContext(Dispatchers.IO) { readings() }
    suspend fun crossroadsAsync(): List<CrossroadCheckpoint> = withContext(Dispatchers.IO) { crossroads() }

    private fun <T> loadList(path: String, deserializer: KSerializer<T>): List<T> {
        val text = context.assets.open(path).bufferedReader().use { it.readText() }
        return json.decodeFromString(ListSerializer(deserializer), text)
    }
}

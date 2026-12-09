package com.rus07.app.data

import android.content.Context
import com.rus07.app.data.model.GrammarPack
import com.rus07.app.data.model.GrammarSection
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Loads the bundled grammar pack (21 sections of A1/A2 Russian grammar in Bulgarian
 * with IPA-tagged Russian examples) from assets/content/expansion/grammar.json.
 */
@Singleton
class GrammarRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json
) {
    @Volatile private var cachedPack: GrammarPack? = null

    fun pack(): GrammarPack = cachedPack ?: synchronized(this) {
        cachedPack ?: loadAsset("content/expansion/grammar.json", GrammarPack.serializer())
            .also { cachedPack = it }
    }

    fun sections(): List<GrammarSection> = pack().sections

    fun section(id: String): GrammarSection? = sections().firstOrNull { it.id == id }

    suspend fun packAsync(): GrammarPack = withContext(Dispatchers.IO) { pack() }

    suspend fun sectionsAsync(): List<GrammarSection> = withContext(Dispatchers.IO) { sections() }

    private fun <T> loadAsset(path: String, deserializer: KSerializer<T>): T {
        val text = context.assets.open(path).bufferedReader().use { it.readText() }
        return json.decodeFromString(deserializer, text)
    }
}

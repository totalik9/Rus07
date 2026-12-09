package com.rus07.app.data

import android.content.Context
import com.rus07.app.data.model.CefrLevel
import com.rus07.app.data.model.LanguagePack
import com.rus07.app.data.model.Lesson
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Loads the offline Russian A1/A2 lesson pack from app assets. */
@Singleton
class ContentRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json
) {
    @Volatile private var cachedPack: LanguagePack? = null

    fun pack(): LanguagePack = cachedPack ?: synchronized(this) {
        cachedPack ?: loadAsset("content/lessons/russian.json", LanguagePack.serializer())
            .also { cachedPack = it }
    }

    fun lessons(level: CefrLevel): List<Lesson> = pack().byLevel()[level].orEmpty()

    fun lessonById(id: String): Lesson? = pack().lessons.firstOrNull { it.id == id }

    suspend fun packAsync(): LanguagePack = withContext(Dispatchers.IO) { pack() }

    suspend fun lessonByIdAsync(id: String): Lesson? = withContext(Dispatchers.IO) { lessonById(id) }

    private fun <T> loadAsset(path: String, deserializer: KSerializer<T>): T {
        val text = context.assets.open(path).bufferedReader().use { it.readText() }
        return json.decodeFromString(deserializer, text)
    }
}

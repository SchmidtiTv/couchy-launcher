package com.conreo.couchytv.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object BuiltinAerials {
    val SOURCES = listOf("", "A", "Z", "C1", "C2")

    @Serializable
    private data class Entry(val t: String = "", val u: String, val s: String = "A")

    @Volatile
    private var cache: List<Pair<String, String>>? = null

    private fun loadAll(context: Context): List<Pair<String, String>> {
        cache?.let { return it }
        val list = runCatching {
            val json = context.assets.open("aerials.json")
                .bufferedReader().use { it.readText() }
            Json { ignoreUnknownKeys = true }
                .decodeFromString<List<Entry>>(json)
                .map { it.s to it.u }
        }.getOrDefault(emptyList())
        cache = list
        return list
    }

    fun load(context: Context, sourceIndex: Int = 0): List<String> {
        val key = SOURCES.getOrElse(sourceIndex) { "" }
        val all = loadAll(context)
        return if (key.isEmpty()) all.map { it.second }
        else all.filter { it.first == key }.map { it.second }
    }
}

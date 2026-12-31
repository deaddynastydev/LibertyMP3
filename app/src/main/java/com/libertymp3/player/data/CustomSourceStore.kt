package com.libertymp3.player.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Persists user-added music sites (shown to the right of the built-in sources). */
class CustomSourceStore(
    context: Context,
    private val gson: Gson,
) {
    private val prefs = context.applicationContext
        .getSharedPreferences("libertymp3_custom_sources", Context.MODE_PRIVATE)

    private val _sources = MutableStateFlow(load())
    val sources: StateFlow<List<CustomSource>> = _sources.asStateFlow()

    fun add(name: String, rawUrl: String): Boolean {
        val url = CustomSiteParser.normalizeSourceUrl(rawUrl) ?: return false
        val displayName = name.trim().ifBlank { CustomSiteParser.hostOf(url) }.take(48)
        val source = CustomSource(
            id = "custom_${System.currentTimeMillis()}",
            name = displayName,
            url = url,
        )
        _sources.update { it + source }
        persist()
        return true
    }

    fun remove(id: String) {
        _sources.update { list -> list.filterNot { it.id == id } }
        persist()
    }

    private fun load(): List<CustomSource> {
        val json = prefs.getString(KEY_SOURCES, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<CustomSource>>() {}.type
            gson.fromJson<List<CustomSource>>(json, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persist() {
        prefs.edit().putString(KEY_SOURCES, gson.toJson(_sources.value)).apply()
    }

    private companion object {
        const val KEY_SOURCES = "sources"
    }
}

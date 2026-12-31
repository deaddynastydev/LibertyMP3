package com.libertymp3.player.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Recently played tracks (newest first). Used as a light-weight taste signal for the
 * recommendation engine and to avoid recommending the same track twice in a row.
 */
class ListeningHistoryStore(
    context: Context,
    private val gson: Gson,
) {
    private val prefs = context.applicationContext
        .getSharedPreferences("libertymp3_history", Context.MODE_PRIVATE)

    private val _history = MutableStateFlow(load())
    val history: StateFlow<List<Track>> = _history.asStateFlow()

    init {
        TrackRegistry.register(_history.value)
    }

    fun record(track: Track) {
        if (track.id.isBlank()) return
        val current = _history.value
        if (current.firstOrNull()?.id == track.id) return
        val next = (listOf(track) + current.filterNot { it.id == track.id }).take(MAX_ITEMS)
        _history.value = next
        prefs.edit().putString(KEY_TRACKS, gson.toJson(next)).apply()
    }

    private fun load(): List<Track> {
        val json = prefs.getString(KEY_TRACKS, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<Track>>() {}.type
            gson.fromJson<List<Track>>(json, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private companion object {
        const val KEY_TRACKS = "history"
        const val MAX_ITEMS = 40
    }
}

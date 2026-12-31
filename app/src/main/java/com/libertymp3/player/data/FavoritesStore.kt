package com.libertymp3.player.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FavoritesStore(
    context: Context,
    private val gson: Gson,
) {
    private val prefs = context.applicationContext
        .getSharedPreferences("libertymp3_favorites", Context.MODE_PRIVATE)

    private val _favorites = MutableStateFlow(load())
    val favorites: StateFlow<List<Track>> = _favorites.asStateFlow()

    init {
        TrackRegistry.register(_favorites.value)
    }

    fun toggle(track: Track) {
        val current = _favorites.value
        val next = if (current.any { it.id == track.id }) {
            current.filterNot { it.id == track.id }
        } else {
            TrackRegistry.register(track)
            listOf(track) + current
        }
        _favorites.value = next
        prefs.edit().putString(KEY_TRACKS, gson.toJson(next)).apply()
    }

    fun isFavorite(trackId: String): Boolean = _favorites.value.any { it.id == trackId }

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
        const val KEY_TRACKS = "tracks"
    }
}

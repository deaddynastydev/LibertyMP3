package com.libertymp3.player.data

import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory lookup from track id to the full Track model.
 * The playback service restores the actual queue via MediaController; this registry
 * lets the UI map media ids back to rich metadata (album, source page, license...).
 */
object TrackRegistry {
    private val tracks = ConcurrentHashMap<String, Track>()

    fun register(track: Track) {
        tracks[track.id] = track
    }

    fun register(newTracks: Collection<Track>) {
        newTracks.forEach { tracks[it.id] = it }
    }

    fun get(id: String?): Track? = id?.let { tracks[it] }
}

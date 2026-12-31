package com.libertymp3.player.data

import java.util.Locale
import kotlin.math.min

data class TasteProfile(
    val tokens: Map<String, Double>,
    val artists: Map<String, Double>,
    val artistNames: Map<String, String>,
    val genres: Map<String, Double>,
    val albums: Map<String, Double>,
    val knownTrackIds: Set<String>,
    val hasSignals: Boolean,
)

data class RecommendationResult(
    val tracks: List<Track>,
    val topArtists: List<String>,
    val topGenres: List<String>,
    val personalized: Boolean,
)

/**
 * Light-weight personal music recommender inspired by "My Wave" style services:
 *
 *  1. Builds a taste profile from favorites (explicit), downloads (strong intent, offline)
 *     and recently played tracks (implicit, low weight):
 *       - artist affinity,
 *       - genre/category affinity,
 *       - album affinity,
 *       - keyword tokens from titles, albums and archive identifiers.
 *  2. Scores every unseen candidate from a diverse multi-genre pool (artist + genre +
 *     album + keyword overlap), excluding tracks the user already knows.
 *  3. Selects the best candidates with diversity penalties (same artist/album are
 *     down-ranked) and weaves in ~25% exploration picks from genres the user listens
 *     to less, so the mix keeps discovering new music instead of repeating one album.
 *  4. Cold start (no signals yet) returns a balanced round-robin mix across genres.
 */
object RecommendationEngine {

    private const val FAVORITE_WEIGHT = 1.0
    private const val DOWNLOAD_WEIGHT = 1.35
    private const val HISTORY_WEIGHT = 0.45

    private val wordRegex = Regex("[\\p{L}\\p{N}]+")

    private val stopWords = setOf(
        "the", "and", "of", "to", "in", "for", "with", "on", "at", "by", "from", "or", "an",
        "el", "la", "los", "las", "de", "do", "da", "dos", "das", "e", "o", "os", "as", "um",
        "uma", "em", "no", "na", "y", "en", "con", "del", "al", "que", "mix", "vol", "part",
        "live", "album", "lp", "ep", "full", "songs", "song", "music", "mp3", "kbps", "records",
        "recordings", "presents", "various", "artists", "artista", "musica", "disc", "cd", "demo",
        "single", "official", "radio", "edit", "version", "remastered", "remaster", "feat", "ft",
        "the", "und", "der", "die", "das", "le", "les", "des", "du", "un", "une",
    )

    fun tokensOf(text: String): List<String> =
        wordRegex.findAll(text.lowercase(Locale.ROOT))
            .map { it.value }
            .filter { it.length >= 3 && it !in stopWords }
            .toList()

    fun artistKey(artist: String): String =
        artist.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()

    fun normalize(text: String): String = tokensOf(text).joinToString(" ")

    private fun extractTokens(track: Track): List<String> {
        val baseName = track.fileName.substringAfterLast('/').substringBeforeLast('.')
        return tokensOf(
            listOf(track.title, track.artist, track.album, track.identifier, baseName).joinToString(" ")
        ).distinct()
    }

    fun buildProfile(
        favorites: List<Track>,
        downloads: List<Track>,
        history: List<Track>,
    ): TasteProfile {
        val tokens = mutableMapOf<String, Double>()
        val artists = mutableMapOf<String, Double>()
        val artistNames = mutableMapOf<String, String>()
        val genres = mutableMapOf<String, Double>()
        val albums = mutableMapOf<String, Double>()
        val known = mutableSetOf<String>()
        var signals = 0

        fun add(track: Track, weight: Double) {
            if (track.id.isNotBlank()) known += track.id
            signals += 1
            val artist = artistKey(track.artist)
            if (artist.isNotBlank() && !track.artist.equals("Internet Archive", ignoreCase = true)) {
                artists[artist] = (artists[artist] ?: 0.0) + weight
                artistNames.putIfAbsent(artist, track.artist.trim())
            }
            val albumKey = normalize(track.album)
            if (albumKey.isNotBlank()) {
                albums[albumKey] = (albums[albumKey] ?: 0.0) + weight * 0.7
            }
            track.categoryId?.takeIf { it.isNotBlank() }?.let { category ->
                genres[category] = (genres[category] ?: 0.0) + weight
            }
            extractTokens(track).forEach { token ->
                tokens[token] = (tokens[token] ?: 0.0) + weight
            }
        }

        favorites.forEach { add(it, FAVORITE_WEIGHT) }
        downloads.forEach { add(it, DOWNLOAD_WEIGHT) }
        history.take(20).forEach { add(it, HISTORY_WEIGHT) }

        return TasteProfile(
            tokens = tokens,
            artists = artists,
            artistNames = artistNames,
            genres = genres,
            albums = albums,
            knownTrackIds = known,
            hasSignals = signals > 0,
        )
    }

    fun recommend(
        pool: List<Track>,
        profile: TasteProfile,
        limit: Int = 30,
    ): RecommendationResult {
        val uniquePool = pool.filter { it.id.isNotBlank() }.distinctBy { it.id }
        val candidates = uniquePool.filter { it.id !in profile.knownTrackIds && it.streamUrl.isNotBlank() }

        if (candidates.isEmpty()) {
            return RecommendationResult(
                tracks = emptyList(),
                topArtists = topArtists(profile),
                topGenres = topGenres(profile),
                personalized = profile.hasSignals,
            )
        }

        if (!profile.hasSignals) {
            return RecommendationResult(
                tracks = coldStartMix(candidates, limit),
                topArtists = emptyList(),
                topGenres = emptyList(),
                personalized = false,
            )
        }

        val byId = candidates.associateBy { it.id }
        val scores = candidates.associate { it.id to score(it, profile) }.toMutableMap()
        val picked = mutableListOf<Track>()
        val pickedIds = mutableSetOf<String>()
        val personalTarget = maxOf(1, (limit * 0.75).toInt())
        val maxPerArtist = if (limit >= 12) 3 else 2
        val maxPerAlbum = 2
        val artistPickCounts = mutableMapOf<String, Int>()
        val albumPickCounts = mutableMapOf<String, Int>()

        fun penalize(pickedTrack: Track) {
            val album = normalize(pickedTrack.album)
            val artist = artistKey(pickedTrack.artist)
            scores.keys.toList().forEach { id ->
                if (id in pickedIds) return@forEach
                val candidate = byId[id] ?: return@forEach
                var value = scores[id] ?: 0.0
                if (album.isNotBlank() && normalize(candidate.album) == album) value -= 1.9
                if (artist.isNotBlank() && artistKey(candidate.artist) == artist) value -= 1.7
                scores[id] = value
            }
        }

        while (picked.size < personalTarget) {
            val bestEntry = scores.entries
                .filter { it.key !in pickedIds }
                .sortedByDescending { it.value }
                .firstOrNull { entry ->
                    val candidate = byId[entry.key] ?: return@firstOrNull false
                    val artistCount = artistPickCounts[artistKey(candidate.artist)] ?: 0
                    val albumCount = albumPickCounts[normalize(candidate.album)] ?: 0
                    entry.value > 0.2 && artistCount < maxPerArtist && albumCount < maxPerAlbum
                }
                ?: break
            val track = byId[bestEntry.key] ?: break
            picked += track
            pickedIds += track.id
            val artistKey = artistKey(track.artist)
            val albumKey = normalize(track.album)
            artistPickCounts[artistKey] = (artistPickCounts[artistKey] ?: 0) + 1
            if (albumKey.isNotBlank()) {
                albumPickCounts[albumKey] = (albumPickCounts[albumKey] ?: 0) + 1
            }
            penalize(track)
        }

        // Exploration: round-robin across genres the user has fewer signals for,
        // preferring artists/albums that were not picked yet.
        val usedArtists = picked.map { artistKey(it.artist) }.toMutableSet()
        val usedAlbums = picked.map { normalize(it.album) }.toMutableSet()
        val remaining = candidates.filter { it.id !in pickedIds }
        val genreOrder = remaining.mapNotNull { it.categoryId }.distinct()
            .sortedBy { profile.genres[it] ?: 0.0 }
        val buckets = genreOrder.associateWith { category ->
            remaining.filter { it.categoryId == category }.toMutableList()
        }.toMutableMap()

        val explore = mutableListOf<Track>()
        var progressed = true
        while (progressed && picked.size + explore.size < limit) {
            progressed = false
            for (category in genreOrder) {
                val bucket = buckets[category] ?: continue
                val index = bucket.indexOfFirst { candidate ->
                    artistKey(candidate.artist) !in usedArtists &&
                        normalize(candidate.album) !in usedAlbums
                }
                if (index >= 0) {
                    val track = bucket.removeAt(index)
                    explore += track
                    usedArtists += artistKey(track.artist)
                    usedAlbums += normalize(track.album)
                    progressed = true
                    if (picked.size + explore.size >= limit) break
                }
            }
        }
        if (picked.size + explore.size < limit) {
            val extras = remaining.filter { it.id !in pickedIds && it !in explore }
            extras.forEach { track ->
                if (picked.size + explore.size < limit) explore += track
            }
        }

        // Weave: mostly personal picks with an exploration track every 4th position.
        val finalTracks = mutableListOf<Track>()
        var pi = 0
        var ei = 0
        while (finalTracks.size < limit && (pi < picked.size || ei < explore.size)) {
            val useExplore = ei < explore.size &&
                (pi >= picked.size || (finalTracks.size % 4 == 3 && ei < maxOf(1, (limit * 0.25).toInt())))
            if (useExplore) {
                finalTracks += explore[ei++]
            } else if (pi < picked.size) {
                finalTracks += picked[pi++]
            } else {
                finalTracks += explore[ei++]
            }
        }

        return RecommendationResult(
            tracks = finalTracks,
            topArtists = topArtists(profile),
            topGenres = topGenres(profile),
            personalized = true,
        )
    }

    private fun score(track: Track, profile: TasteProfile): Double {
        var total = 0.0
        profile.artists[artistKey(track.artist)]?.let { affinity ->
            total += 3.2 * min(affinity, 2.5)
        }
        track.categoryId?.let { category ->
            profile.genres[category]?.let { affinity ->
                total += 2.4 * min(affinity, 3.0)
            }
        }
        val album = normalize(track.album)
        if (album.isNotBlank()) {
            profile.albums[album]?.let { affinity ->
                total += 1.6 * min(affinity, 2.0)
            }
        }
        var keyword = 0.0
        extractTokens(track).forEach { token ->
            profile.tokens[token]?.let { keyword += it }
        }
        total += min(keyword, 6.0) * 0.9
        return total
    }

    private fun coldStartMix(candidates: List<Track>, limit: Int): List<Track> {
        val buckets = LinkedHashMap<String, ArrayDeque<Track>>()
        candidates.forEach { track ->
            buckets.getOrPut(track.categoryId ?: "other") { ArrayDeque() }.addLast(track)
        }
        val result = mutableListOf<Track>()
        val usedAlbums = mutableSetOf<String>()
        var progressed = true
        while (result.size < limit && progressed) {
            progressed = false
            for (bucket in buckets.values) {
                while (bucket.isNotEmpty()) {
                    val track = bucket.removeFirst()
                    val album = normalize(track.album)
                    if (album.isNotBlank() && album in usedAlbums) continue
                    usedAlbums += album
                    result += track
                    progressed = true
                    break
                }
                if (result.size >= limit) break
            }
        }
        return result
    }

    private fun topArtists(profile: TasteProfile): List<String> =
        profile.artists.entries.sortedByDescending { it.value }
            .mapNotNull { profile.artistNames[it.key] }
            .take(5)

    private fun topGenres(profile: TasteProfile): List<String> =
        profile.genres.entries.sortedByDescending { it.value }
            .map { it.key }
            .take(6)
}

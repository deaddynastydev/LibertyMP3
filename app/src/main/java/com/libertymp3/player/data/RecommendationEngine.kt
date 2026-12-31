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

    /** Third-party catalogue tracks have no archive category and carry a non-Archive source name. */
    fun isThirdPartyTrack(track: Track): Boolean =
        track.categoryId.isNullOrBlank() &&
            track.source.isNotBlank() &&
            !track.source.equals("Internet Archive", ignoreCase = true)

    /**
     * Third-party tracks use the source name as their album placeholder, so it must not
     * create album affinity or block other tracks from the same service.
     */
    private fun albumKey(track: Track): String =
        if (isThirdPartyTrack(track)) "" else normalize(track.album)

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
            val album = albumKey(track)
            if (album.isNotBlank()) {
                albums[album] = (albums[album] ?: 0.0) + weight * 0.7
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
        externalRatio: Double = 0.0,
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
                tracks = coldStartMix(candidates, limit, externalRatio),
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
            val album = albumKey(pickedTrack)
            val artist = artistKey(pickedTrack.artist)
            scores.keys.toList().forEach { id ->
                if (id in pickedIds) return@forEach
                val candidate = byId[id] ?: return@forEach
                var value = scores[id] ?: 0.0
                if (album.isNotBlank() && albumKey(candidate) == album) value -= 1.9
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
                    val albumCount = albumPickCounts[albumKey(candidate)] ?: 0
                    entry.value > 0.2 && artistCount < maxPerArtist && albumCount < maxPerAlbum
                }
                ?: break
            val track = byId[bestEntry.key] ?: break
            picked += track
            pickedIds += track.id
            val artist = artistKey(track.artist)
            val album = albumKey(track)
            artistPickCounts[artist] = (artistPickCounts[artist] ?: 0) + 1
            if (album.isNotBlank()) {
                albumPickCounts[album] = (albumPickCounts[album] ?: 0) + 1
            }
            penalize(track)
        }

        // Exploration: round-robin across genres the user has fewer signals for,
        // preferring artists/albums that were not picked yet.
        val usedArtists = picked.map { artistKey(it.artist) }.toMutableSet()
        val usedAlbums = picked.map { albumKey(it) }.toMutableSet()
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
                        albumKey(candidate) !in usedAlbums
                }
                if (index >= 0) {
                    val track = bucket.removeAt(index)
                    explore += track
                    usedArtists += artistKey(track.artist)
                    usedAlbums += albumKey(track)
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

        if (externalRatio > 0.0) {
            ensureThirdPartyShare(finalTracks, candidates, scores, limit, externalRatio)
        }

        return RecommendationResult(
            tracks = finalTracks,
            topArtists = topArtists(profile),
            topGenres = topGenres(profile),
            personalized = true,
        )
    }

    /**
     * Keeps the wave connected to third-party catalogues even when the user's taste profile
     * was built mostly from archive favorites: up to [externalRatio] of the result is filled
     * with the best-scored third-party candidates, replacing non-third-party tracks from the
     * tail (the exploration part) so the top personal picks stay intact.
     */
    private fun ensureThirdPartyShare(
        finalTracks: MutableList<Track>,
        candidates: List<Track>,
        scores: Map<String, Double>,
        limit: Int,
        externalRatio: Double,
    ) {
        if (finalTracks.isEmpty()) return
        val externalCandidates = candidates.filter(::isThirdPartyTrack)
        if (externalCandidates.isEmpty()) return
        val target = (limit * externalRatio).toInt().coerceIn(1, finalTracks.size)
        val current = finalTracks.count(::isThirdPartyTrack)
        if (current >= target) return

        val presentIds = finalTracks.mapTo(mutableSetOf()) { it.id }
        val artistCounts = mutableMapOf<String, Int>()
        finalTracks.filter(::isThirdPartyTrack).forEach { track ->
            artistCounts[artistKey(track.artist)] = (artistCounts[artistKey(track.artist)] ?: 0) + 1
        }
        val needed = target - current
        val extras = mutableListOf<Track>()
        val ranked = externalCandidates
            .filter { it.id !in presentIds }
            .sortedByDescending { scores[it.id] ?: 0.0 }
        for (track in ranked) {
            if (extras.size >= needed) break
            val artist = artistKey(track.artist)
            val count = artistCounts[artist] ?: 0
            if (count < 2) {
                extras += track
                artistCounts[artist] = count + 1
            }
        }
        if (extras.size < needed) {
            val extraIds = extras.mapTo(mutableSetOf()) { it.id }
            for (track in ranked) {
                if (extras.size >= needed) break
                if (track.id !in extraIds) extras += track
            }
        }

        var index = finalTracks.lastIndex
        for (extra in extras) {
            while (index >= 0 && isThirdPartyTrack(finalTracks[index])) index--
            if (index < 0) break
            finalTracks[index] = extra
            index--
        }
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
        val album = albumKey(track)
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

    private fun coldStartMix(candidates: List<Track>, limit: Int, externalRatio: Double = 0.0): List<Track> {
        if (externalRatio <= 0.0 || candidates.none(::isThirdPartyTrack)) {
            val buckets = LinkedHashMap<String, ArrayDeque<Track>>()
            candidates.forEach { track ->
                buckets.getOrPut(track.categoryId ?: "other") { ArrayDeque() }.addLast(track)
            }
            return drainColdStart(buckets.values.toList(), emptyList(), limit, externalRatio = 0.0)
        }

        val archiveBuckets = LinkedHashMap<String, ArrayDeque<Track>>()
        val externalBuckets = LinkedHashMap<String, ArrayDeque<Track>>()
        candidates.forEach { track ->
            if (isThirdPartyTrack(track)) {
                externalBuckets.getOrPut("ext:${track.source}") { ArrayDeque() }.addLast(track)
            } else {
                archiveBuckets.getOrPut("cat:${track.categoryId ?: "other"}") { ArrayDeque() }.addLast(track)
            }
        }
        return drainColdStart(
            archiveBuckets.values.toList(),
            externalBuckets.values.toList(),
            limit,
            externalRatio,
        )
    }

    /**
     * Round-robin drain across archive genre buckets; when [externalBuckets] is not empty,
     * every third position is taken from a third-party bucket (until they run out) so the
     * cold-start wave visibly mixes the archive and external catalogues.
     */
    private fun drainColdStart(
        archiveBuckets: List<ArrayDeque<Track>>,
        externalBuckets: List<ArrayDeque<Track>>,
        limit: Int,
        externalRatio: Double,
    ): List<Track> {
        val result = mutableListOf<Track>()
        val usedAlbums = mutableSetOf<String>()
        val usedExternalKeys = mutableSetOf<String>()
        var archiveCursor = 0
        var externalCursor = 0
        val useExternalShare = externalBuckets.isNotEmpty() && externalRatio > 0.0

        fun takeNext(buckets: List<ArrayDeque<Track>>, cursorStart: Int, external: Boolean): Pair<Track?, Int> {
            if (buckets.isEmpty()) return null to cursorStart
            var cursor = cursorStart
            var checked = 0
            while (checked < buckets.size) {
                val bucket = buckets[cursor % buckets.size]
                checked++
                cursor++
                if (bucket.isEmpty()) continue
                val track = bucket.removeFirst()
                if (external) {
                    val key = "${artistKey(track.artist)}|${normalize(track.title)}"
                    if (!usedExternalKeys.add(key)) continue
                    return track to cursor
                }
                val album = albumKey(track)
                if (album.isNotBlank() && !usedAlbums.add(album)) continue
                return track to cursor
            }
            return null to cursor
        }

        while (result.size < limit) {
            val wantExternal = useExternalShare &&
                (result.size % 3 == 2 || archiveBuckets.all { it.isEmpty() })
            val first = if (wantExternal) {
                val (track, cursor) = takeNext(externalBuckets, externalCursor, external = true)
                externalCursor = cursor
                track
            } else {
                val (track, cursor) = takeNext(archiveBuckets, archiveCursor, external = false)
                archiveCursor = cursor
                track?.also {
                    val album = albumKey(it)
                    if (album.isNotBlank()) usedAlbums += album
                }
            }
            var picked = first
            if (picked == null) {
                // Preferred pool is exhausted: try the other one.
                picked = if (wantExternal) {
                    val (track, cursor) = takeNext(archiveBuckets, archiveCursor, external = false)
                    archiveCursor = cursor
                    track?.also {
                        val album = albumKey(it)
                        if (album.isNotBlank()) usedAlbums += album
                    }
                } else {
                    val (track, cursor) = takeNext(externalBuckets, externalCursor, external = true)
                    externalCursor = cursor
                    track
                }
            }
            if (picked == null) break
            result += picked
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

package com.libertymp3.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationEngineTest {

    private fun track(
        id: String,
        title: String,
        artist: String,
        album: String,
        category: String?,
    ) = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        identifier = "item_$id",
        fileName = "$id.mp3",
        streamUrl = "https://archive.org/download/item_$id/$id.mp3",
        pageUrl = "https://archive.org/details/item_$id",
        artworkUrl = "https://archive.org/services/img/item_$id",
        durationMs = 180_000L,
        categoryId = category,
    )

    private fun diversePool(): List<Track> = listOf(
        track("j1", "Blue Morning", "Miles Quartet", "Blue Morning", "jazz"),
        track("j2", "Night Swing", "Duke Trio", "Night Swing", "jazz"),
        track("e1", "Neon Skyline", "Aydio", "Neon Skyline", "electronic"),
        track("e2", "Pulse Wave", "Klangwerk", "Pulse Wave", "electronic"),
        track("r1", "Highway Dust", "The Ramblers", "Highway Dust", "rock"),
        track("r2", "Electric Youth", "Static Hearts", "Electric Youth", "rock"),
        track("c1", "Moonlight Sonata", "Anna Weiss", "Piano Works", "classical"),
        track("c2", "Aria in Sea", "Chamber Five", "Aria in Sea", "classical"),
        track("a1", "Weightless", "Cloud Form", "Weightless", "ambient"),
        track("a2", "Slow Fog", "North Drift", "Slow Fog", "ambient"),
        track("b1", "Crossroad Blues", "Sam Rivers", "Crossroad Blues", "blues"),
        track("f1", "River Song", "Elena Folk", "River Song", "folk"),
    )

    @Test
    fun coldStartReturnsDiverseMixAcrossGenres() {
        val pool = diversePool()
        val profile = RecommendationEngine.buildProfile(emptyList(), emptyList(), emptyList())
        val result = RecommendationEngine.recommend(pool, profile, limit = 9)

        assertFalse(result.personalized)
        assertEquals(9, result.tracks.size)
        assertTrue(result.topArtists.isEmpty())
        val categories = result.tracks.take(6).mapNotNull { it.categoryId }.toSet()
        assertTrue("expected several genres in cold-start mix, got $categories", categories.size >= 4)
        assertEquals(result.tracks.size, result.tracks.distinctBy { it.id }.size)
    }

    @Test
    fun favoriteArtistAndAlbumAreBoostedAndKnownTrackIsExcluded() {
        val liked = track("fav1", "April Showers", "ProleteR", "Curses From Past Times", "jazz")
        val sameArtist = track("p2", "Downtown Irony", "ProleteR", "Curses From Past Times", "jazz")
        val pool = listOf(
            liked,
            sameArtist,
            track("j1", "Blue Morning", "Miles Quartet", "Blue Morning", "jazz"),
            track("e1", "Neon Skyline", "Aydio", "Neon Skyline", "electronic"),
            track("r1", "Highway Dust", "The Ramblers", "Highway Dust", "rock"),
            track("c1", "Moonlight Sonata", "Anna Weiss", "Piano Works", "classical"),
        )

        val profile = RecommendationEngine.buildProfile(listOf(liked), emptyList(), emptyList())
        val result = RecommendationEngine.recommend(pool, profile, limit = 10)

        assertTrue(result.personalized)
        assertFalse(result.tracks.any { it.id == "fav1" })
        assertEquals("p2", result.tracks.first().id)
        assertTrue(result.topArtists.contains("ProleteR"))
        assertTrue(result.topGenres.contains("jazz"))
    }

    @Test
    fun downloadsOutweighFavoritesAndLiftTheirGenre() {
        val favorite = track("rock_fav", "Highway Dust", "The Ramblers", "Highway Dust", "rock")
        val download = track("elec_dl", "Neon Skyline", "Aydio", "Neon Skyline", "electronic")
        val rockCandidate = track("rock_new", "Dusty Road", "Other Rockers", "Dusty Road", "rock")
        val electronicCandidate = track("elec_new", "Pulse Wave", "Klangwerk", "Pulse Wave", "electronic")
        val unrelated = track("classic_new", "Moonlight Sonata", "Anna Weiss", "Piano Works", "classical")
        val pool = listOf(rockCandidate, electronicCandidate, unrelated)

        val profile = RecommendationEngine.buildProfile(
            favorites = listOf(favorite),
            downloads = listOf(download),
            history = emptyList(),
        )
        val result = RecommendationEngine.recommend(pool, profile, limit = 5)

        val electronicIndex = result.tracks.indexOfFirst { it.id == "elec_new" }
        val rockIndex = result.tracks.indexOfFirst { it.id == "rock_new" }
        assertTrue("electronic candidate should be present", electronicIndex >= 0)
        assertTrue("rock candidate should be present", rockIndex >= 0)
        assertTrue(
            "download genre should rank above favorite-only genre ($electronicIndex vs $rockIndex)",
            electronicIndex < rockIndex,
        )
        assertEquals("electronic", result.topGenres.first())
    }

    @Test
    fun diversityPenaltyPreventsSingleArtistFlood() {
        val liked = track("fav", "First", "Prolific", "Endless Album", "jazz")
        val flood = (1..8).map { index ->
            track("flood$index", "Song $index", "Prolific", "Album $index", "jazz")
        }
        val others = listOf(
            track("o1", "Neon", "Aydio", "Neon", "electronic"),
            track("o2", "Fog", "North Drift", "Fog", "ambient"),
            track("o3", "Dust", "The Ramblers", "Dust", "rock"),
            track("o4", "River", "Elena Folk", "River", "folk"),
            track("o5", "Blues", "Sam Rivers", "Blues", "blues"),
            track("o6", "Aria", "Chamber Five", "Aria", "classical"),
        )
        val profile = RecommendationEngine.buildProfile(listOf(liked), emptyList(), emptyList())
        val result = RecommendationEngine.recommend(flood + others, profile, limit = 8)

        assertEquals(8, result.tracks.size)
        val prolificCount = result.tracks.count { it.artist == "Prolific" }
        assertTrue(
            "expected at most 3 Prolific tracks, got $prolificCount: " +
                result.tracks.joinToString { "${it.artist}:${it.title}" },
            prolificCount <= 3,
        )
        assertTrue(result.tracks.any { it.artist != "Prolific" })
        assertEquals("Prolific", result.topArtists.first())
    }

    @Test
    fun listeningHistoryIsUsedAsImplicitSignal() {
        val played = track("h1", "River Song", "Elena Folk", "River Song", "folk")
        val nextFolk = track("h2", "Mountain Wind", "Elena Folk", "Mountain Wind", "folk")
        val pool = listOf(
            nextFolk,
            track("r1", "Highway Dust", "The Ramblers", "Highway Dust", "rock"),
            track("e1", "Neon Skyline", "Aydio", "Neon Skyline", "electronic"),
        )
        val profile = RecommendationEngine.buildProfile(emptyList(), emptyList(), listOf(played))
        val result = RecommendationEngine.recommend(pool, profile, limit = 3)

        assertTrue(result.personalized)
        assertEquals("h2", result.tracks.first().id)
        assertEquals("Elena Folk", result.topArtists.first())
        assertEquals("folk", result.topGenres.first())
    }

    @Test
    fun knownTracksAreNeverRecommendedAndLimitIsRespected() {
        val favorite = track("fav", "First", "Prolific", "Endless Album", "jazz")
        val downloaded = track("dl", "Second", "Aydio", "Neon", "electronic")
        val pool = listOf(favorite, downloaded) + diversePool()
        val profile = RecommendationEngine.buildProfile(listOf(favorite), listOf(downloaded), emptyList())
        val result = RecommendationEngine.recommend(pool, profile, limit = 5)

        assertEquals(5, result.tracks.size)
        assertFalse(result.tracks.any { it.id == "fav" || it.id == "dl" })
        assertTrue(result.tracks.all { track -> pool.any { it.id == track.id } })
    }
}

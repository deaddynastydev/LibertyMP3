package com.libertymp3.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundWaveRecommendationTest {

    private fun archiveTrack(id: String, title: String, artist: String, category: String) = Track(
        id = id,
        title = title,
        artist = artist,
        album = "$title Album",
        identifier = "item_$id",
        fileName = "$id.mp3",
        streamUrl = "https://archive.org/download/item_$id/$id.mp3",
        pageUrl = "https://archive.org/details/item_$id",
        artworkUrl = "",
        durationMs = 180_000L,
        source = "Internet Archive",
        categoryId = category,
    )

    private fun externalTrack(
        id: String,
        title: String,
        artist: String,
        source: String = "Hitmo.net",
    ) = Track(
        id = id,
        title = title,
        artist = artist,
        album = source,
        identifier = id,
        fileName = "$id.mp3",
        streamUrl = "https://example.test/$id.mp3",
        pageUrl = "https://example.test/track/$id",
        artworkUrl = "",
        durationMs = 200_000L,
        source = source,
        categoryId = null,
    )

    private fun archivePool(): List<Track> = listOf(
        archiveTrack("a1", "Blue Morning", "Miles Quartet", "jazz"),
        archiveTrack("a2", "Night Swing", "Duke Trio", "jazz"),
        archiveTrack("a3", "Neon Skyline", "Aydio", "electronic"),
        archiveTrack("a4", "Pulse Wave", "Klangwerk", "electronic"),
        archiveTrack("a5", "Highway Dust", "The Ramblers", "rock"),
        archiveTrack("a6", "Electric Youth", "Static Hearts", "rock"),
        archiveTrack("a7", "Moonlight Sonata", "Anna Weiss", "classical"),
        archiveTrack("a8", "Weightless", "Cloud Form", "ambient"),
    )

    private fun externalPool(): List<Track> = listOf(
        externalTrack("h1", "Fallout", "Linkin Park", "Hitmo.net"),
        externalTrack("h2", "Halo", "Linkin Park", "Hitmo.net"),
        externalTrack("h3", "Numb", "Linkin Park", "Hitmo.net"),
        externalTrack("h4", "In the End", "Linkin Park", "Hitmo.net"),
        externalTrack("z1", "Снег", "Рок Группа", "Zaycev.net"),
        externalTrack("z2", "Ветер", "Другая Группа", "Zaycev.net"),
        externalTrack("m1", "Night Drive", "Synth Rider", "Hitmos.fm"),
        externalTrack("m2", "Slow Motion", "Dream Wave", "Hitmos.fm"),
    )

    @Test
    fun coldStartWaveMixesThirdPartyTracksFromEverySource() {
        val profile = RecommendationEngine.buildProfile(emptyList(), emptyList(), emptyList())
        val result = RecommendationEngine.recommend(
            pool = archivePool() + externalPool(),
            profile = profile,
            limit = 12,
            externalRatio = 0.35,
        )
        assertFalse(result.personalized)
        assertEquals(12, result.tracks.size)
        assertEquals(12, result.tracks.distinctBy { it.id }.size)
        val external = result.tracks.filter(RecommendationEngine::isThirdPartyTrack)
        assertTrue("expected at least 4 third-party picks, got ${external.size}", external.size >= 4)
        assertTrue(result.tracks.any { !RecommendationEngine.isThirdPartyTrack(it) })
        assertTrue(external.mapNotNull { it.source }.toSet().size >= 2)
    }

    @Test
    fun externalSourcePlaceholderAlbumDoesNotBlockOtherTracks() {
        val externalSameSource = (1..6).map { i ->
            externalTrack("h$i", "Song $i", "Artist $i", "Hitmo.net")
        }
        val profile = RecommendationEngine.buildProfile(emptyList(), emptyList(), emptyList())
        val result = RecommendationEngine.recommend(
            pool = archivePool() + externalSameSource,
            profile = profile,
            limit = 9,
            externalRatio = 0.35,
        )
        val external = result.tracks.filter(RecommendationEngine::isThirdPartyTrack)
        assertTrue("all third-party tracks share the source album but must not block each other", external.size >= 3)
        assertEquals(result.tracks.size, result.tracks.distinctBy { it.id }.size)
    }

    @Test
    fun personalizedWaveKeepsPersonalPicksAndAddsThirdPartyShare() {
        val liked = archiveTrack("fav", "April Showers", "ProleteR", "jazz")
        val sameArtist = archiveTrack("p2", "Downtown Irony", "ProleteR", "jazz")
        val pool = listOf(liked, sameArtist) + archivePool() + externalPool()
        val profile = RecommendationEngine.buildProfile(listOf(liked), emptyList(), emptyList())
        val result = RecommendationEngine.recommend(
            pool = pool,
            profile = profile,
            limit = 10,
            externalRatio = 0.35,
        )
        assertTrue(result.personalized)
        assertEquals(10, result.tracks.size)
        assertEquals(10, result.tracks.distinctBy { it.id }.size)
        assertEquals("p2", result.tracks.first().id)
        assertFalse(result.tracks.any { it.id == "fav" })
        val external = result.tracks.filter(RecommendationEngine::isThirdPartyTrack)
        assertTrue("expected at least 3 third-party picks, got ${external.size}", external.size >= 3)
        assertEquals("ProleteR", result.topArtists.first())
    }

    @Test
    fun thirdPartyAlbumPlaceholderDoesNotPolluteAlbumAffinity() {
        val likedExternal = externalTrack("hfav", "Some Track", "Some Artist", "Zaycev.net")
        val unrelated = externalTrack("h2", "Other Track", "Other Artist", "Zaycev.net")
        val profile = RecommendationEngine.buildProfile(listOf(likedExternal), emptyList(), emptyList())
        assertTrue(profile.albums.isEmpty())
        val result = RecommendationEngine.recommend(
            pool = listOf(likedExternal, unrelated) + archivePool(),
            profile = profile,
            limit = 5,
            externalRatio = 0.35,
        )
        assertFalse(result.tracks.any { it.id == "hfav" })
    }
}

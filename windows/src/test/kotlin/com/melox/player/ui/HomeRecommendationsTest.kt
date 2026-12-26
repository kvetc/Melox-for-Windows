package com.melox.player.ui

import com.melox.player.model.Track
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class HomeRecommendationsTest {
    private val tracks = (1 until 60).map { index ->
        Track.fallback(Path.of("C:\\Music", "$index.mp3")).copy(modifiedMs = index.toLong())
    }

    @Test
    fun recommendationsAreRandomWithinTheCurrentSession() {
        val selected = homeRecommendations(tracks, seed = 1234)

        assertEquals(15, selected.size)
        assertEquals(selected.size, selected.distinctBy(Track::id).size)
        assertTrue(tracks.containsAll(selected))
        assertNotEquals(tracks.sortedByDescending(Track::modifiedMs).take(30), selected)
        assertEquals(selected, homeRecommendations(tracks, seed = 1234))
    }

    @Test
    fun recommendationsUseTheWholeLibraryWithoutDuplicates() {
        val selected = homeRecommendations(tracks + tracks.take(5), seed = 5678)

        assertEquals(15, selected.size)
        assertEquals(selected.size, selected.map(Track::id).toSet().size)
    }
}

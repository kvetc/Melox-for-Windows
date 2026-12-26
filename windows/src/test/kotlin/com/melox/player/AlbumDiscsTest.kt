package com.melox.player

import com.melox.player.model.Track
import com.melox.player.model.buildAlbumDiscSections
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals

class AlbumDiscsTest {
    @Test
    fun ordersTracksByDiscAndEmbeddedTrackNumber() {
        val first = Track.fallback(Paths.get("first.mp3")).copy(title = "A", trackNumber = 1, discNumber = 1)
        val second = Track.fallback(Paths.get("second.mp3")).copy(title = "B", trackNumber = 2, discNumber = 1)
        val nextDisc = Track.fallback(Paths.get("next.mp3")).copy(title = "C", trackNumber = 1, discNumber = 2)
        val sections = buildAlbumDiscSections(listOf(nextDisc, second, first))

        assertEquals(listOf(1, 2), sections.map { it.discNumber })
        assertEquals(listOf(first, second), sections[0].tracks)
        assertEquals(listOf(nextDisc), sections[1].tracks)
        assertEquals(listOf(first, second, nextDisc), sections.flatMap { it.tracks })
    }
}

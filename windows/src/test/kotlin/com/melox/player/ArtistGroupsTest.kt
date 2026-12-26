package com.melox.player

import com.melox.player.model.ArtistGroup
import com.melox.player.model.Track
import com.melox.player.model.buildArtistGroups
import com.melox.player.model.displayArtistName
import com.melox.player.model.hasArtist
import com.melox.player.model.participatingArtistGroups
import com.melox.player.model.splitArtistNames
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ArtistGroupsTest {
    @Test
    fun splitsAndFormatsArtistNamesLikeOriginal() {
        assertEquals(listOf("Uscool", "桃寝ちのい", "ミ瑞"), splitArtistNames("Uscool/桃寝ちのい/ミ瑞"))
        assertEquals(listOf("A", "B", "C", "D"), splitArtistNames("A，B、C&D"))
        assertEquals(listOf("A", "B"), splitArtistNames("A / a / B"))
        assertEquals("Uscool / 桃寝ちのい / ミ瑞", displayArtistName("Uscool/桃寝ちのい/ミ瑞"))
    }

    @Test
    fun indexesTracksUnderEachParticipatingArtist() {
        val shared = Track.fallback(Paths.get("shared.mp3")).copy(artist = "Uscool/桃寝ちのい/ミ瑞", album = "Shared")
        val single = Track.fallback(Paths.get("single.mp3")).copy(artist = "桃寝ちのい", album = "Single")
        val groups = buildArtistGroups(listOf(shared, single))

        assertEquals(listOf("Uscool", "桃寝ちのい", "ミ瑞"), groups.map(ArtistGroup::name))
        assertEquals(listOf(shared), groups[0].tracks)
        assertEquals(listOf(shared, single), groups[1].tracks)
        assertEquals(listOf(shared), groups[2].tracks)
        assertTrue(shared.hasArtist("桃寝ちのい"))
        assertTrue(shared.hasArtist("ミ瑞"))
        assertEquals(groups, participatingArtistGroups(shared, groups))
    }
}

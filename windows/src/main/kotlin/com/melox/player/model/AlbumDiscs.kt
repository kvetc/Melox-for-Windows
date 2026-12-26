package com.melox.player.model

data class AlbumDiscSection(
    val discNumber: Int?,
    val tracks: List<Track>,
)

fun buildAlbumDiscSections(tracks: List<Track>): List<AlbumDiscSection> {
    val comparator = compareBy<Track> {
        it.trackNumber?.takeIf { number -> number > 0 } != null
    }
        .thenBy { it.trackNumber?.takeIf { number -> number > 0 } ?: 0 }
        .thenBy { it.title.lowercase() }
        .thenBy(Track::id)
    return tracks
        .groupBy { it.discNumber?.takeIf { number -> number > 0 } }
        .map { (discNumber, discTracks) ->
            AlbumDiscSection(
                discNumber = discNumber,
                tracks = discTracks.sortedWith(comparator),
            )
        }
        .sortedWith(
            compareBy<AlbumDiscSection> { it.discNumber != null }
                .thenBy { it.discNumber ?: 0 },
        )
}

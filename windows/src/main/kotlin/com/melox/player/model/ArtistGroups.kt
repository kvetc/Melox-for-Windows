package com.melox.player.model

import java.util.Locale

const val UNKNOWN_ARTIST = "未知艺术家"

data class ArtistGroup(
    val key: String,
    val name: String,
    val tracks: List<Track>,
)

private val artistNameSeparator = Regex("""[，,、/&]+""")
private val whitespace = Regex("""\s+""")

fun splitArtistNames(artist: String?): List<String> = artist
    ?.split(artistNameSeparator)
    ?.map { it.trim().replace(whitespace, " ") }
    ?.filter(String::isNotEmpty)
    ?.distinctBy(::artistGroupKey)
    .orEmpty()

fun displayArtistName(artist: String?): String =
    splitArtistNames(artist).joinToString(" / ").ifEmpty { UNKNOWN_ARTIST }

fun artistGroupKey(artist: String?): String = artist
    ?.trim()
    ?.replace(whitespace, " ")
    ?.lowercase(Locale.ROOT)
    .orEmpty()

fun buildArtistGroups(tracks: List<Track>): List<ArtistGroup> {
    val names = linkedMapOf<String, String>()
    val groupedTracks = linkedMapOf<String, MutableList<Track>>()
    tracks.forEach { track ->
        splitArtistNames(track.artist).ifEmpty { listOf(UNKNOWN_ARTIST) }.forEach { name ->
            val key = artistGroupKey(name)
            names.putIfAbsent(key, name)
            groupedTracks.getOrPut(key) { mutableListOf() }.add(track)
        }
    }
    return groupedTracks.map { (key, artistTracks) ->
        ArtistGroup(
            key = key,
            name = names.getValue(key),
            tracks = artistTracks.distinctBy(Track::id),
        )
    }
}

fun participatingArtistGroups(track: Track, artistGroups: List<ArtistGroup>): List<ArtistGroup> {
    val groupsByKey = artistGroups.associateBy(ArtistGroup::key)
    return splitArtistNames(track.artist).mapNotNull { name -> groupsByKey[artistGroupKey(name)] }
}

fun Track.hasArtist(name: String): Boolean {
    val names = splitArtistNames(artist).ifEmpty { listOf(UNKNOWN_ARTIST) }
    return names.any { artistGroupKey(it) == artistGroupKey(name) }
}

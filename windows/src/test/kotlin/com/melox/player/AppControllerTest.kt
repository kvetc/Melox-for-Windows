package com.melox.player

import com.melox.player.library.LibraryStore
import com.melox.player.library.MusicScanner
import com.melox.player.model.Track
import com.melox.player.playback.AudioPlayer
import com.melox.player.playback.PlaybackMode
import com.melox.player.playback.PlaybackSessionStore
import com.melox.player.playback.PlaybackSnapshot
import com.melox.player.playback.PlaybackStatus
import com.melox.player.playback.SmartAutoMixPlan
import com.melox.player.playback.StoredPlaybackSession
import com.melox.player.settings.AppSettings
import com.melox.player.settings.SettingsStore
import com.melox.player.settings.TrackTransitionMode
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.jupiter.api.io.TempDir

class AppControllerTest {
    @TempDir
    lateinit var temporaryDirectory: Path

    private fun controller(
        tracks: List<Track> = emptyList(),
        session: StoredPlaybackSession? = null,
        configure: (AppSettings) -> AppSettings = { it },
        player: AudioPlayer = FakeAudioPlayer(),
    ): Pair<AppController, CoroutineScope> {
        val store = SettingsStore(temporaryDirectory)
        store.save(configure(AppSettings(musicFolder = temporaryDirectory, refreshLibraryOnStart = false)))
        LibraryStore(temporaryDirectory).save(tracks)
        PlaybackSessionStore(temporaryDirectory).save(session)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        return AppController(MusicScanner(), player, store, scope) to scope
    }

    private fun track(name: String) = Track.fallback(temporaryDirectory.resolve(name))

    @Test
    fun explorerSelectionQuotesTheCompleteFilePath() {
        val path = Path.of("C:/Music files/song,01.mp3")
        assertEquals("/select,\"C:\\Music files\\song,01.mp3\"", explorerSelectArgument(path))
    }

    @Test
    fun opensAndPlaysAnAudioFileOutsideTheLibrary() = runBlocking {
        val external = Files.write(temporaryDirectory.resolve("external.mp3"), byteArrayOf(0))
        val player = FakeAudioPlayer()
        val (controller, scope) = controller(player = player)
        try {
            controller.openFiles(listOf(external))
            val state = withTimeout(5_000) {
                controller.state.first { it.currentTrack?.path == external }
            }
            assertEquals(listOf(external), state.queue.map { it.path })
            assertEquals(external, player.lastPlayedPath)
        } finally {
            controller.close()
            scope.cancel()
        }
    }

    @Test
    fun detailNavigationCollapsesPlayer() {
        val (controller, scope) = controller()
        controller.setPlayerExpanded(true)
        controller.openArtist("artist")
        assertFalse(controller.state.value.playerExpanded)

        controller.setPlayerExpanded(true)
        controller.openTrackAlbum(track("song.mp3"))
        assertFalse(controller.state.value.playerExpanded)
        controller.close()
        scope.cancel()
    }

    @Test
    fun insertsTracksAtRequestedQueuePositions() {
        val (controller, scope) = controller()
        val first = track("first.mp3")
        val second = track("second.mp3")
        val third = track("third.mp3")
        val fourth = track("fourth.mp3")
        controller.play(first, listOf(first, second, third))

        controller.addToQueue(third, QueueInsertion.CURRENT_NEXT)
        assertEquals(listOf(first, third, second), controller.state.value.queue)
        assertEquals(1, controller.state.value.queue.indexOf(third))

        controller.addToQueue(fourth, QueueInsertion.LAST_INSERTED_NEXT)
        assertEquals(2, controller.state.value.queue.indexOf(fourth))

        controller.addToQueue(second, QueueInsertion.END)
        assertEquals(second, controller.state.value.queue.last())
        controller.close()
        scope.cancel()
    }

    @Test
    fun resolvesArtworkDirectionAcrossQueueBoundaries() {
        assertEquals(1, resolveTrackChangeDirection(2, 3, 5))
        assertEquals(-1, resolveTrackChangeDirection(3, 2, 5))
        assertEquals(1, resolveTrackChangeDirection(4, 0, 5))
        assertEquals(-1, resolveTrackChangeDirection(0, 4, 5))
        assertEquals(1, resolveTrackChangeDirection(-1, 0, 5))
        assertEquals(1, resolveTrackChangeDirection(2, 2, 5))
    }

    @Test
    fun collapsingPlayerClosesTrackActions() {
        val song = track("actions.mp3")
        val (controller, scope) = controller(listOf(song))
        controller.setPlayerExpanded(true)
        controller.openTrackActions(song)
        assertEquals(song, controller.state.value.actionTrack)
        controller.setPlayerExpanded(false)
        assertEquals(null, controller.state.value.actionTrack)
        assertTrue(!controller.state.value.queueExpanded)
        controller.close()
        scope.cancel()
    }

    @Test
    fun restoresScrollPositionsAndLibrarySection() {
        val (controller, scope) = controller()
        controller.saveScrollPosition("songs", 12, 34)
        controller.saveScrollPosition("library_albums", 5, 18)
        controller.setLibrarySection(LibraryShortcut.ARTISTS)

        assertEquals(ScrollPosition(12, 34), controller.scrollPosition("songs"))
        assertEquals(ScrollPosition(5, 18), controller.scrollPosition("library_albums"))
        assertEquals(ScrollPosition(), controller.scrollPosition("settings"))
        assertEquals(LibraryShortcut.ARTISTS, controller.state.value.librarySection)
        controller.close()
        scope.cancel()
    }

    @Test
    fun albumAndArtistDetailsForgetTheirScrollPositionsAfterExit() {
        val (controller, scope) = controller()
        controller.openDetail(DetailType.ALBUM, "Album")
        controller.saveScrollPosition("detail_ALBUM_Album_SONGS", 8, 30)
        controller.saveScrollPosition("detail_ALBUM_Album_RELATED", 3, 12)
        controller.closeDetail()
        assertEquals(ScrollPosition(), controller.scrollPosition("detail_ALBUM_Album_SONGS"))
        assertEquals(ScrollPosition(), controller.scrollPosition("detail_ALBUM_Album_RELATED"))

        controller.openDetail(DetailType.ARTIST, "Artist")
        controller.saveScrollPosition("detail_ARTIST_Artist_SONGS", 6, 20)
        controller.closeDetail()
        assertEquals(ScrollPosition(), controller.scrollPosition("detail_ARTIST_Artist_SONGS"))

        controller.openDetail(DetailType.FOLDER, "Folder")
        controller.saveScrollPosition("detail_FOLDER_Folder_SONGS", 4, 16)
        controller.closeDetail()
        assertEquals(ScrollPosition(4, 16), controller.scrollPosition("detail_FOLDER_Folder_SONGS"))
        controller.close()
        scope.cancel()
    }

    @Test
    fun librarySectionOnlySynchronizesAnExplicitLibraryShortcut() {
        val (controller, scope) = controller()
        controller.selectTab(MainTab.LIBRARY)
        controller.setLibrarySection(LibraryShortcut.ARTISTS)
        assertEquals(null, controller.state.value.selectedShortcut)
        assertEquals(LibraryShortcut.ARTISTS, controller.state.value.librarySection)

        controller.selectShortcut(LibraryShortcut.ALBUMS)
        controller.setLibrarySection(LibraryShortcut.FOLDERS)
        assertEquals(LibraryShortcut.FOLDERS, controller.state.value.selectedShortcut)
        assertEquals(LibraryShortcut.FOLDERS, controller.state.value.librarySection)

        controller.selectTab(MainTab.LIBRARY)
        controller.setLibrarySection(LibraryShortcut.ALBUMS)
        assertEquals(null, controller.state.value.selectedShortcut)
        assertEquals(LibraryShortcut.ALBUMS, controller.state.value.librarySection)
        controller.close()
        scope.cancel()
    }

    @Test
    fun returnsThroughNestedDetailsWithoutChangingSourcePage() {
        val (controller, scope) = controller()
        controller.selectShortcut(LibraryShortcut.ALBUMS)
        controller.saveScrollPosition("library_albums", 7, 23)

        controller.openDetail(DetailType.ALBUM, "Album")
        controller.setDetailTab(DetailRoute(DetailType.ALBUM, "Album"), 1)
        controller.openDetail(DetailType.ARTIST, "Artist")
        controller.openDetail(DetailType.ALBUM, "Related album")

        assertEquals(DetailRoute(DetailType.ALBUM, "Related album"), controller.state.value.detailRoute)
        assertEquals(LibraryShortcut.ALBUMS, controller.state.value.selectedShortcut)
        controller.closeDetail()
        assertEquals(DetailRoute(DetailType.ARTIST, "Artist"), controller.state.value.detailRoute)
        controller.closeDetail()
        assertEquals(DetailRoute(DetailType.ALBUM, "Album"), controller.state.value.detailRoute)
        assertEquals(1, controller.detailTab(DetailRoute(DetailType.ALBUM, "Album")))
        controller.closeDetail()
        assertEquals(null, controller.state.value.detailRoute)
        assertEquals(LibraryShortcut.ALBUMS, controller.state.value.selectedShortcut)
        assertEquals(ScrollPosition(7, 23), controller.scrollPosition("library_albums"))
        controller.close()
        scope.cancel()
    }

    @Test
    fun hiddenTracksAndFoldersAreFilteredWithoutLosingCachedTracks() {
        val visible = track("visible.mp3")
        val hiddenSong = track("hidden.mp3")
        val hiddenFolderTrack = track("folder/hidden.mp3")
        val settings = AppSettings(
            musicFolder = temporaryDirectory,
            hiddenTrackPaths = setOf(hiddenSong.id),
            hiddenFolderPaths = setOf(hiddenFolderTrack.path.parent.toString()),
        )
        assertEquals(listOf(visible), visibleMusicTracks(listOf(visible, hiddenSong, hiddenFolderTrack), settings))
    }

    @Test
    fun settingsPagesReturnThroughTheirOwnBackStack() {
        val (controller, scope) = controller()
        controller.setDefaultHome(MainTab.SONGS)
        assertEquals("SONGS", SettingsStore(temporaryDirectory).load().defaultHome)
        controller.openSettingsPage(SettingsPage.SCAN_MUSIC)
        controller.openSettingsPage(SettingsPage.HIDDEN_SONGS)
        assertEquals(SettingsPage.HIDDEN_SONGS, controller.state.value.settingsPage)
        controller.closeSettingsPage()
        assertEquals(SettingsPage.SCAN_MUSIC, controller.state.value.settingsPage)
        controller.closeSettingsPage()
        assertEquals(null, controller.state.value.settingsPage)
        controller.close()
        scope.cancel()
    }

    @Test
    fun hiddenSongCanBeRestoredAndPersisted() {
        val song = track("hidden.mp3")
        val (controller, scope) = controller(listOf(song))
        controller.hideTrack(song)
        assertTrue(controller.state.value.tracks.isEmpty())
        assertTrue(song.id in SettingsStore(temporaryDirectory).load().hiddenTrackPaths)

        controller.restoreHiddenTrack(song)
        assertEquals(listOf(song), controller.state.value.tracks)
        assertTrue(SettingsStore(temporaryDirectory).load().hiddenTrackPaths.isEmpty())
        controller.close()
        scope.cancel()
    }

    @Test
    fun hiddenFolderFiltersAndRestoresAllItsSongs() {
        val hiddenSong = track("folder/hidden.mp3")
        val otherSong = track("other/visible.mp3")
        val folder = hiddenSong.path.parent
        val (controller, scope) = controller(listOf(hiddenSong, otherSong))
        controller.hideFolder(folder)
        assertEquals(listOf(otherSong), controller.state.value.tracks)
        assertTrue(folder.toString() in SettingsStore(temporaryDirectory).load().hiddenFolderPaths)

        controller.restoreHiddenFolder(folder.toString())
        assertEquals(setOf(hiddenSong.id, otherSong.id), controller.state.value.tracks.mapTo(mutableSetOf(), Track::id))
        assertTrue(SettingsStore(temporaryDirectory).load().hiddenFolderPaths.isEmpty())
        controller.close()
        scope.cancel()
    }

    @Test
    fun sleepTimerCountsDownAndPausesPlayback() = runBlocking {
        val player = FakeAudioPlayer()
        val (controller, scope) = controller(player = player)
        controller.play(track("timer.mp3"))
        player.publish(PlaybackSnapshot(status = PlaybackStatus.PLAYING))
        controller.startSleepTimer(1)
        assertTrue(controller.state.value.sleepTimerRemainingSeconds > 0)
        withTimeout(3_000) {
            controller.state.first { it.sleepTimerRemainingSeconds == 0 }
        }
        assertEquals(1, player.pauseToggleCount)
        assertEquals(0, sleepTimerRemainingSeconds(0, 0))
        assertEquals(2, sleepTimerRemainingSeconds(2_000, 1))
        controller.close()
        scope.cancel()
        Unit
    }

    @Test
    fun sleepTimerAutoExtensionFinishesTheCurrentTrackBeforePausing() = runBlocking {
        val first = track("first.mp3").copy(durationMs = 4_000L)
        val second = track("second.mp3").copy(durationMs = 4_000L)
        val player = FakeAudioPlayer()
        val (controller, scope) = controller(listOf(first, second), player = player)
        controller.play(first, listOf(first, second))
        player.publish(PlaybackSnapshot(status = PlaybackStatus.PLAYING, positionMs = 3_000L, durationMs = 4_000L))
        controller.setAutoExtendSleepTimer(true)
        controller.startSleepTimer(1)

        withTimeout(3_000) {
            controller.state.first { it.sleepTimerExtending }
        }
        assertEquals(0, player.pauseToggleCount)
        assertTrue(controller.state.value.sleepTimerExtensionSeconds > 0)
        assertEquals(1, SettingsStore(temporaryDirectory).load().sleepTimerSeconds)
        assertTrue(SettingsStore(temporaryDirectory).load().autoExtendSleepTimer)
        assertEquals(1, sleepTimerExtensionSeconds(4_000L, 3_000L, 1f))
        assertEquals(1, sleepTimerExtensionSeconds(4_000L, 3_500L, 0.5f))

        player.publish(PlaybackSnapshot(status = PlaybackStatus.ENDED, positionMs = 4_000L, durationMs = 4_000L))
        assertEquals(second, controller.state.value.currentTrack)
        assertTrue(!controller.state.value.sleepTimerExtending)
        player.publish(PlaybackSnapshot(status = PlaybackStatus.PLAYING, positionMs = 0L, durationMs = 4_000L))
        assertEquals(1, player.pauseToggleCount)
        controller.close()
        scope.cancel()
        Unit
    }

    @Test
    fun autoPlayRestoresTheSavedTrackQueueAndPosition() {
        val first = track("first.mp3")
        val second = track("second.mp3").copy(durationMs = 60_000L)
        val player = FakeAudioPlayer()
        val session = StoredPlaybackSession(listOf(first.id, second.id), second.id, 12_000L)
        val (controller, scope) = controller(
            tracks = listOf(first, second),
            session = session,
            configure = { it.copy(autoPlayOnStart = true) },
            player = player,
        )

        assertEquals(listOf(first, second), controller.state.value.queue)
        assertEquals(second, controller.state.value.currentTrack)
        assertEquals(12_000L, player.lastStartPositionMs)
        assertEquals(second.path, player.lastPlayedPath)
        controller.close()
        scope.cancel()
    }

    @Test
    fun startupFromBeginningOverridesTheSavedPosition() {
        val song = track("song.mp3").copy(durationMs = 60_000L)
        val player = FakeAudioPlayer()
        val (controller, scope) = controller(
            tracks = listOf(song),
            session = StoredPlaybackSession(listOf(song.id), song.id, 12_000L),
            configure = { it.copy(autoPlayOnStart = true, startPlaybackFromBeginning = true) },
            player = player,
        )

        assertEquals(0L, player.lastStartPositionMs)
        assertEquals(song.path, player.lastPlayedPath)
        controller.close()
        scope.cancel()
    }

    @Test
    fun previousTrackRestartSettingUsesFiveSeconds() {
        val first = track("first.mp3")
        val second = track("second.mp3")
        val player = FakeAudioPlayer()
        val (controller, scope) = controller(listOf(first, second), player = player)
        controller.play(second, listOf(first, second))
        player.setPosition(6_000L)
        controller.previous()
        assertEquals(first, controller.state.value.currentTrack)

        controller.play(second, listOf(first, second))
        controller.setPreviousTrackRestarts(true)
        player.setPosition(6_000L)
        controller.previous()
        assertEquals(second, controller.state.value.currentTrack)
        assertEquals(0L, player.lastSeekPositionMs)

        player.setPosition(4_000L)
        controller.previous()
        assertEquals(first, controller.state.value.currentTrack)
        controller.close()
        scope.cancel()
    }

    @Test
    fun keyboardSeekOffsetsAreClampedToTrackBounds() {
        val song = track("keyboard.mp3").copy(durationMs = 10_000L)
        val player = FakeAudioPlayer()
        val (controller, scope) = controller(listOf(song), player = player)
        controller.play(song)
        player.publish(PlaybackSnapshot(status = PlaybackStatus.PLAYING, positionMs = 2_000L, durationMs = 10_000L))
        controller.seekBy(-5_000L)
        assertEquals(0L, player.lastSeekPositionMs)
        controller.seekBy(7_000L)
        assertEquals(7_000L, player.lastSeekPositionMs)
        controller.seekBy(5_000L)
        assertEquals(10_000L, player.lastSeekPositionMs)
        controller.close()
        scope.cancel()
    }

    @Test
    fun audioSettingsControlPlaybackAndCrossfadeStartsNearTheEnd() {
        val first = track("first.mp3")
        val second = track("second.mp3")
        val player = FakeAudioPlayer()
        val (controller, scope) = controller(listOf(first, second), player = player)
        controller.setPlaybackSpeed(1.55f)
        controller.setPlaybackPauseFade(false)
        controller.setTrackTransitionMode(TrackTransitionMode.CROSSFADE)
        controller.setCrossfadeSeconds(4)
        assertEquals(1.55f, player.appliedPlaybackSpeed)
        assertEquals(false, player.appliedPauseFadeEnabled)
        assertEquals(1.55f, SettingsStore(temporaryDirectory).load().playbackSpeed)

        controller.play(first, listOf(first, second))
        player.publish(PlaybackSnapshot(status = PlaybackStatus.PLAYING, positionMs = 6_000L, durationMs = 10_000L))
        assertEquals(second, controller.state.value.currentTrack)
        assertEquals(second.path, player.lastCrossfadePath)
        assertEquals(4, player.lastCrossfadeSeconds)
        player.publish(PlaybackSnapshot(status = PlaybackStatus.PLAYING, positionMs = 0L, durationMs = 10_000L))
        controller.play(first, listOf(first, second))
        assertEquals(first.path, player.lastCrossfadePath)
        controller.close()
        scope.cancel()
    }

    @Test
    fun playbackModeCyclesAndControlsTrackCompletion() {
        val first = track("first.mp3")
        val second = track("second.mp3")
        val player = FakeAudioPlayer()
        val (controller, scope) = controller(listOf(first, second), player = player)
        controller.play(second, listOf(first, second))
        player.publish(PlaybackSnapshot(status = PlaybackStatus.ENDED))
        assertEquals(first, controller.state.value.currentTrack)

        controller.cyclePlaybackMode()
        assertEquals(PlaybackMode.REPEAT_ONE, controller.state.value.playbackMode)
        player.publish(PlaybackSnapshot(status = PlaybackStatus.PLAYING))
        player.publish(PlaybackSnapshot(status = PlaybackStatus.ENDED))
        assertEquals(first, controller.state.value.currentTrack)

        controller.cyclePlaybackMode()
        assertEquals(PlaybackMode.RANDOM, controller.state.value.playbackMode)
        controller.next()
        assertEquals(second, controller.state.value.currentTrack)
        controller.cyclePlaybackMode()
        assertEquals(PlaybackMode.ORDER, controller.state.value.playbackMode)
        assertEquals(PlaybackMode.ORDER, PlaybackSessionStore(temporaryDirectory).load()?.playbackMode)
        controller.close()
        scope.cancel()
    }

    @Test
    fun randomQueueSurvivesNavigationAndRestartWithoutReshuffling() {
        val tracks = (1..8).map { track("track-$it.mp3") }
        val (controller, scope) = controller(tracks)
        controller.play(tracks.first(), tracks)
        controller.cyclePlaybackMode()
        controller.cyclePlaybackMode()
        assertEquals(PlaybackMode.RANDOM, controller.state.value.playbackMode)
        val shuffled = controller.state.value.queue
        assertEquals(tracks.first(), shuffled.first())
        assertEquals(tracks.map(Track::id).toSet(), shuffled.map(Track::id).toSet())

        controller.next()
        assertEquals(shuffled, controller.state.value.queue)
        assertEquals(shuffled[1], controller.state.value.currentTrack)
        controller.previous()
        assertEquals(shuffled, controller.state.value.queue)
        controller.playQueueItem(shuffled[3])
        assertEquals(shuffled, controller.state.value.queue)
        assertEquals(shuffled[3], controller.state.value.currentTrack)
        val saved = PlaybackSessionStore(temporaryDirectory).load()
        assertEquals(shuffled.map(Track::id), saved?.queuePaths)
        controller.close()
        scope.cancel()

        val (restored, restoredScope) = controller(tracks, session = saved)
        assertEquals(shuffled, restored.state.value.queue)
        assertEquals(shuffled[3], restored.state.value.currentTrack)
        assertEquals(PlaybackMode.RANDOM, restored.state.value.playbackMode)
        restored.play(tracks[2], tracks)
        assertEquals(tracks[2], restored.state.value.queue.first())
        restored.shufflePlay()
        assertEquals(PlaybackMode.RANDOM, restored.state.value.playbackMode)
        assertEquals(restored.state.value.currentTrack, restored.state.value.queue.first())
        restored.close()
        restoredScope.cancel()
    }

    @Test
    fun playingSearchResultKeepsSearchOpen() {
        val song = track("search-result.mp3")
        val (controller, scope) = controller(listOf(song))
        controller.openSearch()
        controller.setSearchQuery("search")

        controller.play(song, listOf(song))

        assertEquals(song, controller.state.value.currentTrack)
        assertTrue(controller.state.value.searchActive)
        assertEquals("search", controller.state.value.searchQuery)
        controller.close()
        scope.cancel()
    }

    @Test
    fun addsOnlyTheSelectedNestedAbsoluteFolder() {
        val selected = Files.createDirectories(temporaryDirectory.resolve("Music/Albums/Selected"))
        val (controller, scope) = controller()

        controller.addCustomMusicFolder(selected)

        val expected = listOf(selected.toAbsolutePath().normalize())
        assertEquals(expected, controller.state.value.settings.customMusicFolders)
        assertEquals(expected, SettingsStore(temporaryDirectory).load().customMusicFolders)
        controller.close()
        scope.cancel()
    }

    @Test
    fun removingMainFolderPromotesFirstCustomFolderWithoutDuplicates() = runBlocking {
        val main = Files.createDirectories(temporaryDirectory.resolve("Main"))
        val first = Files.createDirectories(temporaryDirectory.resolve("First"))
        val second = Files.createDirectories(temporaryDirectory.resolve("Second"))
        val (controller, scope) = controller(
            configure = {
                it.copy(
                    musicFolder = main,
                    customMusicFolders = listOf(first, second, main, first),
                )
            },
        )

        controller.removeMusicFolder(main)

        val settings = controller.state.value.settings
        assertEquals(first, settings.musicFolder)
        assertEquals(listOf(second), settings.customMusicFolders)
        assertEquals(listOf(first, second), listOf(settings.musicFolder) + settings.customMusicFolders)
        assertEquals(first, SettingsStore(temporaryDirectory).load().musicFolder)
        assertEquals(listOf(second), SettingsStore(temporaryDirectory).load().customMusicFolders)
        withTimeout(5_000) { controller.state.first { !it.isScanning } }
        controller.close()
        scope.cancel()
    }

    @Test
    fun removingCustomFolderKeepsMainFolder() {
        val main = Files.createDirectories(temporaryDirectory.resolve("Main"))
        val first = Files.createDirectories(temporaryDirectory.resolve("First"))
        val second = Files.createDirectories(temporaryDirectory.resolve("Second"))
        val (controller, scope) = controller(
            configure = { it.copy(musicFolder = main, customMusicFolders = listOf(first, second)) },
        )

        controller.removeMusicFolder(second)

        assertEquals(main, controller.state.value.settings.musicFolder)
        assertEquals(listOf(first), controller.state.value.settings.customMusicFolders)
        controller.close()
        scope.cancel()
    }

    @Test
    fun smartTransitionKeepsCurrentTrackUntilTheDeckHandoff() {
        val first = track("smart-first.mp3")
        val second = track("smart-second.mp3")
        var pendingHandoff: (() -> Unit)? = null
        val player = object : AudioPlayer by FakeAudioPlayer() {
            override fun smartTransitionTo(
                path: Path,
                plan: SmartAutoMixPlan,
                durationMs: Long,
                gainMultiplier: Float,
                publishSmartTransition: Boolean,
                onHandoff: () -> Unit,
            ) {
                pendingHandoff = onHandoff
            }
        }
        val (controller, scope) = controller(
            tracks = listOf(first, second),
            configure = { it.copy(trackTransitionMode = TrackTransitionMode.SMART) },
            player = player,
        )
        controller.play(first, listOf(first, second))
        val iteration = controller.state.value.playbackIteration
        val plan = SmartAutoMixPlan(0L, 0L, 3_000L, 1f, 1f, 0.8)

        controller.play(second, listOf(first, second), smartPlan = plan, smartDurationMs = 3_000L)

        assertEquals(first, controller.state.value.currentTrack)
        assertEquals(iteration, controller.state.value.playbackIteration)
        pendingHandoff!!.invoke()
        assertEquals(second, controller.state.value.currentTrack)
        assertEquals(iteration + 1, controller.state.value.playbackIteration)
        controller.close()
        scope.cancel()
    }

    @Test
    fun createsPlaylistsWithoutDuplicateTracks() {
        val (controller, scope) = controller()
        val first = track("first.mp3")
        val second = track("second.mp3")
        controller.createUserPlaylist("Test", first)
        val playlist = controller.state.value.userPlaylists.single()
        controller.addToUserPlaylist(playlist, second)
        controller.addToUserPlaylist(playlist, second)

        assertEquals(listOf(first, second), controller.state.value.userPlaylists.single().tracks)
        controller.hideTrack(first)
        assertEquals(listOf(second), controller.state.value.userPlaylists.single().tracks)
        assertTrue(controller.state.value.tracks.none { it.id == first.id })
        controller.close()
        scope.cancel()
    }
}

private class FakeAudioPlayer : AudioPlayer {
    private val mutableState = MutableStateFlow(PlaybackSnapshot())
    override val state: StateFlow<PlaybackSnapshot> = mutableState.asStateFlow()
    var lastPlayedPath: Path? = null
    var lastStartPositionMs = 0L
    var lastSeekPositionMs = 0L
    var lastCrossfadePath: Path? = null
    var lastCrossfadeSeconds = 0
    var appliedPlaybackSpeed = 1f
    var appliedPauseFadeEnabled = true
    var pauseToggleCount = 0

    override fun play(path: Path) {
        lastPlayedPath = path
        if (mutableState.value.positionMs != 0L) setPosition(0L)
    }

    override fun play(path: Path, startPositionMs: Long, gainMultiplier: Float) {
        lastStartPositionMs = startPositionMs
        play(path)
    }

    override fun crossfadeTo(path: Path, durationSeconds: Int, gainMultiplier: Float) {
        lastCrossfadePath = path
        lastCrossfadeSeconds = durationSeconds
        play(path, 0L, gainMultiplier)
    }

    override fun togglePause() {
        pauseToggleCount++
    }

    override fun stop() = Unit

    override fun seekTo(positionMs: Long) {
        lastSeekPositionMs = positionMs
        setPosition(positionMs)
    }

    override fun setVolume(volume: Int) = Unit

    override fun setPlaybackSpeed(speed: Float) {
        appliedPlaybackSpeed = speed
    }

    override fun setPauseFadeEnabled(enabled: Boolean) {
        appliedPauseFadeEnabled = enabled
    }

    fun setPosition(positionMs: Long) {
        mutableState.value = mutableState.value.copy(positionMs = positionMs)
    }

    fun publish(snapshot: PlaybackSnapshot) {
        mutableState.value = snapshot
    }

    override fun close() = Unit
}

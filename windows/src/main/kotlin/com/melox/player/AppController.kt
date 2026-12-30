package com.melox.player

import com.melox.player.backup.BackupManager
import com.melox.player.data.repository.LyricsRepository
import com.melox.player.data.repository.LyricsRequest
import com.melox.player.library.LibraryStore
import com.melox.player.library.MusicScanner
import com.melox.player.model.Track
import com.melox.player.model.LyricsUiState
import com.melox.player.model.LyricsFormatPriority
import com.melox.player.model.LyricsSourcePriority
import com.melox.player.model.buildArtistGroups
import com.melox.player.model.displayArtistName
import com.melox.player.model.participatingArtistGroups
import com.melox.player.playback.AudioPlayer
import com.melox.player.playback.BeatNetAutoMixAnalyzer
import com.melox.player.playback.SmartAutoMixPlan
import com.melox.player.playback.VlcBeatNetAudioDecoder
import com.melox.player.playback.smartOverlapDurationMs
import com.melox.player.playback.PlaybackMode
import com.melox.player.playback.PlaybackSessionStore
import com.melox.player.playback.PlaybackSnapshot
import com.melox.player.playback.PlaybackStatus
import com.melox.player.playback.StoredPlaybackSession
import com.melox.player.playback.nextPlaybackMode
import com.melox.player.playback.replayGainMultiplier
import com.melox.player.playlist.PlaylistFileFormat
import com.melox.player.playlist.PlaylistFileManager
import com.melox.player.playlist.PlaylistStore
import com.melox.player.settings.AppSettings
import com.melox.player.settings.CloseWindowAction
import com.melox.player.settings.PlaybackBackgroundStyle
import com.melox.player.settings.PlaybackColorStyle
import com.melox.player.settings.SettingsStore
import com.melox.player.settings.ThemeMode
import com.melox.player.settings.TrackTransitionMode
import com.melox.player.settings.normalizeCrossfadeSeconds
import com.melox.player.settings.normalizePlaybackSpeed
import java.io.Closeable
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.imageio.ImageIO
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MainTab(val title: String) { HOME("首页"), SONGS("歌曲"), LIBRARY("音乐库"), SETTINGS("设置") }
enum class SettingsPage(val title: String) {
    APPEARANCE("外观"),
    LYRICS("歌词"),
    SHORTCUTS("快捷键"),
    LYRICS_INTERFACE("歌词界面"),
    DESKTOP_LYRICS("桌面歌词"),
    SCAN_MUSIC("扫描音乐"),
    AUDIO_OUTPUT("音频输出"),
    PLAYBACK_BEHAVIOR("播放行为"),
    BACKUP("备份与恢复"),
    LABORATORY("实验室"),
    ABOUT("关于应用"),
    THIRD_PARTY("开放源代码许可"),
    HIDDEN_FOLDERS("被隐藏的文件夹"),
    HIDDEN_SONGS("被隐藏的歌曲"),
    SPONSOR("赞助支持"),
}
enum class LibraryShortcut(val title: String) { PLAYLISTS("歌单"), ALBUMS("专辑"), ARTISTS("艺术家"), FOLDERS("文件夹") }
enum class QueueInsertion { CURRENT_NEXT, LAST_INSERTED_NEXT, END }
enum class MusicSortField(val title: String) {
    TITLE("标题"),
    ARTIST("艺术家"),
    FILE_NAME("文件名"),
    FILE_SIZE("文件大小"),
    DATE_ADDED("添加时间"),
    DATE_MODIFIED("修改时间"),
    DURATION("时长"),
}
data class MusicSortConfig(val field: MusicSortField = MusicSortField.TITLE, val descending: Boolean = false)
enum class AlbumSortField(val title: String) { ALBUM("专辑名"), ALBUM_ARTIST("专辑艺术家"), SONG_COUNT("歌曲数"), YEAR("年份") }
enum class ArtistSortField(val title: String) { NAME("名称"), SONG_COUNT("歌曲数"), ALBUM_COUNT("专辑数") }
enum class FolderSortField(val title: String) { NAME("名称"), SONG_COUNT("歌曲数") }
data class AlbumSortConfig(val field: AlbumSortField = AlbumSortField.ALBUM, val descending: Boolean = false)
data class ArtistSortConfig(val field: ArtistSortField = ArtistSortField.NAME, val descending: Boolean = false)
data class FolderSortConfig(val field: FolderSortField = FolderSortField.NAME, val descending: Boolean = false)
enum class PlaylistSortField(val title: String) {
    CUSTOM("自定义"),
    TITLE("标题"),
    DATE_ADDED("添加时间"),
    DATE_MODIFIED("修改时间"),
    FILE_NAME("文件名"),
    FILE_SIZE("文件大小"),
    DURATION("时长"),
}
data class PlaylistSortConfig(val field: PlaylistSortField = PlaylistSortField.CUSTOM, val descending: Boolean = false)
data class UserPlaylist(
    val name: String,
    val tracks: List<Track>,
    val id: String = name,
    val customCover: Path? = null,
)
data class ScrollPosition(val index: Int = 0, val offset: Int = 0)
enum class DetailType { ALBUM, ARTIST, FOLDER, PLAYLIST }
data class DetailRoute(val type: DetailType, val key: String)

internal fun sleepTimerRemainingSeconds(deadlineMs: Long, nowMs: Long): Int =
    ((deadlineMs - nowMs + 999L) / 1000L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

internal fun sleepTimerExtensionSeconds(durationMs: Long, positionMs: Long, playbackSpeed: Float): Int {
    if (durationMs <= positionMs || !playbackSpeed.isFinite() || playbackSpeed <= 0f) return 0
    return kotlin.math.ceil((durationMs - positionMs) / playbackSpeed.toDouble() / 1_000.0)
        .toInt().coerceAtLeast(0)
}

internal fun explorerSelectArgument(path: Path): String =
    "/select,\"${path.toAbsolutePath().normalize()}\""

internal fun resolveTrackChangeDirection(previousIndex: Int, nextIndex: Int, queueSize: Int): Int = when {
    previousIndex < 0 || nextIndex < 0 || previousIndex == nextIndex -> 1
    queueSize > 2 && previousIndex == 0 && nextIndex == queueSize - 1 -> -1
    previousIndex == queueSize - 1 && nextIndex == 0 -> 1
    nextIndex < previousIndex -> -1
    else -> 1
}

data class AppUiState(
    val settings: AppSettings,
    val allTracks: List<Track> = emptyList(),
    val tracks: List<Track> = emptyList(),
    val queue: List<Track> = emptyList(),
    val currentTrack: Track? = null,
    val trackChangeDirection: Int = 1,
    val playback: PlaybackSnapshot = PlaybackSnapshot(),
    val playbackIteration: Long = 0L,
    val positionDiscontinuityRevision: Long = 0L,
    val positionUpdateElapsedRealtimeMs: Long = 0L,
    val lyrics: LyricsUiState = LyricsUiState.Unavailable,
    val sleepTimerRemainingSeconds: Int = 0,
    val sleepTimerExtending: Boolean = false,
    val sleepTimerExtensionSeconds: Int = 0,
    val playbackMode: PlaybackMode = PlaybackMode.ORDER,
    val selectedTab: MainTab = MainTab.HOME,
    val selectedShortcut: LibraryShortcut? = null,
    val searchQuery: String = "",
    val isScanning: Boolean = false,
    val scanError: String? = null,
    val playerExpanded: Boolean = false,
    val queueExpanded: Boolean = false,
    val searchActive: Boolean = false,
    val searchTransitionActive: Boolean = false,
    val actionTrack: Track? = null,
    val actionTrackSongInfo: Boolean = false,
    val artistSelectionTrack: Track? = null,
    val playlistSecondary: Boolean = false,
    val userPlaylists: List<UserPlaylist> = emptyList(),
    val sortConfig: MusicSortConfig = MusicSortConfig(),
    val albumSortConfig: AlbumSortConfig = AlbumSortConfig(),
    val artistSortConfig: ArtistSortConfig = ArtistSortConfig(),
    val folderSortConfig: FolderSortConfig = FolderSortConfig(),
    val playlistSortConfig: PlaylistSortConfig = PlaylistSortConfig(),
    val librarySection: LibraryShortcut = LibraryShortcut.ALBUMS,
    val detailRoute: DetailRoute? = null,
    val detailBackStack: List<DetailRoute> = emptyList(),
    val settingsPage: SettingsPage? = null,
    val settingsBackStack: List<SettingsPage> = emptyList(),
)

private inline fun <reified T : Enum<T>> enumValue(name: String, default: T): T =
    runCatching { enumValueOf<T>(name) }.getOrDefault(default)

internal fun visibleMusicTracks(tracks: List<Track>, settings: AppSettings): List<Track> =
    tracks.filterNot { isTrackHiddenBySettings(it, settings) }

private fun isTrackHiddenBySettings(track: Track, settings: AppSettings): Boolean {
    if (track.id in settings.hiddenTrackPaths) return true
    val path = track.id.lowercase()
    return settings.hiddenFolderPaths.any { folder ->
        val normalized = folder.trimEnd('/', '\\').lowercase()
        path == normalized || path.startsWith("$normalized\\")
    }
}

class AppController(
    private val scanner: MusicScanner,
    private val player: AudioPlayer,
    private val settingsStore: SettingsStore,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : Closeable {
    private val initialSettings = settingsStore.load()
    private val playlistStore = PlaylistStore(settingsStore.directory)
    private val libraryStore = LibraryStore(settingsStore.directory)
    private val cachedTracks = libraryStore.load()
    private val sessionStore = PlaybackSessionStore(settingsStore.directory)
    private val lyricsRepository = LyricsRepository()
    private val savedSession = sessionStore.load()
    private val tracksByPath = cachedTracks.associateBy(Track::id)
    private val restoredQueue = savedSession?.queuePaths?.mapNotNull(tracksByPath::get)
        ?.let { visibleMusicTracks(it, initialSettings) }.orEmpty()
    private val restoredTrack = savedSession?.currentTrackPath?.let(tracksByPath::get)
        ?.takeUnless { isTrackHiddenBySettings(it, initialSettings) }
    private val restoredPosition = when {
        initialSettings.startPlaybackFromBeginning -> 0L
        savedSession == null -> 0L
        restoredTrack != null && restoredTrack.durationMs > 0L && savedSession.positionMs >= restoredTrack.durationMs -> 0L
        else -> savedSession.positionMs
    }
    private var sourceQueue = savedSession?.sourceQueuePaths?.mapNotNull(tracksByPath::get)
        ?.let { visibleMusicTracks(it, initialSettings) }
        ?.ifEmpty { restoredQueue }
        ?: restoredQueue
    private val mutableState = MutableStateFlow(
        AppUiState(
            settings = initialSettings,
            allTracks = cachedTracks,
            tracks = visibleMusicTracks(cachedTracks, initialSettings),
            queue = restoredQueue,
            currentTrack = restoredTrack,
            selectedTab = runCatching { MainTab.valueOf(initialSettings.defaultHome) }.getOrDefault(MainTab.HOME),
            playback = player.state.value.copy(
                positionMs = restoredPosition,
                durationMs = restoredTrack?.durationMs ?: 0L,
            ),
            playbackMode = savedSession?.playbackMode ?: PlaybackMode.ORDER,
            sortConfig = MusicSortConfig(
                field = enumValue(initialSettings.musicSortField, MusicSortField.TITLE),
                descending = initialSettings.musicSortDescending,
            ),
            albumSortConfig = AlbumSortConfig(
                field = enumValue(initialSettings.albumSortField, AlbumSortField.ALBUM),
                descending = initialSettings.albumSortDescending,
            ),
            artistSortConfig = ArtistSortConfig(
                field = enumValue(initialSettings.artistSortField, ArtistSortField.NAME),
                descending = initialSettings.artistSortDescending,
            ),
            folderSortConfig = FolderSortConfig(
                field = enumValue(initialSettings.folderSortField, FolderSortField.NAME),
                descending = initialSettings.folderSortDescending,
            ),
            playlistSortConfig = PlaylistSortConfig(
                field = enumValue(initialSettings.playlistSortField, PlaylistSortField.CUSTOM),
                descending = initialSettings.playlistSortDescending,
            ),
            userPlaylists = playlistStore.load(),
        ),
    )
    val state: StateFlow<AppUiState> = mutableState.asStateFlow()
    private var scanJob: Job? = null
    private var lastInsertedIndex: Int? = null
    internal val homeRecommendationSeed = kotlin.random.Random.Default.nextInt()
    private val scrollPositions = mutableMapOf<String, ScrollPosition>()
    private val detailTabs = mutableMapOf<DetailRoute, Int>()
    private var crossfadeTriggeredFor: String? = null
    private var smartDecoder: VlcBeatNetAudioDecoder? = null
    private var smartAnalyzer: BeatNetAutoMixAnalyzer? = null
    private var smartAnalysisJob: Job? = null
    private var smartAnalysisKey: String? = null
    private var smartAnalysisFinished = false
    private var smartPlan: SmartAutoMixPlan? = null
    private var smartPlanKey: String? = null
    private var smartPreparedKey: String? = null
    private var lastSessionSaveMs = 0L
    private var sleepTimerJob: Job? = null
    private var lyricsJob: Job? = null
    private var pauseAfterExtendedTimer = false

    init {
        player.setVolume(initialSettings.volume)
        player.setPlaybackSpeed(initialSettings.playbackSpeed)
        player.setPauseFadeEnabled(initialSettings.playbackPauseFade)
        scope.launch {
            var previousStatus = PlaybackStatus.IDLE
            player.state.collect { playback ->
                if (mutableState.value.sleepTimerExtending && playback.status == PlaybackStatus.PAUSED) {
                    cancelSleepTimer()
                }
                val pauseExtendedTrack = pauseAfterExtendedTimer && playback.status == PlaybackStatus.PLAYING
                if (pauseExtendedTrack) pauseAfterExtendedTimer = false
                mutableState.update {
                    it.copy(
                        playback = playback,
                        positionUpdateElapsedRealtimeMs = System.nanoTime() / 1_000_000L,
                    )
                }
                if (pauseExtendedTrack) player.togglePause()
                val now = System.currentTimeMillis()
                if (mutableState.value.currentTrack != null &&
                    (now - lastSessionSaveMs >= 2_000L || playback.status == PlaybackStatus.PAUSED && previousStatus == PlaybackStatus.PLAYING)
                ) {
                    persistPlaybackSession(playback.positionMs)
                }
                if (playback.status == PlaybackStatus.PLAYING) {
                    maybeSmartTransition(playback)
                    maybeCrossfade(playback)
                }
                if (playback.status == PlaybackStatus.ENDED && previousStatus != PlaybackStatus.ENDED) {
                    val current = mutableState.value
                    val extendedTimerEnded = current.sleepTimerExtending
                    if (extendedTimerEnded) {
                        pauseAfterExtendedTimer = true
                        clearSleepTimerState()
                    }
                    if (!extendedTimerEnded && current.playbackMode == PlaybackMode.REPEAT_ONE && current.currentTrack != null) {
                        play(current.currentTrack, current.queue, preserveQueue = true)
                    } else {
                        nextTrack(false)
                    }
                }
                previousStatus = playback.status
            }
        }
        if (initialSettings.refreshLibraryOnStart) scan()
        if (initialSettings.autoPlayOnStart && restoredTrack != null) {
            play(restoredTrack, restoredQueue.ifEmpty { listOf(restoredTrack) }, restoredPosition, preserveQueue = true)
        } else {
            restoredTrack?.let(::loadLyrics)
        }
    }

    private fun loadLyrics(track: Track, refresh: Boolean = false) {
        lyricsJob?.cancel()
        mutableState.update { it.copy(lyrics = LyricsUiState.Loading) }
        val settings = mutableState.value.settings
        val request = LyricsRequest.from(track, settings.lyricsSourcePriority, settings.lyricsFormatPriority)
        lyricsJob = scope.launch {
            val loaded = runCatching { lyricsRepository.loadForPlayback(request, refresh) }.getOrNull()
            mutableState.update { current ->
                if (current.currentTrack?.id != track.id) return@update current
                current.copy(
                    lyrics = loaded?.let { LyricsUiState.Available(it, track.id) } ?: LyricsUiState.Unavailable,
                )
            }
        }
    }

    fun setLyricsSourcePriority(priority: LyricsSourcePriority) {
        updateSettings(mutableState.value.settings.copy(lyricsSourcePriority = priority))
        mutableState.value.currentTrack?.let { loadLyrics(it, refresh = true) }
    }

    fun setLyricsFormatPriority(priority: LyricsFormatPriority) {
        updateSettings(mutableState.value.settings.copy(lyricsFormatPriority = priority))
        mutableState.value.currentTrack?.let { loadLyrics(it, refresh = true) }
    }

    fun selectTab(tab: MainTab) {
        mutableState.update {
            it.copy(
                selectedTab = tab,
                selectedShortcut = null,
                searchQuery = "",
                queueExpanded = false,
                searchActive = false,
                playlistSecondary = false,
                detailRoute = null,
                detailBackStack = emptyList(),
                settingsPage = null,
                settingsBackStack = emptyList(),
            )
        }
    }

    fun openSettingsPage(page: SettingsPage) {
        mutableState.update { current ->
            current.copy(
                settingsPage = page,
                settingsBackStack = buildList {
                    addAll(current.settingsBackStack)
                    current.settingsPage?.let(::add)
                },
            )
        }
    }

    fun closeSettingsPage() {
        mutableState.update { current ->
            current.copy(
                settingsPage = current.settingsBackStack.lastOrNull(),
                settingsBackStack = current.settingsBackStack.dropLast(1),
            )
        }
    }

    fun setDefaultHome(tab: MainTab) {
        if (tab !in listOf(MainTab.HOME, MainTab.SONGS, MainTab.LIBRARY)) return
        updateSettings(mutableState.value.settings.copy(defaultHome = tab.name))
    }

    fun setReplayGainEnabled(enabled: Boolean) {
        updateSettings(mutableState.value.settings.copy(replayGainEnabled = enabled))
    }

    fun setPlaybackPauseFade(enabled: Boolean) {
        updateSettings(mutableState.value.settings.copy(playbackPauseFade = enabled))
        player.setPauseFadeEnabled(enabled)
    }

    fun setTrackTransitionMode(mode: TrackTransitionMode) {
        crossfadeTriggeredFor = null
        resetSmartAnalysis()
        player.cancelTransition()
        updateSettings(mutableState.value.settings.copy(trackTransitionMode = mode))
    }

    fun setCrossfadeSeconds(seconds: Int) {
        updateSettings(mutableState.value.settings.copy(crossfadeSeconds = normalizeCrossfadeSeconds(seconds)))
    }

    fun setSmartTransitionOnRepeatOne(enabled: Boolean) {
        resetSmartAnalysis()
        player.cancelTransition()
        updateSettings(mutableState.value.settings.copy(smartTransitionOnRepeatOne = enabled))
    }

    fun updateAudioTransitionSettings(settings: AppSettings) {
        val current = mutableState.value.settings
        if (current.trackTransitionMode != settings.trackTransitionMode ||
            current.smartTransitionOnRepeatOne != settings.smartTransitionOnRepeatOne
        ) {
            crossfadeTriggeredFor = null
            resetSmartAnalysis()
            player.cancelTransition()
        }
        if (current.playbackPauseFade != settings.playbackPauseFade) {
            player.setPauseFadeEnabled(settings.playbackPauseFade)
        }
        updateSettings(settings)
    }

    fun setPlaybackSpeed(speed: Float) {
        val normalized = normalizePlaybackSpeed(speed)
        updateSettings(mutableState.value.settings.copy(playbackSpeed = normalized))
        player.setPlaybackSpeed(normalized)
    }

    fun setAutoPlayOnStart(enabled: Boolean) {
        updateSettings(mutableState.value.settings.copy(autoPlayOnStart = enabled))
    }

    fun setPreviousTrackRestarts(enabled: Boolean) {
        updateSettings(mutableState.value.settings.copy(previousTrackRestarts = enabled))
    }

    fun setStartPlaybackFromBeginning(enabled: Boolean) {
        updateSettings(mutableState.value.settings.copy(startPlaybackFromBeginning = enabled))
    }

    fun startSleepTimer(seconds: Int) {
        sleepTimerJob?.cancel()
        pauseAfterExtendedTimer = false
        if (seconds !in 1..86_399) {
            clearSleepTimerState()
            return
        }
        setSleepTimerSeconds(seconds)
        val deadline = System.currentTimeMillis() + seconds * 1_000L
        mutableState.update {
            it.copy(
                sleepTimerRemainingSeconds = seconds,
                sleepTimerExtending = false,
                sleepTimerExtensionSeconds = 0,
            )
        }
        val job = scope.launch {
            while (isActive) {
                val remaining = sleepTimerRemainingSeconds(deadline, System.currentTimeMillis())
                mutableState.update { it.copy(sleepTimerRemainingSeconds = remaining) }
                if (remaining <= 0) break
                delay(minOf(1_000L, remaining * 1_000L))
            }
            if (!isActive) return@launch
            val current = mutableState.value
            val remainingTrackMs = current.playback.durationMs - current.playback.positionMs
            if (current.settings.autoExtendSleepTimer &&
                current.playback.status == PlaybackStatus.PLAYING &&
                remainingTrackMs in 1 until 86_400_000L
            ) {
                val extendedTrackId = current.currentTrack?.id
                while (isActive) {
                    val playback = mutableState.value.playback
                    if (mutableState.value.currentTrack?.id != extendedTrackId ||
                        playback.status == PlaybackStatus.PAUSED
                    ) {
                        cancelSleepTimer()
                        return@launch
                    }
                    if (playback.status == PlaybackStatus.ENDED) return@launch
                    val extension = sleepTimerExtensionSeconds(
                        playback.durationMs,
                        playback.positionMs,
                        mutableState.value.settings.playbackSpeed,
                    )
                    if (extension <= 0) {
                        if (playback.status == PlaybackStatus.PLAYING) player.togglePause()
                        clearSleepTimerState()
                        return@launch
                    }
                    mutableState.update {
                        it.copy(
                            sleepTimerRemainingSeconds = 0,
                            sleepTimerExtending = true,
                            sleepTimerExtensionSeconds = extension,
                        )
                    }
                    delay(250L)
                }
            } else {
                if (current.playback.status == PlaybackStatus.PLAYING) player.togglePause()
                clearSleepTimerState()
            }
        }
        sleepTimerJob = job
        job.invokeOnCompletion { if (sleepTimerJob === job) sleepTimerJob = null }
    }

    fun setSleepTimerSeconds(seconds: Int) {
        updateSettings(mutableState.value.settings.copy(sleepTimerSeconds = seconds.coerceIn(0, 86_399)))
    }

    fun setAutoExtendSleepTimer(enabled: Boolean) {
        updateSettings(mutableState.value.settings.copy(autoExtendSleepTimer = enabled))
    }

    private fun clearSleepTimerState() {
        mutableState.update {
            it.copy(
                sleepTimerRemainingSeconds = 0,
                sleepTimerExtending = false,
                sleepTimerExtensionSeconds = 0,
            )
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        pauseAfterExtendedTimer = false
        clearSleepTimerState()
    }

    fun setRefreshLibraryOnStart(enabled: Boolean) {
        updateSettings(mutableState.value.settings.copy(refreshLibraryOnStart = enabled))
    }

    fun setSkipShortAudio(enabled: Boolean) {
        updateSettings(mutableState.value.settings.copy(skipShortAudio = enabled))
    }

    fun addCustomMusicFolder(folder: Path) {
        val current = mutableState.value.settings
        val normalized = folder.toAbsolutePath().normalize()
        val folders = current.customMusicFolders.toMutableList()
            .apply { add(normalized) }
            .distinctBy { it.toString().lowercase() }
            .sortedBy { it.toString().lowercase() }
        updateSettings(current.copy(customMusicFolders = folders))
        scan()
    }

    fun removeMusicFolder(folder: Path) {
        val current = mutableState.value.settings
        val removedKey = folder.toAbsolutePath().normalize().toString().lowercase()
        val mainKey = current.musicFolder.toAbsolutePath().normalize().toString().lowercase()
        if (mainKey == removedKey) {
            val remaining = current.customMusicFolders
                .map { it.toAbsolutePath().normalize() }
                .filterNot { it.toString().lowercase() == removedKey }
                .distinctBy { it.toString().lowercase() }
            val nextMain = remaining.firstOrNull()
                ?: Path.of(System.getProperty("user.home"), "Music").toAbsolutePath().normalize()
            updateSettings(
                current.copy(
                    musicFolder = nextMain,
                    customMusicFolders = if (remaining.isEmpty()) emptyList() else remaining.drop(1),
                ),
            )
        } else {
            updateSettings(
                current.copy(
                    customMusicFolders = current.customMusicFolders.filterNot {
                        it.toAbsolutePath().normalize().toString().lowercase() == removedKey
                    },
                ),
            )
        }
        scan()
    }

    fun openSearch() {
        mutableState.update { it.copy(searchQuery = "", queueExpanded = false, searchActive = true) }
    }

    fun dismissSearch() {
        mutableState.update { it.copy(searchActive = false, searchQuery = "") }
    }

    fun setSearchTransitionActive(active: Boolean) {
        if (mutableState.value.searchTransitionActive == active) return
        mutableState.update { it.copy(searchTransitionActive = active) }
    }

    fun shufflePlay() {
        val tracks = mutableState.value.tracks
        if (tracks.isEmpty()) return
        if (mutableState.value.playbackMode != PlaybackMode.RANDOM) {
            mutableState.update { it.copy(playbackMode = PlaybackMode.RANDOM) }
        }
        play(tracks.random(), tracks)
    }

    private fun shuffledQueue(queue: List<Track>, current: Track?): List<Track> {
        if (queue.isEmpty()) return emptyList()
        val remaining = queue.filterNot { it.id == current?.id }.shuffled()
        return if (current != null) listOf(current) + remaining else remaining
    }

    fun cyclePlaybackMode() {
        val current = mutableState.value
        val target = nextPlaybackMode(current.playbackMode)
        val nextQueue = when (target) {
            PlaybackMode.RANDOM -> {
                sourceQueue = current.queue
                shuffledQueue(current.queue, current.currentTrack)
            }
            else -> sourceQueue.ifEmpty { current.queue }
        }
        mutableState.update { it.copy(playbackMode = target, queue = nextQueue) }
        persistPlaybackSession()
    }

    fun selectShortcut(shortcut: LibraryShortcut, fromHome: Boolean = false) {
        mutableState.update {
            it.copy(
                selectedTab = if (fromHome) MainTab.HOME else MainTab.LIBRARY,
                selectedShortcut = shortcut,
                searchQuery = "",
                searchActive = false,
                playlistSecondary = fromHome && shortcut == LibraryShortcut.PLAYLISTS,
                detailRoute = null,
                detailBackStack = emptyList(),
            )
        }
    }

    fun closePlaylistSecondary() {
        mutableState.update { it.copy(selectedTab = MainTab.HOME, selectedShortcut = null, playlistSecondary = false) }
    }

    fun openDetail(type: DetailType, key: String) {
        val route = DetailRoute(type, key)
        clearDetailScrollPositions(route)
        mutableState.update { current ->
            val stack = buildList {
                addAll(current.detailBackStack)
                current.detailRoute?.let(::add)
            }
            current.copy(detailRoute = route, detailBackStack = stack, actionTrack = null, searchActive = false)
        }
    }

    private fun clearDetailScrollPositions(route: DetailRoute) {
        if (route.type != DetailType.ALBUM && route.type != DetailType.ARTIST) return
        val prefix = "detail_${route.type.name}_${route.key}_"
        scrollPositions.keys.removeAll { it.startsWith(prefix) }
    }

    fun closeDetail() {
        mutableState.value.detailRoute?.let(::clearDetailScrollPositions)
        mutableState.update { current ->
            current.copy(
                detailRoute = current.detailBackStack.lastOrNull(),
                detailBackStack = current.detailBackStack.dropLast(1),
            )
        }
    }

    fun setSearchQuery(query: String) {
        mutableState.update { it.copy(searchQuery = query) }
    }

    fun setSortConfig(config: MusicSortConfig) {
        mutableState.update { it.copy(sortConfig = config) }
        updateSettings(mutableState.value.settings.copy(musicSortField = config.field.name, musicSortDescending = config.descending))
    }

    fun setAlbumSortConfig(config: AlbumSortConfig) {
        mutableState.update { it.copy(albumSortConfig = config) }
        updateSettings(mutableState.value.settings.copy(albumSortField = config.field.name, albumSortDescending = config.descending))
    }

    fun setArtistSortConfig(config: ArtistSortConfig) {
        mutableState.update { it.copy(artistSortConfig = config) }
        updateSettings(mutableState.value.settings.copy(artistSortField = config.field.name, artistSortDescending = config.descending))
    }

    fun setFolderSortConfig(config: FolderSortConfig) {
        mutableState.update { it.copy(folderSortConfig = config) }
        updateSettings(mutableState.value.settings.copy(folderSortField = config.field.name, folderSortDescending = config.descending))
    }

    fun setPlaylistSortConfig(config: PlaylistSortConfig) {
        mutableState.update { it.copy(playlistSortConfig = config) }
        updateSettings(
            mutableState.value.settings.copy(
                playlistSortField = config.field.name,
                playlistSortDescending = config.descending,
            ),
        )
    }

    fun setFolderPlaylistsEnabled(enabled: Boolean) {
        updateSettings(mutableState.value.settings.copy(folderPlaylistsEnabled = enabled))
    }

    fun setLibrarySection(section: LibraryShortcut) {
        mutableState.update { current ->
            val synchronizeShortcut = current.selectedShortcut in listOf(
                LibraryShortcut.ALBUMS,
                LibraryShortcut.ARTISTS,
                LibraryShortcut.FOLDERS,
            )
            current.copy(
                librarySection = section,
                selectedShortcut = if (synchronizeShortcut) section else current.selectedShortcut,
            )
        }
    }

    fun detailTab(route: DetailRoute): Int = detailTabs[route] ?: 0

    fun setDetailTab(route: DetailRoute, tab: Int) {
        detailTabs[route] = tab.coerceIn(0, 1)
    }

    fun scrollPosition(key: String): ScrollPosition = scrollPositions[key] ?: ScrollPosition()

    fun saveScrollPosition(key: String, index: Int, offset: Int) {
        scrollPositions[key] = ScrollPosition(index.coerceAtLeast(0), offset.coerceAtLeast(0))
    }

    fun setPlayerExpanded(expanded: Boolean) {
        mutableState.update {
            it.copy(
                playerExpanded = expanded,
                queueExpanded = false,
                actionTrack = if (expanded) it.actionTrack else null,
                artistSelectionTrack = if (expanded) it.artistSelectionTrack else null,
            )
        }
    }

    fun setQueueExpanded(expanded: Boolean) {
        mutableState.update { it.copy(queueExpanded = expanded, actionTrack = null) }
    }

    fun openTrackActions(track: Track) {
        mutableState.update { it.copy(actionTrack = track, actionTrackSongInfo = false) }
    }

    fun openTrackInfo(track: Track) {
        mutableState.update { it.copy(actionTrack = track, actionTrackSongInfo = true) }
    }

    fun closeTrackActions() {
        mutableState.update { it.copy(actionTrack = null, actionTrackSongInfo = false) }
    }

    fun openTrackAlbum(track: Track) {
        mutableState.update { it.copy(playerExpanded = false) }
        openDetail(DetailType.ALBUM, track.album ?: "未知专辑")
    }

    fun openArtist(name: String) {
        mutableState.update { it.copy(playerExpanded = false) }
        openDetail(DetailType.ARTIST, name)
    }

    fun openArtistFromPlayer(track: Track) {
        val artists = participatingArtistGroups(track, buildArtistGroups(mutableState.value.tracks))
        if (artists.size > 1) {
            mutableState.update { it.copy(artistSelectionTrack = track) }
        } else {
            val name = artists.firstOrNull()?.name ?: displayArtistName(track.artist) ?: return
            mutableState.update { it.copy(playerExpanded = false) }
            openArtist(name)
        }
    }

    fun closeArtistSelection() {
        mutableState.update { it.copy(artistSelectionTrack = null) }
    }

    fun addToQueue(track: Track, insertion: QueueInsertion) {
        val current = mutableState.value
        val currentTrack = current.currentTrack
        if (currentTrack == null) {
            play(track, listOf(track))
            return
        }
        val remaining = current.queue.filterNot { it.id == track.id }.toMutableList()
        val currentIndex = remaining.indexOfFirst { it.id == currentTrack.id }.coerceAtLeast(0)
        val insertionIndex = when (insertion) {
            QueueInsertion.CURRENT_NEXT -> currentIndex + 1
            QueueInsertion.LAST_INSERTED_NEXT -> lastInsertedIndex?.plus(1)?.coerceIn(0, remaining.size) ?: currentIndex + 1
            QueueInsertion.END -> remaining.size
        }.coerceIn(0, remaining.size)
        remaining.add(insertionIndex, track)
        if (insertion != QueueInsertion.END) lastInsertedIndex = insertionIndex
        mutableState.update { it.copy(queue = remaining, actionTrack = null) }
        sourceQueue = sourceQueue.filterNot { it.id == track.id } + track
    }

    fun createUserPlaylist(name: String, track: Track) {
        createPlaylist(name, listOf(track))
        closeTrackActions()
    }

    fun createPlaylist(name: String, tracks: List<Track> = emptyList()) {
        val normalized = name.trim()
        if (normalized.isEmpty()) return
        mutatePlaylists { playlists ->
            val existing = playlists.firstOrNull { it.name.equals(normalized, ignoreCase = true) }
            if (existing != null) {
                playlists.map { playlist ->
                    if (playlist.id == existing.id) {
                        val newTracks = tracks.filter { track -> playlist.tracks.none { it.id == track.id } }
                        playlist.copy(tracks = playlist.tracks + newTracks)
                    } else playlist
                }
            } else {
                playlists + UserPlaylist(
                    name = normalized,
                    tracks = tracks.distinctBy(Track::id),
                    id = UUID.randomUUID().toString(),
                )
            }
        }
    }

    fun addToUserPlaylist(playlist: UserPlaylist, track: Track) {
        mutatePlaylists { playlists ->
            playlists.map {
                if (it.id == playlist.id && it.tracks.none { item -> item.id == track.id }) {
                    it.copy(tracks = it.tracks + track)
                } else it
            }
        }
        closeTrackActions()
    }

    fun addTracksToPlaylist(playlistId: String, tracks: List<Track>) {
        mutatePlaylists { playlists ->
            playlists.map { playlist ->
                if (playlist.id == playlistId) {
                    val newTracks = tracks.filter { track -> playlist.tracks.none { it.id == track.id } }
                    playlist.copy(tracks = playlist.tracks + newTracks)
                } else playlist
            }
        }
    }

    fun renamePlaylist(playlistId: String, name: String) {
        val normalized = name.trim()
        if (normalized.isEmpty()) return
        mutatePlaylists { playlists ->
            playlists.map { if (it.id == playlistId) it.copy(name = normalized) else it }
        }
    }

    fun deletePlaylist(playlistId: String) {
        mutatePlaylists { playlists -> playlists.filterNot { it.id == playlistId } }
        playlistStore.deleteCover(playlistId)
        mutableState.update { current ->
            val deletingCurrent = current.detailRoute?.type == DetailType.PLAYLIST && current.detailRoute.key == playlistId
            if (deletingCurrent) {
                current.copy(detailRoute = null, detailBackStack = emptyList())
            } else {
                current.copy(detailBackStack = current.detailBackStack.filterNot { it.type == DetailType.PLAYLIST && it.key == playlistId })
            }
        }
    }

    fun setPlaylistCover(playlistId: String, source: Path): Boolean = runCatching {
        require(Files.size(source) <= 10L * 1024L * 1024L) { "图片不能超过 10 MB" }
        Files.newInputStream(source).use { requireNotNull(ImageIO.read(it)) { "不支持的图片格式" } }
        val destination = playlistStore.coverFile(playlistId)
        Files.createDirectories(destination.parent)
        Files.copy(source, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        mutatePlaylists { playlists ->
            playlists.map { if (it.id == playlistId) it.copy(customCover = destination) else it }
        }
        true
    }.getOrDefault(false)

    fun resetPlaylistCover(playlistId: String) {
        playlistStore.deleteCover(playlistId)
        mutatePlaylists { playlists ->
            playlists.map { if (it.id == playlistId) it.copy(customCover = null) else it }
        }
    }

    fun importPlaylist(path: Path) {
        runCatching {
            val imported = PlaylistFileManager.read(path, mutableState.value.tracks)
            createPlaylist(imported.name, imported.tracks)
        }
    }

    fun exportPlaylist(playlistId: String, path: Path, format: PlaylistFileFormat) {
        val playlist = mutableState.value.userPlaylists.firstOrNull { it.id == playlistId } ?: return
        runCatching { PlaylistFileManager.write(path, format, playlist.tracks) }
    }

    fun reorderPlaylists(orderedIds: List<String>) {
        mutatePlaylists { playlists ->
            val byId = playlists.associateBy(UserPlaylist::id)
            if (orderedIds.size == playlists.size && orderedIds.toSet() == byId.keys) {
                orderedIds.mapNotNull(byId::get)
            } else playlists
        }
    }

    fun reorderPlaylistTracks(playlistId: String, orderedTrackIds: List<String>) {
        mutatePlaylists { playlists ->
            playlists.map { playlist ->
                if (playlist.id == playlistId) {
                    val byId = playlist.tracks.associateBy(Track::id)
                    if (orderedTrackIds.size == playlist.tracks.size && orderedTrackIds.toSet() == byId.keys) {
                        playlist.copy(tracks = orderedTrackIds.mapNotNull(byId::get))
                    } else playlist
                } else playlist
            }
        }
    }

    fun removeTracksFromPlaylist(playlistId: String, trackIds: Set<String>) {
        if (trackIds.isEmpty()) return
        mutatePlaylists { playlists ->
            playlists.map { playlist ->
                if (playlist.id == playlistId) {
                    playlist.copy(tracks = playlist.tracks.filterNot { it.id in trackIds })
                } else playlist
            }
        }
    }

    private fun mutatePlaylists(transform: (List<UserPlaylist>) -> List<UserPlaylist>) {
        mutableState.update { current -> current.copy(userPlaylists = transform(current.userPlaylists)) }
        playlistStore.save(mutableState.value.userPlaylists)
    }

    fun hideTrack(track: Track) {
        updateSettings(mutableState.value.settings.copy(
            hiddenTrackPaths = mutableState.value.settings.hiddenTrackPaths + track.id,
        ))
        applyVisibleTracks(prunePlaylists = true)
        closeTrackActions()
    }

    fun restoreHiddenTrack(track: Track) {
        updateSettings(mutableState.value.settings.copy(
            hiddenTrackPaths = mutableState.value.settings.hiddenTrackPaths - track.id,
        ))
        applyVisibleTracks()
    }

    fun restoreAllHiddenTracks() {
        updateSettings(mutableState.value.settings.copy(hiddenTrackPaths = emptySet()))
        applyVisibleTracks()
    }

    fun hideFolder(folder: Path) {
        val normalized = folder.toAbsolutePath().normalize().toString()
        updateSettings(mutableState.value.settings.copy(
            hiddenFolderPaths = mutableState.value.settings.hiddenFolderPaths + normalized,
        ))
        applyVisibleTracks(prunePlaylists = true)
    }

    fun restoreHiddenFolder(folder: String) {
        updateSettings(mutableState.value.settings.copy(
            hiddenFolderPaths = mutableState.value.settings.hiddenFolderPaths.filterNot {
                it.equals(folder, ignoreCase = true)
            }.toSet(),
        ))
        applyVisibleTracks()
    }

    fun deleteTrack(track: Track) {
        runCatching { Files.deleteIfExists(track.path) }
            .onSuccess {
                mutableState.update { current -> current.copy(allTracks = current.allTracks.filterNot { it.id == track.id }) }
                libraryStore.save(mutableState.value.allTracks)
                removeTrackFromLibrary(track)
            }
            .onFailure { error -> mutableState.update { it.copy(scanError = error.message ?: "删除歌曲失败") } }
        closeTrackActions()
    }

    private fun applyVisibleTracks(prunePlaylists: Boolean = false) {
        val current = mutableState.value
        val visible = visibleMusicTracks(current.allTracks, current.settings)
        if (current.currentTrack?.let { isTrackHiddenBySettings(it, current.settings) } == true) player.stop()
        mutableState.update { state ->
            state.copy(
                tracks = visible,
                queue = state.queue.filterNot { isTrackHiddenBySettings(it, current.settings) },
                currentTrack = state.currentTrack?.takeUnless { isTrackHiddenBySettings(it, current.settings) },
                userPlaylists = if (prunePlaylists) {
                    state.userPlaylists.map { playlist ->
                        playlist.copy(tracks = playlist.tracks.filterNot { isTrackHiddenBySettings(it, current.settings) })
                    }
                } else state.userPlaylists,
            )
        }
        if (prunePlaylists) playlistStore.save(mutableState.value.userPlaylists)
        sourceQueue = sourceQueue.filterNot { isTrackHiddenBySettings(it, current.settings) }
        persistPlaybackSession()
    }

    private fun removeTrackFromLibrary(track: Track) {
        if (mutableState.value.currentTrack?.id == track.id) player.stop()
        mutableState.update { current ->
            current.copy(
                tracks = current.tracks.filterNot { it.id == track.id },
                queue = current.queue.filterNot { it.id == track.id },
                currentTrack = current.currentTrack?.takeIf { it.id != track.id },
                userPlaylists = current.userPlaylists.map { playlist ->
                    playlist.copy(tracks = playlist.tracks.filterNot { it.id == track.id })
                },
            )
        }
        playlistStore.save(mutableState.value.userPlaylists)
        sourceQueue = sourceQueue.filterNot { it.id == track.id }
    }

    fun openFolder(folder: Path) {
        runCatching {
            ProcessBuilder("explorer.exe", folder.toAbsolutePath().normalize().toString()).start()
        }.onFailure { error ->
            mutableState.update { it.copy(scanError = error.message ?: "打开文件夹失败") }
        }
    }

    fun openFileLocation(track: Track) {
        runCatching {
            openExplorerSelection(track.path)
        }
        closeTrackActions()
    }

    fun setTheme(themeMode: ThemeMode) {
        updateSettings(mutableState.value.settings.copy(themeMode = themeMode))
    }

    fun setCircularArtwork(enabled: Boolean) {
        updateSettings(mutableState.value.settings.copy(circularArtwork = enabled))
    }

    fun setPlaybackBackgroundStyle(style: PlaybackBackgroundStyle) {
        updateSettings(mutableState.value.settings.copy(playbackBackgroundStyle = style))
    }

    fun setCloseWindowAction(action: CloseWindowAction) {
        updateSettings(mutableState.value.settings.copy(closeWindowAction = action))
    }

    fun setDynamicFlowStyle(style: PlaybackColorStyle) {
        updateSettings(mutableState.value.settings.copy(dynamicFlowStyle = style))
    }

    fun setBlurEnabled(enabled: Boolean) {
        updateSettings(mutableState.value.settings.copy(blurEnabled = enabled))
    }

    fun setImmersiveMode(enabled: Boolean) {
        updateSettings(mutableState.value.settings.copy(immersiveMode = enabled))
    }

    fun scan(folder: Path = mutableState.value.settings.musicFolder) {
        scanJob?.cancel()
        val settings = mutableState.value.settings.copy(musicFolder = folder)
        updateSettings(settings)
        val roots = (listOf(settings.musicFolder) + settings.customMusicFolders)
            .distinctBy { it.toAbsolutePath().normalize().toString().lowercase() }
        mutableState.update { it.copy(isScanning = true, scanError = null) }
        scanJob = scope.launch {
            runCatching {
                roots.flatMap { root -> scanner.scan(root, settings.skipShortAudio) }
                    .distinctBy(Track::id)
            }.onSuccess { tracks ->
                if (!scope.isActive) return@onSuccess
                libraryStore.save(tracks)
                val tracksById = tracks.associateBy(Track::id)
                sourceQueue = sourceQueue.map { tracksById[it.id] ?: it }
                mutableState.update { current ->
                    current.copy(
                        allTracks = tracks,
                        tracks = visibleMusicTracks(tracks, current.settings),
                        userPlaylists = current.userPlaylists.map { playlist ->
                            playlist.copy(tracks = playlist.tracks.map { tracksById[it.id] ?: it })
                        },
                        isScanning = false,
                    )
                }
            }.onFailure { error ->
                mutableState.update { it.copy(isScanning = false, scanError = error.message ?: "扫描音乐目录失败") }
            }
        }
    }

    fun clearMusicLibrary() {
        scanJob?.cancel()
        player.stop()
        libraryStore.save(emptyList())
        mutableState.update {
            it.copy(
                allTracks = emptyList(),
                tracks = emptyList(),
                queue = emptyList(),
                currentTrack = null,
                isScanning = false,
                scanError = null,
            )
        }
        sourceQueue = emptyList()
        persistPlaybackSession(0L)
    }

    fun backup(path: Path): Result<Unit> = runCatching {
        val current = mutableState.value
        BackupManager.write(path, current.settings, current.userPlaylists)
    }

    fun restoreBackup(path: Path): Result<Unit> = runCatching {
        val backup = BackupManager.read(path)
        settingsStore.save(backup.settings)
        playlistStore.save(backup.playlists)
        player.setVolume(backup.settings.volume)
        player.setPlaybackSpeed(backup.settings.playbackSpeed)
        player.setPauseFadeEnabled(backup.settings.playbackPauseFade)
        crossfadeTriggeredFor = null
        mutableState.update { current ->
            current.copy(
                settings = backup.settings,
                tracks = visibleMusicTracks(current.allTracks, backup.settings),
                userPlaylists = backup.playlists,
            )
        }
    }

    fun openFiles(paths: List<Path>) {
        val candidates = paths.map { it.toAbsolutePath().normalize() }.distinct()
            .filter { path -> with(MusicScanner) { path.isSupportedAudio() } }
        if (candidates.isEmpty()) return
        scope.launch {
            val tracks = candidates.mapNotNull { scanner.read(it) }
            if (tracks.isNotEmpty()) play(tracks.first(), tracks)
        }
    }

    fun play(
        track: Track,
        queue: List<Track> = mutableState.value.tracks,
        startPositionMs: Long = 0L,
        crossfade: Boolean = false,
        preserveQueue: Boolean = false,
        smartPlan: SmartAutoMixPlan? = null,
        smartDurationMs: Long = 0L,
        publishSmartTransition: Boolean = true,
    ) {
        resetSmartAnalysis()
        if (mutableState.value.sleepTimerExtending) cancelSleepTimer()
        val suppliedQueue = queue.ifEmpty { listOf(track) }
        if (!preserveQueue) sourceQueue = suppliedQueue
        val effectiveQueue = if (!preserveQueue && mutableState.value.playbackMode == PlaybackMode.RANDOM) {
            shuffledQueue(suppliedQueue, track)
        } else {
            suppliedQueue
        }
        val current = mutableState.value
        val settings = current.settings
        val gain = replayGainMultiplier(track.replayGainDb.takeIf { settings.replayGainEnabled })
        val direction = resolveTrackChangeDirection(
            previousIndex = current.queue.indexOfFirst { it.id == current.currentTrack?.id },
            nextIndex = effectiveQueue.indexOfFirst { it.id == track.id },
            queueSize = effectiveQueue.size,
        )
        val automaticCrossfade = current.playback.status == PlaybackStatus.PLAYING &&
            current.currentTrack?.id != track.id
        val handoffCommitted = AtomicBoolean(false)
        val commitTrackChange = commit@{
            if (!handoffCommitted.compareAndSet(false, true)) return@commit
            if (smartPlan != null &&
                (mutableState.value.playbackIteration != current.playbackIteration ||
                    mutableState.value.currentTrack?.id != current.currentTrack?.id)
            ) {
                return@commit
            }
            mutableState.update {
                it.copy(
                    currentTrack = track,
                    trackChangeDirection = direction,
                    playbackIteration = it.playbackIteration + 1,
                    queue = effectiveQueue,
                    queueExpanded = false,
                    actionTrack = null,
                    playback = it.playback.copy(
                        positionMs = (smartPlan?.incomingStartMs ?: startPositionMs).coerceAtLeast(0L),
                        error = null,
                    ),
                )
            }
            loadLyrics(track)
            persistPlaybackSession(smartPlan?.incomingStartMs ?: startPositionMs)
        }
        if (smartPlan != null && settings.trackTransitionMode == TrackTransitionMode.SMART) {
            player.smartTransitionTo(
                track.path,
                smartPlan,
                smartDurationMs,
                gain,
                publishSmartTransition,
                commitTrackChange,
            )
        } else {
            if ((crossfade || automaticCrossfade) && settings.trackTransitionMode == TrackTransitionMode.CROSSFADE) {
                player.crossfadeTo(track.path, settings.crossfadeSeconds, gain)
            } else {
                player.play(track.path, startPositionMs, gain)
            }
            commitTrackChange()
        }
        crossfadeTriggeredFor = null
    }

    fun playQueueItem(track: Track) {
        play(
            track = track,
            queue = mutableState.value.queue,
            crossfade = mutableState.value.playback.status == PlaybackStatus.PLAYING,
            preserveQueue = true,
        )
    }

    fun togglePlayback() {
        val current = mutableState.value
        val track = current.currentTrack ?: current.tracks.firstOrNull() ?: return
        when (current.playback.status) {
            PlaybackStatus.IDLE, PlaybackStatus.ENDED -> play(track, current.queue.ifEmpty { current.tracks }, preserveQueue = true)
            PlaybackStatus.ERROR -> play(track, current.queue.ifEmpty { current.tracks }, preserveQueue = true)
            else -> player.togglePause()
        }
    }

    fun resumePlayback() {
        val current = mutableState.value
        val track = current.currentTrack ?: current.tracks.firstOrNull() ?: return
        when (current.playback.status) {
            PlaybackStatus.PAUSED -> player.togglePause()
            PlaybackStatus.IDLE, PlaybackStatus.ENDED, PlaybackStatus.ERROR ->
                play(track, current.queue.ifEmpty { current.tracks }, preserveQueue = true)
            else -> Unit
        }
    }

    fun pausePlayback() {
        if (mutableState.value.playback.status == PlaybackStatus.PLAYING) player.togglePause()
    }

    fun next() {
        nextTrack(mutableState.value.playback.status == PlaybackStatus.PLAYING)
    }

    private fun nextTrack(allowCrossfade: Boolean) {
        val current = mutableState.value
        val track = current.currentTrack ?: return
        val index = current.queue.indexOfFirst { it.id == track.id }
        val nextTrack = current.queue.getOrNull(index + 1) ?: current.queue.firstOrNull()
        if (nextTrack != null) {
            play(nextTrack, current.queue, crossfade = allowCrossfade, preserveQueue = true)
        } else {
            player.stop()
        }
    }

    private fun resetSmartAnalysis() {
        smartAnalysisJob?.cancel()
        smartAnalysisJob = null
        smartAnalysisKey = null
        smartAnalysisFinished = false
        smartPlan = null
        smartPlanKey = null
        smartPreparedKey = null
    }

    private fun startSmartAnalysis(
        key: String,
        track: Track,
        nextTrack: Track,
        durationMs: Long,
        singleRepeat: Boolean,
    ) {
        smartAnalysisKey = key
        smartAnalysisFinished = false
        smartPlan = null
        smartPlanKey = null
        smartAnalysisJob = scope.launch {
            try {
                val analyzer = smartAnalyzer ?: withContext(Dispatchers.IO) {
                    val decoder = VlcBeatNetAudioDecoder()
                    BeatNetAutoMixAnalyzer(decoder).also {
                        smartDecoder = decoder
                        smartAnalyzer = it
                    }
                }
                val pair = analyzer.analyzePair(track.id, track.path, durationMs, nextTrack.id, nextTrack.path)
                if (smartAnalysisKey != key) return@launch
                val base = withContext(Dispatchers.Default) {
                    BeatNetAutoMixAnalyzer.makePlan(pair, durationMs, singleRepeat, includeStems = false)
                }
                val refined = if (base == null) null else withContext(Dispatchers.Default) {
                    BeatNetAutoMixAnalyzer.makePlan(pair, durationMs, singleRepeat, includeStems = true)
                }
                if (smartAnalysisKey != key) return@launch
                smartPlan = refined ?: base
                smartPlanKey = key
                smartAnalysisFinished = true
                smartAnalysisJob = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (smartAnalysisKey != key) return@launch
                System.err.println("Smart transition analysis failed: ${error.message}")
                smartPlan = null
                smartPlanKey = key
                smartAnalysisFinished = true
                smartAnalysisJob = null
            }
        }
    }

    private fun maybeSmartTransition(playback: PlaybackSnapshot) {
        val current = mutableState.value
        val settings = current.settings
        if (settings.trackTransitionMode != TrackTransitionMode.SMART || playback.transitionInProgress) return
        val track = current.currentTrack ?: return
        val singleRepeat = current.playbackMode == PlaybackMode.REPEAT_ONE
        if (singleRepeat && !settings.smartTransitionOnRepeatOne) return
        val currentIndex = current.queue.indexOfFirst { it.id == track.id }
        val nextTrack = if (singleRepeat) {
            track
        } else {
            if (current.queue.size <= 1) return
            current.queue.getOrNull(currentIndex + 1) ?: current.queue.firstOrNull()
        }?.takeIf { singleRepeat || it.id != track.id } ?: return
        val duration = playback.durationMs.takeIf { it > 0L } ?: track.durationMs
        if (duration <= 0L) return
        val key = "${current.playbackIteration}|${track.id}|${nextTrack.id}|$duration|$singleRepeat"
        if (smartAnalysisKey != key && smartPlanKey != key) {
            resetSmartAnalysis()
            startSmartAnalysis(key, track, nextTrack, duration, singleRepeat)
        }
        val plan = smartPlan.takeIf { smartPlanKey == key }
        val analysisPending = smartAnalysisJob?.isActive == true && !smartAnalysisFinished
        val speed = settings.playbackSpeed
        if (plan != null && smartPreparedKey != key &&
            playback.positionMs >= plan.outgoingStartMs - (5_000L * speed).toLong() &&
            playback.positionMs < plan.outgoingStartMs
        ) {
            smartPreparedKey = key
            player.prepareSmartTransition(nextTrack.path, plan)
        }
        if (plan != null) {
            if (playback.positionMs < plan.outgoingStartMs) return
        } else {
            val fixedDuration = minOf(2_000L, duration / 3)
            val fixedStart = (duration - (fixedDuration * speed).toLong()).coerceAtLeast(0L)
            if (playback.positionMs < fixedStart) return
        }
        val overlap = smartOverlapDurationMs(
            plan,
            playback.positionMs,
            duration,
            speed,
            analysisPending,
            singleRepeat,
        ) ?: return
        val executionPlan = plan ?: SmartAutoMixPlan(
            outgoingStartMs = playback.positionMs,
            incomingStartMs = 0L,
            durationMs = overlap,
            outgoingEndRate = 1f,
            incomingStartRate = 1f,
            confidence = 0.0,
        )
        play(
            nextTrack,
            current.queue,
            crossfade = true,
            preserveQueue = singleRepeat,
            smartPlan = executionPlan,
            smartDurationMs = overlap,
            publishSmartTransition = plan != null,
        )
    }

    private fun maybeCrossfade(playback: PlaybackSnapshot) {
        val current = mutableState.value
        val settings = current.settings
        if (settings.trackTransitionMode != TrackTransitionMode.CROSSFADE) return
        val track = current.currentTrack ?: return
        if (crossfadeTriggeredFor == track.id) return
        val nextTrack = current.queue.getOrNull(current.queue.indexOfFirst { it.id == track.id } + 1) ?: return
        val duration = playback.durationMs.takeIf { it > 0L } ?: track.durationMs
        if (duration <= 0L) return
        val remaining = duration - playback.positionMs
        if (remaining in 1..settings.crossfadeSeconds * 1_000L) {
            crossfadeTriggeredFor = track.id
            play(nextTrack, current.queue, crossfade = true)
        }
    }

    private fun persistPlaybackSession(positionMs: Long = mutableState.value.playback.positionMs) {
        val current = mutableState.value
        val track = current.currentTrack
        sessionStore.save(
            track?.let {
                StoredPlaybackSession(
                    queuePaths = current.queue.map(Track::id),
                    currentTrackPath = it.id,
                    positionMs = positionMs.coerceAtLeast(0L),
                    playbackMode = current.playbackMode,
                    sourceQueuePaths = sourceQueue.map(Track::id),
                )
            },
        )
        lastSessionSaveMs = System.currentTimeMillis()
    }

    fun removeFromQueue(track: Track) {
        val current = mutableState.value
        val index = current.queue.indexOfFirst { it.id == track.id }
        val newQueue = current.queue.filterNot { it.id == track.id }
        val removingCurrent = current.currentTrack?.id == track.id
        if (removingCurrent) {
            player.stop()
        }
        mutableState.update {
            it.copy(
                queue = newQueue,
                currentTrack = if (removingCurrent) {
                    if (newQueue.isEmpty()) null else newQueue[index.coerceIn(0, newQueue.lastIndex)]
                } else it.currentTrack,
                queueExpanded = newQueue.isNotEmpty() && it.queueExpanded,
            )
        }
        sourceQueue = sourceQueue.filterNot { it.id == track.id }
        persistPlaybackSession(if (removingCurrent) 0L else current.playback.positionMs)
    }

    fun playNext(track: Track) {
        addToQueue(track, QueueInsertion.CURRENT_NEXT)
    }

    fun clearQueue() {
        player.stop()
        mutableState.update { it.copy(queue = emptyList(), currentTrack = null, queueExpanded = false) }
        sourceQueue = emptyList()
        persistPlaybackSession(0L)
    }

    fun previous() {
        val current = mutableState.value
        if (current.settings.previousTrackRestarts && current.playback.positionMs > 5_000L) {
            seekTo(0L)
            return
        }
        val track = current.currentTrack ?: return
        val index = current.queue.indexOfFirst { it.id == track.id }
        val previousTrack = current.queue.getOrNull(index - 1)
        if (previousTrack != null) {
            play(
                track = previousTrack,
                queue = current.queue,
                crossfade = current.playback.status == PlaybackStatus.PLAYING,
                preserveQueue = true,
            )
        } else {
            seekTo(0L)
        }
    }

    fun seekFraction(fraction: Float) {
        val current = mutableState.value
        val duration = current.playback.durationMs.takeIf { it > 0L } ?: current.currentTrack?.durationMs ?: return
        seekTo((duration * fraction.coerceIn(0f, 1f)).toLong())
    }

    fun seekBy(deltaMs: Long) {
        val current = mutableState.value
        val duration = current.playback.durationMs.takeIf { it > 0L } ?: current.currentTrack?.durationMs ?: 0L
        val target = (current.playback.positionMs + deltaMs).coerceIn(0L, duration)
        seekTo(target)
    }

    fun seekTo(positionMs: Long) {
        resetSmartAnalysis()
        val target = positionMs.coerceAtLeast(0L)
        player.seekTo(target)
        mutableState.update {
            it.copy(
                positionDiscontinuityRevision = it.positionDiscontinuityRevision + 1,
                positionUpdateElapsedRealtimeMs = System.nanoTime() / 1_000_000L,
            )
        }
    }

    fun setVolume(volume: Int) {
        val value = volume.coerceIn(0, 100)
        player.setVolume(value)
        updateSettings(mutableState.value.settings.copy(volume = value))
    }

    fun updateSettings(settings: AppSettings) {
        mutableState.update { it.copy(settings = settings) }
        settingsStore.save(settings)
    }

    fun setDesktopLyricsEnabled(enabled: Boolean) {
        val current = mutableState.value.settings
        if (current.desktopLyrics.enabled == enabled) return
        updateSettings(current.copy(desktopLyrics = current.desktopLyrics.copy(enabled = enabled)))
    }

    fun updateDesktopLyricsGeometry(x: Int, y: Int, width: Int, height: Int) {
        val current = mutableState.value.settings
        val desktop = current.desktopLyrics
        if (desktop.x == x && desktop.y == y && desktop.width == width && desktop.height == height) return
        updateSettings(current.copy(desktopLyrics = desktop.copy(x = x, y = y, width = width, height = height)))
    }

    override fun close() {
        sleepTimerJob?.cancel()
        lyricsJob?.cancel()
        scanJob?.cancel()
        resetSmartAnalysis()
        smartAnalyzer?.close()
        smartDecoder?.close()
        smartAnalyzer = null
        smartDecoder = null
        persistPlaybackSession()
        scope.cancel()
        player.close()
    }
}

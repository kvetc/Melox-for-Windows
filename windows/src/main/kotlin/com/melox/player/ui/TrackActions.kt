package com.melox.player.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.melox.player.AppUiState
import com.melox.player.QueueInsertion
import com.melox.player.UserPlaylist
import com.melox.player.model.ArtistGroup
import com.melox.player.model.Track
import com.melox.player.model.buildArtistGroups
import com.melox.player.model.displayArtistName
import com.melox.player.model.participatingArtistGroups
import com.melox.player.model.resolveAudioQuality
import java.awt.datatransfer.StringSelection
import java.util.Locale
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AccountsSync
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.AddCircle
import top.yukonga.miuix.kmp.icon.symbol.Album2
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.CopyEditPoint
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class TrackSheet { ACTIONS, ADD_TO_PLAYLIST, PARTICIPATING_ARTISTS, SONG_INFO }
private enum class TrackMutation { HIDE, DELETE }

@Composable
fun TrackActionOverlay(
    state: AppUiState,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onAddToQueue: (Track, QueueInsertion) -> Unit,
    onAddToPlaylist: (UserPlaylist, Track) -> Unit,
    onCreatePlaylist: (String, Track) -> Unit,
    onOpenAlbum: (Track) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenLocation: (Track) -> Unit,
    onHide: (Track) -> Unit,
    onDelete: (Track) -> Unit,
) {
    var activeSheet by remember { mutableStateOf(TrackSheet.ACTIONS) }
    var retainedTrack by remember { mutableStateOf<Track?>(null) }
    var mutation by remember { mutableStateOf<TrackMutation?>(null) }
    var mutationTrack by remember { mutableStateOf<Track?>(null) }
    var createPlaylistVisible by remember { mutableStateOf(false) }
    LaunchedEffect(state.actionTrack?.id to state.actionTrackSongInfo) {
        state.actionTrack?.let { retainedTrack = it }
        if (state.actionTrack != null) {
            activeSheet = if (state.actionTrackSongInfo) TrackSheet.SONG_INFO else TrackSheet.ACTIONS
        }
    }
    val track = state.actionTrack ?: retainedTrack
    val actionsScroll = rememberScrollState()
    val playlistScroll = rememberScrollState()
    val artistScroll = rememberScrollState()
    val infoScroll = rememberScrollState()
    val trackArtists = remember(state.tracks, track) {
        track?.let { participatingArtistGroups(it, buildArtistGroups(state.tracks)) }.orEmpty()
    }

    OverlayBottomSheet(
        show = state.actionTrack != null && activeSheet == TrackSheet.ACTIONS,
        modifier = Modifier.zIndex(16f).padding(top = WindowCaptionHeight),
        onDismissRequest = onDismiss,
        onDismissFinished = {
            if (state.actionTrack == null && activeSheet == TrackSheet.ACTIONS) retainedTrack = null
        },
        enableWindowDim = true,
        defaultWindowInsetsPadding = false,
        insideMargin = DpSize(12.dp, 0.dp),
        scrollOffset = { actionsScroll.value.toFloat() },
        headerBottomContent = {
            track?.let { TrackActionSummary(it, onClose = onDismiss) }
        },
    ) { headerPadding ->
        track?.let { selectedTrack ->
            SheetScrollableContent(actionsScroll, headerPadding) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    QueueInsertionSelector(
                        backdrop = backdrop,
                        onSelected = { insertion -> onAddToQueue(selectedTrack, insertion) },
                    )
                    TrackActionRow(
                        icon = { ActionIcon(MiuixIcons.Symbol.CopyEditPoint) },
                        text = "添加到歌单",
                        onClick = { activeSheet = TrackSheet.ADD_TO_PLAYLIST },
                    )
                    selectedTrack.album?.let { album ->
                        TrackActionRow(
                            icon = { ActionIcon(MiuixIcons.Symbol.Album2) },
                            text = "专辑：$album",
                            onClick = { onOpenAlbum(selectedTrack) },
                        )
                    }
                    selectedTrack.artist?.let {
                        TrackActionRow(
                            icon = { ActionIcon(MiuixIcons.Symbol.AccountsSync) },
                            text = "艺术家：${displayArtistName(selectedTrack.artist)}",
                            onClick = {
                                if (trackArtists.size == 1) {
                                    onOpenArtist(trackArtists.single().name)
                                } else if (trackArtists.isNotEmpty()) {
                                    activeSheet = TrackSheet.PARTICIPATING_ARTISTS
                                }
                            },
                        )
                    }
                    TrackActionRow(
                        icon = { ActionIcon(MiuixIcons.Symbol.Share) },
                        text = "打开文件位置",
                        onClick = { onOpenLocation(selectedTrack) },
                    )
                    TrackActionRow(
                        icon = { ActionIcon(MiuixIcons.Symbol.Info) },
                        text = "歌曲信息",
                        onClick = { activeSheet = TrackSheet.SONG_INFO },
                    )
                    TrackActionRow(
                        icon = { ActionIcon(MiuixIcons.Symbol.Hide) },
                        text = "隐藏歌曲",
                        onClick = {
                            mutationTrack = selectedTrack
                            mutation = TrackMutation.HIDE
                            onDismiss()
                        },
                    )
                    TrackActionRow(
                        icon = { ActionIcon(MiuixIcons.Symbol.Delete) },
                        text = "删除歌曲",
                        onClick = {
                            mutationTrack = selectedTrack
                            mutation = TrackMutation.DELETE
                            onDismiss()
                        },
                    )
                }
            }
        }
    }

    OverlayBottomSheet(
        show = state.actionTrack != null && activeSheet == TrackSheet.ADD_TO_PLAYLIST,
        modifier = Modifier.zIndex(16f).padding(top = WindowCaptionHeight),
        title = "添加到歌单",
        startAction = { SheetCloseButton(onDismiss) },
        endAction = {
            BottomSheetHeaderButton(onClick = { createPlaylistVisible = true }, progressiveHeader = true) {
                Icon(MiuixIcons.Symbol.Add.toImageVector(), "新建歌单", modifier = Modifier.size(28.dp))
            }
        },
        onDismissRequest = onDismiss,
        onDismissFinished = {
            if (state.actionTrack == null && activeSheet == TrackSheet.ADD_TO_PLAYLIST) retainedTrack = null
        },
        enableWindowDim = true,
        defaultWindowInsetsPadding = false,
        scrollOffset = { playlistScroll.value.toFloat() },
    ) { headerPadding ->
        SheetScrollableContent(playlistScroll, headerPadding) {
            if (state.userPlaylists.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 72.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("暂无歌单", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            } else {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    state.userPlaylists.forEach { playlist ->
                        track?.let { selectedTrack ->
                            PlaylistPickerRow(
                                playlist = playlist,
                                onClick = { onAddToPlaylist(playlist, selectedTrack) },
                            )
                        }
                    }
                }
            }
        }
    }

    OverlayBottomSheet(
        show = state.actionTrack != null && activeSheet == TrackSheet.PARTICIPATING_ARTISTS,
        modifier = Modifier.zIndex(16f).padding(top = WindowCaptionHeight),
        title = "参与艺术家",
        startAction = { SheetCloseButton(onDismiss) },
        onDismissRequest = onDismiss,
        onDismissFinished = {
            if (state.actionTrack == null && activeSheet == TrackSheet.PARTICIPATING_ARTISTS) retainedTrack = null
        },
        enableWindowDim = true,
        defaultWindowInsetsPadding = false,
        scrollOffset = { artistScroll.value.toFloat() },
    ) { headerPadding ->
        SheetScrollableContent(artistScroll, headerPadding) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                trackArtists.forEach { artist ->
                    ParticipatingArtistRow(
                        artist = artist,
                        onClick = { onOpenArtist(artist.name) },
                    )
                }
            }
        }
    }

    OverlayBottomSheet(
        show = state.actionTrack != null && activeSheet == TrackSheet.SONG_INFO,
        modifier = Modifier.zIndex(16f).padding(top = WindowCaptionHeight),
        title = "歌曲信息",
        startAction = { SheetCloseButton(onDismiss) },
        onDismissRequest = onDismiss,
        onDismissFinished = {
            if (state.actionTrack == null && activeSheet == TrackSheet.SONG_INFO) retainedTrack = null
        },
        enableWindowDim = true,
        defaultWindowInsetsPadding = false,
        scrollOffset = { infoScroll.value.toFloat() },
    ) { headerPadding ->
        track?.let { selectedTrack ->
            SheetScrollableContent(infoScroll, headerPadding) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SongInfoRow("标题", selectedTrack.title)
                    SongInfoRow("艺术家", selectedTrack.artist)
                    SongInfoRow("专辑", selectedTrack.album)
                    SongInfoRow("专辑艺术家", selectedTrack.albumArtist)
                }
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SongInfoRow("时长", formatDuration(selectedTrack.durationMs))
                    SongInfoRow("格式", selectedTrack.path.fileName.toString().substringAfterLast('.', "").uppercase(Locale.ROOT))
                    SongInfoRow("大小", formatFileSize(selectedTrack.fileSizeBytes))
                    SongInfoRow("比特率", selectedTrack.bitrateBitsPerSecond?.let { "${it / 1_000} kbps" })
                    SongInfoRow("采样率", selectedTrack.sampleRateHz?.let { "%.1f kHz".format(Locale.ROOT, it / 1_000f) })
                    SongInfoRow("位深", selectedTrack.bitDepth?.let { "$it bit" })
                    SongInfoRow("文件位置", selectedTrack.path.toAbsolutePath().normalize().toString())
                }
            }
        }
    }

    PlaylistNameDialog(
        show = createPlaylistVisible,
        title = "新建歌单",
        backdrop = backdrop,
        onDismiss = { createPlaylistVisible = false },
        onConfirm = { name ->
            track?.let { onCreatePlaylist(name, it) }
            createPlaylistVisible = false
        },
    )

    MeloxDialog(
        show = mutation != null,
        backdrop = backdrop,
        title = if (mutation == TrackMutation.DELETE) "删除歌曲" else "隐藏歌曲",
        summary = if (mutation == TrackMutation.DELETE) "确定从磁盘删除“${mutationTrack?.title.orEmpty()}”吗？" else "确定隐藏“${mutationTrack?.title.orEmpty()}”吗？",
        onDismissRequest = {
            mutation = null
            mutationTrack = null
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(onClick = {
                mutation = null
                mutationTrack = null
            }, modifier = Modifier.weight(1f)) {
                Text("取消")
            }
            Button(
                onClick = {
                    mutationTrack?.let {
                        if (mutation == TrackMutation.DELETE) onDelete(it) else onHide(it)
                    }
                    mutation = null
                    mutationTrack = null
                },
                colors = ButtonDefaults.buttonColorsPrimary(),
                modifier = Modifier.weight(1f),
            ) {
                Text("确定")
            }
        }
    }
}

@Composable
fun ArtistSelectionOverlay(
    state: AppUiState,
    onDismiss: () -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    var retainedTrack by remember { mutableStateOf<Track?>(null) }
    LaunchedEffect(state.artistSelectionTrack) {
        state.artistSelectionTrack?.let { retainedTrack = it }
    }
    val track = state.artistSelectionTrack ?: retainedTrack
    val artists = remember(state.tracks, track) {
        track?.let { participatingArtistGroups(it, buildArtistGroups(state.tracks)) }.orEmpty()
    }
    val scroll = rememberScrollState()
    OverlayBottomSheet(
        show = state.artistSelectionTrack != null,
        modifier = Modifier.zIndex(30f).padding(top = WindowCaptionHeight),
        title = "选择艺术家",
        startAction = { SheetCloseButton(onDismiss) },
        onDismissRequest = onDismiss,
        onDismissFinished = { retainedTrack = null },
        defaultWindowInsetsPadding = false,
        scrollOffset = { scroll.value.toFloat() },
    ) { headerPadding ->
        SheetScrollableContent(scroll, headerPadding) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                artists.forEach { artist ->
                    ParticipatingArtistRow(artist = artist, onClick = { onOpenArtist(artist.name) })
                }
            }
        }
    }
}

@Composable
private fun ParticipatingArtistRow(
    artist: ArtistGroup,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtwork(
            track = artist.tracks.first(),
            modifier = Modifier.size(48.dp),
            shape = CircleShape,
        )
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = artist.name,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${artist.tracks.map { it.album ?: "未知专辑" }.distinct().size} 张专辑 - ${artist.tracks.size} 首",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun PlaylistPickerRow(
    playlist: UserPlaylist,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (playlist.customCover != null) {
            Box(modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp))) {
                CustomPlaylistCover(playlist.customCover)
            }
        } else {
            TrackArtwork(
                track = playlist.tracks.firstOrNull(),
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(6.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = playlist.name,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${playlist.tracks.size} 首歌曲",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun TrackActionSummary(track: Track, onClose: () -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Box {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp).padding(end = 52.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackArtwork(track = track, modifier = Modifier.size(56.dp), shape = RoundedCornerShape(8.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = track.title,
                        style = MiuixTheme.textStyles.body1,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        track.resolveAudioQuality()?.let { ProjectBadge(it) }
                        Text(
                            text = displayArtistName(track.artist),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Box(Modifier.align(Alignment.CenterEnd).padding(end = 12.dp)) {
                SheetCloseButton(onClose)
            }
        }
    }
}

@Composable
private fun QueueInsertionSelector(backdrop: Backdrop?, onSelected: (QueueInsertion) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }
    Box(modifier = Modifier.onGloballyPositioned { anchorBounds = it.boundsInWindow() }) {
        TrackActionRow(
            icon = { ActionIcon(MiuixIcons.Symbol.AddCircle) },
            text = "添加到队列",
            dropdown = true,
            onClick = { expanded = true },
        )
        val entries = listOf(
            "当前播放后" to QueueInsertion.CURRENT_NEXT,
            "上次插播后" to QueueInsertion.LAST_INSERTED_NEXT,
            "队列末尾" to QueueInsertion.END,
        ).map { (title, insertion) ->
            GlassMenuEntry(
                text = title,
                onClick = {
                    expanded = false
                    onSelected(insertion)
                },
            )
        }
        GlassDropdownMenu(
            show = expanded,
            anchorBounds = anchorBounds,
            entries = entries,
            onDismiss = { expanded = false },
            backdrop = backdrop,
        )
    }
}

@Composable
private fun TrackActionRow(
    icon: @Composable () -> Unit,
    text: String,
    dropdown: Boolean = false,
    onClick: () -> Unit,
) {
    BottomSheetMenuItem(
        title = text,
        startAction = icon,
        endActions = {
            if (dropdown) DropdownArrowEndAction(actionColor = MiuixTheme.colorScheme.onSurfaceVariantActions)
        },
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ActionIcon(symbol: top.yukonga.miuix.kmp.symbol.VariableSymbol) {
    Icon(
        imageVector = symbol.toImageVector(),
        contentDescription = null,
        modifier = Modifier.size(24.dp),
        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
    )
}

@Composable
private fun SheetCloseButton(onClick: () -> Unit) {
    BottomSheetHeaderButton(onClick = onClick, progressiveHeader = true) {
        Icon(MiuixIcons.Symbol.Close1.toImageVector(), "关闭", modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun SheetScrollableContent(
    scrollState: androidx.compose.foundation.ScrollState,
    headerPadding: PaddingValues,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(headerPadding)
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        content()
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun SongInfoRow(label: String, value: String?) {
    val displayValue = value?.takeIf(String::isNotBlank) ?: "暂无"
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val snackbarHost = LocalSnackbarHostState.current
    BottomSheetMenuItem(
        title = label,
        onClick = {
            scope.launch {
                clipboard.setClipEntry(ClipEntry(StringSelection(displayValue)))
                snackbarHost?.showSnackbar("已复制")
            }
        },
        endActions = {
            Text(
                text = displayValue,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

@Composable
internal fun PlaylistNameDialog(
    show: Boolean,
    title: String,
    initialName: String = "",
    confirmText: String = "创建",
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val nameState = rememberTextFieldState()
    val textInputFocused = LocalTextInputFocused.current
    LaunchedEffect(show, initialName) {
        if (show) nameState.edit { replace(0, length, initialName) }
        else textInputFocused?.value = false
    }
    MeloxDialog(
        show = show,
        backdrop = backdrop,
        title = title,
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            GlassTextField(
                state = nameState,
                label = "歌单名称",
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth().onFocusChanged {
                    textInputFocused?.value = it.hasFocus
                },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("取消")
                }
                Button(
                    onClick = { onConfirm(nameState.text.toString()) },
                    enabled = nameState.text.isNotBlank(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(confirmText)
                }
            }
        }
    }
}

private fun formatFileSize(bytes: Long): String? = when {
    bytes <= 0L -> null
    bytes >= 1_000_000L -> "%.1f MB".format(Locale.ROOT, bytes / 1_000_000.0)
    bytes >= 1_000L -> "%.1f KB".format(Locale.ROOT, bytes / 1_000.0)
    else -> "$bytes B"
}

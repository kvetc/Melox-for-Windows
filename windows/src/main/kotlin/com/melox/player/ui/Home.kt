package com.melox.player.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.melox.player.AppController
import com.melox.player.AppUiState
import com.melox.player.DetailType
import com.melox.player.LibraryShortcut
import com.melox.player.MainTab
import com.melox.player.SettingsPage
import com.melox.player.model.Track
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Item
import top.yukonga.miuix.kmp.icon.symbol.Next
import top.yukonga.miuix.kmp.icon.symbol.Wallpaper
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import kotlin.math.abs
import kotlin.random.Random

@Composable
fun OriginalHomeScreen(
    controller: AppController,
    state: AppUiState,
    wide: Boolean,
) {
    val recommendations = remember(state.tracks, controller.homeRecommendationSeed) {
        homeRecommendations(state.tracks, controller.homeRecommendationSeed)
    }
    val playlists = remember(state.tracks, state.userPlaylists, state.settings.folderPlaylistsEnabled, state.folderSortConfig) {
        state.userPlaylists.map { playlist ->
            PlaylistSummary(playlist.id, playlist.name, playlist.tracks, playlist.customCover)
        } + if (state.settings.folderPlaylistsEnabled) {
            state.tracks.groupBy { it.path.parent?.fileName?.toString() ?: "音乐目录" }
                .entries.sortedFolderGroups(state.folderSortConfig)
                .map { group -> PlaylistSummary("folder:${group.key}", group.key, group.value) }
        } else {
            emptyList()
        }
    }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    val listState = rememberPersistentLazyListState(controller, "home")
    PageFrame(
        title = "首页",
        wide = wide,
        applySafeInset = false,
        showScrollbar = false,
        initialContentScrolled = controller.scrollPosition("home").let { it.index > 0 || it.offset > 0 },
    ) {
        PageScrollToTop { listState.scrollToItem(0) }
        SyncPageScrollState(listState, wide)
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val artworkSize = if (wide) 240.dp else 220.dp
            val columns = responsiveGridColumnCount(
                availableWidth = maxWidth - LocalWideSafeInset.current - 32.dp,
                maximumColumns = if (wide) 6 else 3,
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().pageNestedScroll(),
                contentPadding = PaddingValues(top = 12.dp, bottom = if (wide) 112.dp else 200.dp).withPageTopPadding(),
            ) {
                item(key = "recommendation_title") {
                    HomeSectionHeader("推荐")
                }
                if (recommendations.isEmpty()) {
                    item(key = "recommendation_empty") {
                        EmptyHomeCard {
                            controller.selectTab(MainTab.SETTINGS)
                            controller.openSettingsPage(SettingsPage.SCAN_MUSIC)
                        }
                    }
                } else {
                    item(key = "recommendations") {
                        val pagerState = rememberPagerState(pageCount = { recommendations.size })
                        val pagerScope = rememberCoroutineScope()
                        var dragDistance = 0f
                        var wheelDistance = 0f
                        HorizontalPager(
                            state = pagerState,
                            pageSize = PageSize.Fixed(artworkSize),
                            contentPadding = PaddingValues(start = LocalWideSafeInset.current + 16.dp, end = 16.dp),
                            pageSpacing = 12.dp,
                            beyondViewportPageCount = 1,
                            modifier = Modifier.fillMaxWidth().height(artworkSize + 70.dp)
                                .pointerInput(pagerState) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent(PointerEventPass.Initial)
                                            if (event.type == PointerEventType.Scroll && event.keyboardModifiers.isShiftPressed) {
                                                val scrollDelta = event.changes.firstOrNull()?.scrollDelta
                                                val delta = scrollDelta?.let { if (it.y != 0f) it.y else it.x } ?: 0f
                                                if (delta != 0f) {
                                                    if (wheelDistance != 0f && (wheelDistance > 0f) != (delta > 0f)) wheelDistance = 0f
                                                    wheelDistance += delta
                                                    if (abs(wheelDistance) >= 1f) {
                                                        val direction = if (wheelDistance > 0f) 1 else -1
                                                        wheelDistance = 0f
                                                        val target = (pagerState.targetPage + direction).coerceIn(0, recommendations.lastIndex)
                                                        if (target != pagerState.targetPage) {
                                                            pagerScope.launch { pagerState.animateScrollToPage(target) }
                                                        }
                                                    }
                                                }
                                                event.changes.forEach { it.consume() }
                                            }
                                        }
                                    }
                                }
                                .pointerInput(pagerState) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { dragDistance = 0f },
                                        onDragEnd = {
                                            val target = if (abs(dragDistance) > 48f) {
                                                (pagerState.currentPage + if (dragDistance < 0f) 1 else -1)
                                                    .coerceIn(0, recommendations.lastIndex)
                                            } else {
                                                pagerState.currentPage
                                            }
                                            pagerScope.launch { pagerState.animateScrollToPage(target) }
                                        },
                                    ) { _, delta ->
                                        dragDistance += delta
                                        pagerScope.launch { pagerState.scroll { scrollBy(-delta) } }
                                    }
                                },
                            userScrollEnabled = false,
                            key = { recommendations[it].id },
                        ) { page ->
                            RecommendationCard(
                                track = recommendations[page],
                                artworkSize = artworkSize,
                                onClick = { controller.play(recommendations[page], recommendations) },
                            )
                        }
                    }
                }
                item(key = "playlists_title") {
                    HomeSectionHeader(
                        title = "歌单",
                        topPadding = 20.dp,
                        onClick = { controller.selectShortcut(LibraryShortcut.PLAYLISTS, fromHome = true) },
                    )
                }
                item(key = "playlists") {
                    if (playlists.isEmpty()) {
                        EmptyPlaylistCard(onCreatePlaylist = { showCreatePlaylist = true })
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(start = LocalWideSafeInset.current).padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            playlists.chunked(columns).forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    row.forEach { playlist ->
                                        PlaylistCard(
                                            playlist = playlist,
                                            onClick = {
                                                if (playlist.id.startsWith("folder:")) {
                                                    controller.openDetail(DetailType.FOLDER, playlist.name)
                                                } else {
                                                    controller.openDetail(DetailType.PLAYLIST, playlist.id)
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(columns - row.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    PlaylistNameDialog(
        show = showCreatePlaylist,
        title = "新建歌单",
        backdrop = LocalMeloxBackdrop.current,
        onDismiss = { showCreatePlaylist = false },
        onConfirm = { name ->
            controller.createPlaylist(name)
            showCreatePlaylist = false
        },
    )
}

internal fun homeRecommendations(tracks: List<Track>, seed: Int): List<Track> =
    tracks.distinctBy(Track::id).sortedBy(Track::id).shuffled(Random(seed)).take(15)

@Composable
private fun HomeSectionHeader(title: String, topPadding: Dp = 16.dp, onClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(start = LocalWideSafeInset.current)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    )
                } else Modifier,
            )
            .padding(start = 28.dp, top = topPadding, end = 28.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MiuixTheme.textStyles.title4,
            fontWeight = FontWeight.Medium,
        )
        if (onClick != null) {
            Icon(
                imageVector = MiuixIcons.Symbol.Next.toImageVector(),
                contentDescription = "打开$title",
                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        }
    }
}

@Composable
private fun RecommendationCard(
    track: Track,
    artworkSize: Dp,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.width(artworkSize).height(artworkSize + 70.dp),
        cornerRadius = 20.dp,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(color = Color(0xFF25262B), contentColor = Color.White),
        pressFeedbackType = PressFeedbackType.Tilt,
        onClick = onClick,
    ) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp))) {
            TrackArtwork(
                track = track,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(0.dp),
                resolution = ArtworkResolution.LARGE,
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.04f),
                            Color.Black.copy(alpha = 0.78f),
                        ),
                        startY = 0f,
                        endY = Float.POSITIVE_INFINITY,
                    ),
                ),
            )
            Column(
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = track.title,
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artist ?: "未知艺术家",
                    style = MiuixTheme.textStyles.footnote1,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

data class PlaylistSummary(
    val id: String,
    val name: String,
    val tracks: List<Track>,
    val customCover: Path? = null,
)

@Composable
fun PlaylistCard(
    playlist: PlaylistSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        insideMargin = PaddingValues(8.dp),
        colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceVariant),
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = onClick,
    ) {
        PlaylistArtwork(playlist.tracks.take(3), playlist.customCover)
        Text(
            text = playlist.name,
            modifier = Modifier.padding(start = 6.dp, top = 12.dp),
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "${playlist.tracks.size} 首",
            modifier = Modifier.padding(start = 6.dp, top = 2.dp, bottom = 6.dp),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun PlaylistArtwork(tracks: List<Track>, customCover: Path? = null) {
    Box(
        modifier = Modifier.fillMaxWidth().aspectRatio(3f / 2f).clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.secondaryContainer),
    ) {
        if (customCover != null) {
            CustomPlaylistCover(customCover)
        } else when (tracks.size) {
            0 -> {
                Icon(
                    imageVector = MiuixIcons.Symbol.Item.toImageVector(),
                    contentDescription = null,
                    modifier = Modifier.align(Alignment.Center).size(32.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            1 -> TrackArtwork(tracks[0], Modifier.fillMaxSize(), RoundedCornerShape(0.dp))
            else -> {
                Row(Modifier.fillMaxSize()) {
                    TrackArtwork(tracks[0], Modifier.weight(2f).fillMaxHeight(), RoundedCornerShape(0.dp))
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        TrackArtwork(tracks[1], Modifier.weight(1f).fillMaxWidth(), RoundedCornerShape(0.dp))
                        if (tracks.size > 2) {
                            TrackArtwork(tracks[2], Modifier.weight(1f).fillMaxWidth(), RoundedCornerShape(0.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CustomPlaylistCover(path: Path) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, path) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                decodeArtwork(Files.readAllBytes(path), ArtworkResolution.LARGE.maxDimension)?.asComposeImageBitmap()
            }.getOrNull()
        }
    }
    bitmap?.let {
        Image(
            bitmap = it,
            contentDescription = "自定义歌单封面",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
    }
}

@Composable
private fun EmptyPlaylistCard(onCreatePlaylist: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth()
            .padding(start = LocalWideSafeInset.current)
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        cornerRadius = 20.dp,
    ) {
        Column {
            Column(
                modifier = Modifier.fillMaxWidth().height(160.dp).padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.weight(2f))
                Icon(
                    imageVector = MiuixIcons.Symbol.Item.toImageVector(),
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                    tint = MiuixTheme.colorScheme.disabledOnSecondaryVariant,
                )
                Spacer(Modifier.weight(1f))
                Column {
                    Text(
                        "暂时没有歌单",
                        style = MiuixTheme.textStyles.title4,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Text(
                        "可创建歌单对音乐整理分类",
                        modifier = Modifier.padding(top = 4.dp),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Spacer(Modifier.weight(4f))
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
            BasicComponent(
                insideMargin = PaddingValues(horizontal = 20.dp),
                onClick = onCreatePlaylist,
            ) {
                Text(
                    "新建歌单",
                    style = MiuixTheme.textStyles.button,
                    color = MiuixTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun EmptyHomeCard(onOpenScanSettings: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth()
            .padding(start = LocalWideSafeInset.current)
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
        cornerRadius = 20.dp,
    ) {
        Column {
            Column(
                modifier = Modifier.fillMaxWidth().height(160.dp).padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.weight(2f))
                Icon(
                    imageVector = MiuixIcons.Symbol.Wallpaper.toImageVector(),
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                    tint = MiuixTheme.colorScheme.disabledOnSecondaryVariant,
                )
                Spacer(Modifier.weight(1f))
                Column {
                    Text(
                        "暂时没有音乐",
                        style = MiuixTheme.textStyles.title4,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Text(
                        "将在扫描音乐后随机推荐",
                        modifier = Modifier.padding(top = 4.dp),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Spacer(Modifier.weight(4f))
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
            BasicComponent(
                insideMargin = PaddingValues(horizontal = 20.dp),
                onClick = onOpenScanSettings,
            ) {
                Text(
                    "扫描音乐",
                    style = MiuixTheme.textStyles.button,
                    color = MiuixTheme.colorScheme.primary,
                )
            }
        }
    }
}

package com.melox.player.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.melox.player.AppController
import com.melox.player.DetailType
import com.melox.player.AppUiState
import com.melox.player.LibraryShortcut
import com.melox.player.AlbumSortConfig
import com.melox.player.AlbumSortField
import com.melox.player.ArtistSortConfig
import com.melox.player.ArtistSortField
import com.melox.player.FolderSortConfig
import com.melox.player.FolderSortField
import com.melox.player.model.ArtistGroup
import com.melox.player.model.Track
import com.melox.player.model.buildArtistGroups
import java.nio.file.Path
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.icon.symbol.Next
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import kotlinx.coroutines.launch

internal enum class LibrarySectionTab(val title: String) {
    ALBUMS("专辑"),
    ARTISTS("艺术家"),
    FOLDERS("文件夹"),
}

@Composable
internal fun LibraryOverviewScreen(
    controller: AppController,
    state: AppUiState,
    wide: Boolean,
    initialSection: LibrarySectionTab? = null,
) {
    var section by remember(initialSection) { mutableStateOf(initialSection ?: state.librarySection.toLibrarySection()) }
    val pagerState = rememberPagerState(initialPage = section.ordinal) { LibrarySectionTab.entries.size }
    val scope = rememberCoroutineScope()
    LaunchedEffect(section) {
        controller.setLibrarySection(
            when (section) {
                LibrarySectionTab.ALBUMS -> LibraryShortcut.ALBUMS
                LibrarySectionTab.ARTISTS -> LibraryShortcut.ARTISTS
                LibrarySectionTab.FOLDERS -> LibraryShortcut.FOLDERS
            },
        )
    }
    val initialContentScrolled = remember(initialSection) {
        val currentSection = initialSection ?: state.librarySection.toLibrarySection()
        val key = when (currentSection) {
            LibrarySectionTab.ALBUMS -> "library_albums"
            LibrarySectionTab.ARTISTS -> "library_artists"
            LibrarySectionTab.FOLDERS -> "library_folders"
        }
        controller.scrollPosition(key).let { it.index > 0 || it.offset > 0 }
    }
    PageFrame(
        title = "音乐库",
        wide = wide,
        contentNestedScroll = true,
        initialContentScrolled = initialContentScrolled,
        actions = {
            LibrarySortButton(
                section = section,
                state = state,
                controller = controller,
            )
        },
        bottomContent = {
            LibrarySectionTabs(
                selected = section,
                onSelect = { target ->
                    section = target
                    scope.launch {
                        pagerState.animateScrollToPage(
                            page = target.ordinal,
                            animationSpec = spring(
                                stiffness = 322.2f,
                                dampingRatio = 32.31f / (2f * kotlin.math.sqrt(322.2f)),
                                visibilityThreshold = 0.5f,
                            ),
                        )
                    }
                },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        },
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = false,
            overscrollEffect = null,
            verticalAlignment = Alignment.Top,
        ) { page ->
            val active = section.ordinal == page
            when (LibrarySectionTab.entries[page]) {
                LibrarySectionTab.ALBUMS -> AlbumLibraryGrid(controller, state, wide, active)
                LibrarySectionTab.ARTISTS -> ArtistLibraryList(controller, state, wide, active)
                LibrarySectionTab.FOLDERS -> FolderLibraryList(controller, state, wide, active)
            }
        }
    }
}

@Composable
private fun LibrarySectionTabs(
    selected: LibrarySectionTab,
    onSelect: (LibrarySectionTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val backdrop = LocalMeloxBackdrop.current ?: rememberLayerBackdrop()
    val scrolled = LocalPageContentScrolled.current?.value ?: false
    val surfaceAlpha by animateFloatAsState(if (scrolled) 1f else 0f)
    GlassSegmentedTabRow(
        tabs = LibrarySectionTab.entries.map { it.title },
        selectedIndex = selected.ordinal,
        onSelect = { onSelect(LibrarySectionTab.entries[it]) },
        backdrop = backdrop,
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp),
        surfaceAlpha = if (LocalMeloxBackdrop.current != null) surfaceAlpha else 0f,
    )
}

@Composable
private fun AlbumLibraryGrid(controller: AppController, state: AppUiState, wide: Boolean, active: Boolean) {
    val albums = remember(state.tracks, state.albumSortConfig) {
        state.tracks.groupBy { it.album ?: "未知专辑" }.entries.sortedAlbumGroups(state.albumSortConfig)
    }
    val gridState = rememberPersistentLazyGridState(controller, "library_albums")
    PageScrollToTop(active) { gridState.scrollToItem(0) }
    SyncPageScrollState(gridState, wide, active = active)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = responsiveGridColumnCount(
            availableWidth = maxWidth - 32.dp,
            minimumCellWidth = if (wide) 160.dp else 140.dp,
            maximumColumns = if (wide) 5 else 3,
        )
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize().pageNestedScroll(),
            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 160.dp).withPageTopPadding(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(albums, key = { it.key }) { album ->
                AlbumCard(
                    name = album.key,
                    cover = album.value.first(),
                    trackCount = album.value.size,
                    onClick = { controller.openDetail(DetailType.ALBUM, album.key) },
                )
            }
        }
    }
}

@Composable
internal fun AlbumCard(
    name: String,
    cover: Track,
    trackCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 0.dp,
        onClick = onClick,
        pressFeedbackType = PressFeedbackType.Sink,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(
            color = Color.Transparent,
            contentColor = MiuixTheme.colorScheme.onSurface,
        ),
    ) {
        Column {
            TrackArtwork(
                track = cover,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                shape = RoundedCornerShape(18.dp),
                resolution = ArtworkResolution.LARGE,
            )
            Text(
                text = name,
                modifier = Modifier.padding(start = 6.dp, top = 6.dp, end = 6.dp),
                style = MiuixTheme.textStyles.body2,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$trackCount 首",
                modifier = Modifier.padding(start = 6.dp, top = 2.dp),
                style = MiuixTheme.textStyles.footnote1.copy(fontSize = 12.sp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun ArtistLibraryList(controller: AppController, state: AppUiState, wide: Boolean, active: Boolean) {
    val artists = remember(state.tracks, state.artistSortConfig) {
        buildArtistGroups(state.tracks).sortedArtistGroups(state.artistSortConfig)
    }
    if (wide) {
        val gridState = rememberPersistentLazyGridState(controller, "library_artists_grid")
        PageScrollToTop(active) { gridState.scrollToItem(0) }
        SyncPageScrollState(gridState, wide = true, active = active)
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(360.dp),
            modifier = Modifier.fillMaxSize().pageNestedScroll(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 160.dp).withPageTopPadding(),
        ) {
            items(artists, key = { it.key }) { artist ->
                ArtistLibraryRow(artist = artist, onClick = { controller.openDetail(DetailType.ARTIST, artist.name) })
            }
        }
    } else {
        val listState = rememberPersistentLazyListState(controller, "library_artists")
        PageScrollToTop(active) { listState.scrollToItem(0) }
        SyncPageScrollState(listState, wide = false, active = active)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().pageNestedScroll(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 160.dp).withPageTopPadding(),
        ) {
            items(artists, key = { it.key }) { artist ->
                ArtistLibraryRow(artist = artist, onClick = { controller.openDetail(DetailType.ARTIST, artist.name) })
            }
        }
    }
}

@Composable
private fun ArtistLibraryRow(artist: ArtistGroup, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, top = 8.dp, end = 28.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtwork(
            track = artist.tracks.first(),
            modifier = Modifier.size(48.dp),
            shape = CircleShape,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = artist.name,
                style = MiuixTheme.textStyles.headline2,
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
        Icon(
            imageVector = MiuixIcons.Symbol.Next.toImageVector(),
            contentDescription = null,
            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
private fun FolderLibraryList(controller: AppController, state: AppUiState, wide: Boolean, active: Boolean) {
    val folders = remember(state.tracks, state.folderSortConfig) {
        state.tracks.groupBy { it.path.parent?.fileName?.toString() ?: "音乐目录" }.entries.sortedFolderGroups(state.folderSortConfig)
    }
    var pendingFolder by remember { mutableStateOf<Pair<String, Path>?>(null) }
    val listState = rememberPersistentLazyListState(controller, "library_folders")
    PageScrollToTop(active) { listState.scrollToItem(0) }
    SyncPageScrollState(listState, wide, active = active)
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageNestedScroll(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 160.dp).withPageTopPadding(),
    ) {
        items(folders, key = { it.key }) { folder ->
            val folderPath = folder.value.first().path.parent
            Row(
                modifier = Modifier.fillMaxWidth()
                    .combinedClickable(
                        onClick = { controller.openDetail(DetailType.FOLDER, folder.key) },
                        onLongClick = { pendingFolder = folder.key to folderPath },
                    )
                    .pointerInput(folder.key) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type == PointerEventType.Press && event.button == PointerButton.Secondary) {
                                    event.changes.forEach { it.consume() }
                                    pendingFolder = folder.key to folderPath
                                }
                            }
                        }
                    }
                    .padding(start = 30.dp, top = 16.dp, end = 28.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.FolderFill.toImageVector(),
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                    tint = Color(0xFFFFC107),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = folder.key,
                        style = MiuixTheme.textStyles.body1,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${folder.value.size} 首",
                        style = MiuixTheme.textStyles.footnote1.copy(fontSize = 12.sp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Icon(
                    imageVector = MiuixIcons.Symbol.Next.toImageVector(),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                )
            }
        }
    }
    ConfirmSettingsDialog(
        show = pendingFolder != null,
        title = "隐藏文件夹",
        summary = "是否要隐藏文件夹 ${pendingFolder?.second?.toString().orEmpty()} 的所有歌曲？",
        onDismiss = { pendingFolder = null },
        onConfirm = { pendingFolder?.let { controller.hideFolder(it.second) } },
    )
}

private fun Iterable<Map.Entry<String, List<Track>>>.sortedAlbumGroups(config: AlbumSortConfig): List<Map.Entry<String, List<Track>>> {
    val comparator = when (config.field) {
        AlbumSortField.ALBUM -> compareBy<Map.Entry<String, List<Track>>> { it.key.lowercase() }
        AlbumSortField.ALBUM_ARTIST -> compareBy<Map.Entry<String, List<Track>>> {
            (it.value.firstOrNull()?.albumArtist ?: it.value.firstOrNull()?.artist).orEmpty().lowercase()
        }
        AlbumSortField.SONG_COUNT -> compareBy<Map.Entry<String, List<Track>>> { it.value.size }
        AlbumSortField.YEAR -> compareBy<Map.Entry<String, List<Track>>> { entry -> entry.value.firstNotNullOfOrNull { it.year } ?: 0 }
    }.thenBy { it.key.lowercase() }
    return sortedWith(if (config.descending) comparator.reversed() else comparator)
}

private fun List<ArtistGroup>.sortedArtistGroups(config: ArtistSortConfig): List<ArtistGroup> {
    val comparator = when (config.field) {
        ArtistSortField.NAME -> compareBy<ArtistGroup> { it.name.lowercase() }
        ArtistSortField.SONG_COUNT -> compareBy<ArtistGroup> { it.tracks.size }
        ArtistSortField.ALBUM_COUNT -> compareBy<ArtistGroup> { group -> group.tracks.map { it.album }.distinct().size }
    }.thenBy { it.name.lowercase() }
    return sortedWith(if (config.descending) comparator.reversed() else comparator)
}

internal fun Iterable<Map.Entry<String, List<Track>>>.sortedFolderGroups(config: FolderSortConfig): List<Map.Entry<String, List<Track>>> {
    val comparator = when (config.field) {
        FolderSortField.NAME -> compareBy<Map.Entry<String, List<Track>>> { it.key.lowercase() }
        FolderSortField.SONG_COUNT -> compareBy<Map.Entry<String, List<Track>>> { it.value.size }
    }.thenBy { it.key.lowercase() }
    return sortedWith(if (config.descending) comparator.reversed() else comparator)
}

internal fun LibraryShortcut.toLibrarySection(): LibrarySectionTab = when (this) {
    LibraryShortcut.ALBUMS -> LibrarySectionTab.ALBUMS
    LibraryShortcut.ARTISTS -> LibrarySectionTab.ARTISTS
    LibraryShortcut.FOLDERS -> LibrarySectionTab.FOLDERS
    LibraryShortcut.PLAYLISTS -> LibrarySectionTab.ALBUMS
}

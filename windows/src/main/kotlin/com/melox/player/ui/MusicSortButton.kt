package com.melox.player.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.melox.player.AlbumSortField
import com.melox.player.AppController
import com.melox.player.AppUiState
import com.melox.player.ArtistSortField
import com.melox.player.FolderSortField
import com.melox.player.MusicSortConfig
import com.melox.player.MusicSortField
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun MusicSortButton(
    config: MusicSortConfig,
    onConfigChange: (MusicSortConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fields = DropdownEntry(
        items = MusicSortField.entries.filterNot { it == MusicSortField.FILE_SIZE }.map { field ->
            DropdownItem(
                text = field.title,
                selected = config.field == field,
                onClick = { onConfigChange(config.copy(field = field)) },
            )
        },
    )
    val direction = DropdownEntry(
        items = listOf(
            DropdownItem(
                text = "倒序",
                selected = config.descending,
                onClick = { onConfigChange(config.copy(descending = !config.descending)) },
            ),
        ),
    )
    SortMenuButton(entries = listOf(fields, direction), modifier = modifier)
}

@Composable
internal fun LibrarySortButton(
    section: LibrarySectionTab,
    state: AppUiState,
    controller: AppController,
) {
    val entries = when (section) {
        LibrarySectionTab.ALBUMS -> {
            val config = state.albumSortConfig
            listOf(
                DropdownEntry(
                    items = AlbumSortField.entries.map { field ->
                        DropdownItem(
                            text = field.title,
                            selected = config.field == field,
                            onClick = { controller.setAlbumSortConfig(config.copy(field = field)) },
                        )
                    },
                ),
                DropdownEntry(
                    items = listOf(
                        DropdownItem(
                            text = "倒序",
                            selected = config.descending,
                            onClick = { controller.setAlbumSortConfig(config.copy(descending = !config.descending)) },
                        ),
                    ),
                ),
            )
        }
        LibrarySectionTab.ARTISTS -> {
            val config = state.artistSortConfig
            listOf(
                DropdownEntry(
                    items = ArtistSortField.entries.map { field ->
                        DropdownItem(
                            text = field.title,
                            selected = config.field == field,
                            onClick = { controller.setArtistSortConfig(config.copy(field = field)) },
                        )
                    },
                ),
                DropdownEntry(
                    items = listOf(
                        DropdownItem(
                            text = "倒序",
                            selected = config.descending,
                            onClick = { controller.setArtistSortConfig(config.copy(descending = !config.descending)) },
                        ),
                    ),
                ),
            )
        }
        LibrarySectionTab.FOLDERS -> {
            val config = state.folderSortConfig
            listOf(
                DropdownEntry(
                    items = FolderSortField.entries.map { field ->
                        DropdownItem(
                            text = field.title,
                            selected = config.field == field,
                            onClick = { controller.setFolderSortConfig(config.copy(field = field)) },
                        )
                    },
                ),
                DropdownEntry(
                    items = listOf(
                        DropdownItem(
                            text = "倒序",
                            selected = config.descending,
                            onClick = { controller.setFolderSortConfig(config.copy(descending = !config.descending)) },
                        ),
                    ),
                ),
            )
        }
    }
    SortMenuButton(entries = entries)
}

@Composable
private fun SortMenuButton(
    entries: List<DropdownEntry>,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val anchor = rememberGlassPopupAnchor()
    val buttonSize = GlassTopAppBarDefaults.ButtonSize
    val iconContent: @Composable () -> Unit = {
        Icon(
            imageVector = MiuixIcons.Symbol.Tune.toImageVector(),
            contentDescription = "排序",
            modifier = Modifier.size(28.dp),
            tint = MiuixTheme.colorScheme.onSurface,
        )
    }
    GlassIconButton(
        onClick = { expanded = !expanded },
        modifier = modifier.glassPopupAnchor(anchor, cornerRadius = buttonSize / 2, floating = true),
        size = buttonSize,
    ) {
        Box(Modifier.glassPopupAnchorContent(anchor)) {
            iconContent()
        }
    }
    GlassToolbarMenu(
        show = expanded,
        anchor = anchor,
        entries = entries,
        anchorContent = iconContent,
        onDismiss = { expanded = false },
    )
}

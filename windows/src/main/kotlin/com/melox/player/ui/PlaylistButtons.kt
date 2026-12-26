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
import com.melox.player.PlaylistSortConfig
import com.melox.player.PlaylistSortField
import com.melox.player.playlist.PlaylistFileFormat
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
private fun PlaylistMenuButton(
    entries: List<DropdownEntry>,
    contentDescription: String,
    icon: @Composable () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val anchor = rememberGlassPopupAnchor()
    val buttonSize = GlassTopAppBarDefaults.ButtonSize
    GlassIconButton(
        onClick = { expanded = !expanded },
        modifier = Modifier.glassPopupAnchor(anchor, cornerRadius = buttonSize / 2, floating = true),
        size = buttonSize,
    ) {
        Box(Modifier.glassPopupAnchorContent(anchor)) {
            Icon(
                imageVector = MiuixIcons.Symbol.More.toImageVector(),
                contentDescription = contentDescription,
                modifier = Modifier.size(28.dp),
                tint = MiuixTheme.colorScheme.onSurface,
            )
        }
    }
    GlassToolbarMenu(
        show = expanded,
        anchor = anchor,
        entries = entries,
        anchorContent = icon,
        onDismiss = { expanded = false },
    )
}

@Composable
fun PlaylistOverviewMenuButton(
    onCreate: () -> Unit,
    onImport: () -> Unit,
) {
    val icon: @Composable () -> Unit = {
        Icon(MiuixIcons.Symbol.More.toImageVector(), "歌单操作", modifier = Modifier.size(28.dp))
    }
    PlaylistMenuButton(
        entries = listOf(
            DropdownEntry(
                items = listOf(
                    DropdownItem(text = "新建歌单", onClick = onCreate),
                    DropdownItem(text = "导入歌单", summary = "M3U8 / M3U / TXT", onClick = onImport),
                ),
            ),
        ),
        contentDescription = "歌单操作",
        icon = icon,
    )
}

@Composable
fun PlaylistDetailMenuButton(
    onRename: () -> Unit,
    onCustomCover: () -> Unit,
    onDelete: () -> Unit,
    onExport: (PlaylistFileFormat) -> Unit,
    onRestoreDefaultCover: (() -> Unit)? = null,
) {
    val icon: @Composable () -> Unit = {
        Icon(MiuixIcons.Symbol.More.toImageVector(), "歌单操作", modifier = Modifier.size(28.dp))
    }
    PlaylistMenuButton(
        entries = listOf(
            DropdownEntry(
                items = listOf(
                    DropdownItem(text = "重命名", onClick = onRename),
                    DropdownItem(text = "自定义封面", onClick = onCustomCover),
                    *listOfNotNull(
                        onRestoreDefaultCover?.let {
                            DropdownItem(text = "恢复默认封面", onClick = it)
                        },
                    ).toTypedArray(),
                    DropdownItem(text = "删除歌单", onClick = onDelete),
                ),
            ),
            DropdownEntry(
                items = listOf(
                    DropdownItem(
                        text = "导出",
                        children = PlaylistFileFormat.entries.map { format ->
                            DropdownItem(
                                text = if (format == PlaylistFileFormat.TXT_DETAILS) "TXT 信息" else format.extension.uppercase(),
                                onClick = { onExport(format) },
                            )
                        },
                    ),
                ),
            ),
        ),
        contentDescription = "歌单操作",
        icon = icon,
    )
}

@Composable
fun PlaylistSortButton(
    config: PlaylistSortConfig,
    onConfigChange: (PlaylistSortConfig) -> Unit,
) {
    val fields = DropdownEntry(
        items = PlaylistSortField.entries.map { field ->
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
        modifier = Modifier.glassPopupAnchor(anchor, cornerRadius = buttonSize / 2, floating = true),
        size = buttonSize,
    ) {
        Box(Modifier.glassPopupAnchorContent(anchor)) { iconContent() }
    }
    GlassToolbarMenu(
        show = expanded,
        anchor = anchor,
        entries = listOf(fields, direction),
        anchorContent = iconContent,
        onDismiss = { expanded = false },
    )
}

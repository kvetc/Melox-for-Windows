package com.melox.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.melox.player.AppController
import com.melox.player.AppUiState
import com.melox.player.QueueInsertion
import com.melox.player.model.Track
import com.melox.player.model.buildArtistGroups
import com.melox.player.model.displayArtistName
import com.melox.player.model.participatingArtistGroups
import com.melox.player.settings.shouldUseRightClickMenu
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AccountsSync
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.AddCircle
import top.yukonga.miuix.kmp.icon.symbol.Album2
import top.yukonga.miuix.kmp.icon.symbol.CopyEditPoint
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.symbol.toImageVector

private enum class TrackContextMutation { HIDE, DELETE }

@Composable
fun TrackContextMenuArea(
    controller: AppController,
    state: AppUiState,
    track: Track,
    wide: Boolean,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (!enabled || !shouldUseRightClickMenu(state.settings.rightClickMenuStyle, wide)) {
        content()
        return
    }
    val artists = remember(state.tracks, track) {
        participatingArtistGroups(track, buildArtistGroups(state.tracks))
    }
    var createPlaylistVisible by remember(track) { mutableStateOf(false) }
    var mutation by remember(track) { mutableStateOf<TrackContextMutation?>(null) }
    val backdrop = LocalMeloxBackdrop.current
    val entries = buildList {
        add(
            GlassMenuEntry(
                text = "添加到队列",
                icon = MiuixIcons.Symbol.AddCircle.toImageVector(),
                children = listOf(
                    GlassMenuEntry(text = "当前播放后", icon = MiuixIcons.Symbol.Add.toImageVector()) {
                        controller.addToQueue(track, QueueInsertion.CURRENT_NEXT)
                    },
                    GlassMenuEntry(text = "上次插播后", icon = MiuixIcons.Symbol.Add.toImageVector()) {
                        controller.addToQueue(track, QueueInsertion.LAST_INSERTED_NEXT)
                    },
                    GlassMenuEntry(text = "队列末尾", icon = MiuixIcons.Symbol.Add.toImageVector()) {
                        controller.addToQueue(track, QueueInsertion.END)
                    },
                ),
            ),
        )
        add(
            GlassMenuEntry(
                text = "添加到歌单",
                icon = MiuixIcons.Symbol.CopyEditPoint.toImageVector(),
                children = buildList {
                    add(GlassMenuEntry(text = "新建歌单", icon = MiuixIcons.Symbol.Add.toImageVector()) {
                        createPlaylistVisible = true
                    })
                    state.userPlaylists.forEach { playlist ->
                        add(GlassMenuEntry(text = playlist.name, icon = MiuixIcons.Symbol.Playlist.toImageVector()) {
                            controller.addToUserPlaylist(playlist, track)
                        })
                    }
                },
            ),
        )
        track.album?.let { album ->
            add(GlassMenuEntry(text = "专辑：$album", icon = MiuixIcons.Symbol.Album2.toImageVector(), dividerBefore = true) {
                controller.openTrackAlbum(track)
            })
        }
        if (track.artist != null) {
            if (artists.size > 1) {
                add(
                    GlassMenuEntry(
                        text = "艺术家",
                        icon = MiuixIcons.Symbol.AccountsSync.toImageVector(),
                        children = artists.map { artist ->
                            GlassMenuEntry(text = artist.name, icon = MiuixIcons.Symbol.AccountsSync.toImageVector()) {
                                controller.openArtist(artist.name)
                            }
                        },
                    ),
                )
            } else {
                val artist = artists.singleOrNull()?.name ?: displayArtistName(track.artist)
                add(GlassMenuEntry(text = "艺术家：$artist", icon = MiuixIcons.Symbol.AccountsSync.toImageVector()) {
                    controller.openArtist(artist)
                })
            }
        }
        add(GlassMenuEntry(text = "打开文件位置", icon = MiuixIcons.Symbol.Share.toImageVector(), dividerBefore = true) {
            controller.openFileLocation(track)
        })
        add(GlassMenuEntry(text = "歌曲信息", icon = MiuixIcons.Symbol.Info.toImageVector()) {
            controller.openTrackInfo(track)
        })
        add(GlassMenuEntry(text = "隐藏歌曲", icon = MiuixIcons.Symbol.Hide.toImageVector()) {
            mutation = TrackContextMutation.HIDE
        })
        add(GlassMenuEntry(text = "删除歌曲", icon = MiuixIcons.Symbol.Delete.toImageVector()) {
            mutation = TrackContextMutation.DELETE
        })
    }
    GlassContextMenuArea(entries = entries, content = content)
    PlaylistNameDialog(
        show = createPlaylistVisible,
        title = "新建歌单",
        backdrop = backdrop,
        onDismiss = { createPlaylistVisible = false },
        onConfirm = { name ->
            controller.createUserPlaylist(name, track)
            createPlaylistVisible = false
        },
    )
    GlassDialog(
        show = mutation != null,
        backdrop = backdrop,
        title = if (mutation == TrackContextMutation.DELETE) "删除歌曲" else "隐藏歌曲",
        summary = if (mutation == TrackContextMutation.DELETE) {
            "确定从磁盘删除“${track.title}”吗？"
        } else {
            "确定隐藏“${track.title}”吗？"
        },
        onDismissRequest = { mutation = null },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { mutation = null }, modifier = Modifier.weight(1f)) {
                Text("取消")
            }
            Button(
                onClick = {
                    if (mutation == TrackContextMutation.DELETE) controller.deleteTrack(track)
                    else controller.hideTrack(track)
                    mutation = null
                },
                colors = ButtonDefaults.buttonColorsPrimary(),
                modifier = Modifier.weight(1f),
            ) {
                Text("确定")
            }
        }
    }
}

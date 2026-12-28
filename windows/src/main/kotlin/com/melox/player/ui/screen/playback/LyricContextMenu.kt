package com.melox.player.ui.screen.playback

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import com.melox.player.ui.GLASS_CONTEXT_MENU_LAYER_PLAYER
import com.melox.player.ui.GlassContextMenuArea
import com.melox.player.ui.GlassMenuEntry
import com.melox.player.ui.LocalSnackbarHostState
import java.awt.datatransfer.StringSelection
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.CopyEditPoint
import top.yukonga.miuix.kmp.icon.symbol.EditSubtitle
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.symbol.toImageVector

internal data class LyricCopyAction(val label: String, val text: String)

internal fun lyricCopyActions(original: String, translation: String?, romanization: String?): List<LyricCopyAction> {
    val availableTranslation = translation?.takeIf(String::isNotBlank)
    val availableRomanization = romanization?.takeIf(String::isNotBlank)
    return buildList {
        if (availableTranslation == null) {
            add(LyricCopyAction("复制歌词", original))
            availableRomanization?.let { add(LyricCopyAction("复制罗马音", it)) }
        } else {
            add(LyricCopyAction("复制原文", original))
            add(LyricCopyAction("复制翻译", availableTranslation))
            availableRomanization?.let { add(LyricCopyAction("复制罗马音", it)) }
            add(LyricCopyAction("复制原文和翻译", "$original\n$availableTranslation"))
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun LyricContextMenuArea(
    original: String,
    translation: String?,
    romanization: String?,
    content: @Composable () -> Unit,
) {
    val actions = remember(original, translation, romanization) {
        lyricCopyActions(original, translation, romanization)
    }
    val clipboard = LocalClipboard.current
    val snackbarHost = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val entries = remember(actions, clipboard, snackbarHost) {
        actions.map { action ->
            GlassMenuEntry(text = action.label, icon = lyricCopyIcon(action.label)) {
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(StringSelection(action.text)))
                    snackbarHost?.showSnackbar("已复制")
                }
            }
        }
    }
    GlassContextMenuArea(
        entries = entries,
        modifier = Modifier.fillMaxWidth(),
        layer = GLASS_CONTEXT_MENU_LAYER_PLAYER,
        content = content,
    )
}

private fun lyricCopyIcon(label: String): ImageVector = when (label) {
    "复制翻译" -> MiuixIcons.Symbol.Translate.toImageVector()
    "复制罗马音" -> MiuixIcons.Symbol.EditSubtitle.toImageVector()
    "复制原文和翻译" -> MiuixIcons.Symbol.CopyEditPoint.toImageVector()
    else -> MiuixIcons.Symbol.Copy.toImageVector()
}

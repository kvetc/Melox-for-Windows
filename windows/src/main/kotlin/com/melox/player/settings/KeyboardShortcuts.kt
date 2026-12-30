package com.melox.player.settings

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed

enum class ShortcutGroup(val title: String) {
    PLAYBACK("播放控制"),
    VOLUME("音量调节"),
    OTHER("其他"),
}

enum class ShortcutAction(
    val id: String,
    val title: String,
    val group: ShortcutGroup,
    val defaultCombo: KeyCombo,
) {
    PLAY_PAUSE("play_pause", "播放/暂停", ShortcutGroup.PLAYBACK, KeyCombo(Key.Spacebar.keyCode)),
    PREVIOUS("previous", "上一曲", ShortcutGroup.PLAYBACK, KeyCombo(Key.DirectionLeft.keyCode, ctrl = true)),
    NEXT("next", "下一曲", ShortcutGroup.PLAYBACK, KeyCombo(Key.DirectionRight.keyCode, ctrl = true)),
    SEEK_FORWARD("seek_forward", "快进 5 秒", ShortcutGroup.PLAYBACK, KeyCombo(Key.DirectionRight.keyCode)),
    SEEK_BACKWARD("seek_backward", "回退 5 秒", ShortcutGroup.PLAYBACK, KeyCombo(Key.DirectionLeft.keyCode)),
    VOLUME_UP("volume_up", "音量增加", ShortcutGroup.VOLUME, KeyCombo(Key.DirectionUp.keyCode, ctrl = true)),
    VOLUME_DOWN("volume_down", "音量减少", ShortcutGroup.VOLUME, KeyCombo(Key.DirectionDown.keyCode, ctrl = true)),
    BACK("back", "返回", ShortcutGroup.OTHER, KeyCombo(Key.Escape.keyCode)),
    SEARCH("search", "搜索", ShortcutGroup.OTHER, KeyCombo(Key.F.keyCode, ctrl = true)),
    REFRESH_LIBRARY("refresh_library", "刷新音乐库", ShortcutGroup.OTHER, KeyCombo(Key.F5.keyCode)),
}

data class KeyCombo(
    val keyCode: Long,
    val ctrl: Boolean = false,
    val shift: Boolean = false,
    val alt: Boolean = false,
    val meta: Boolean = false,
) {
    fun serialize(): String = listOf(keyCode, ctrl, shift, alt, meta).joinToString(",")

    fun matches(event: KeyEvent): Boolean =
        keyCode == event.key.keyCode &&
            ctrl == event.isCtrlPressed &&
            shift == event.isShiftPressed &&
            alt == event.isAltPressed &&
            meta == event.isMetaPressed

    fun label(): String {
        val labels = buildList {
            if (ctrl) add("Ctrl")
            if (shift) add("Shift")
            if (alt) add("Alt")
            if (meta) add("Win")
            add(keyLabel(keyCode))
        }
        return labels.joinToString(" + ")
    }

    companion object {
        fun parse(value: String?): KeyCombo? {
            val parts = value?.split(',') ?: return null
            if (parts.size != 5) return null
            val code = parts[0].toLongOrNull() ?: return null
            if (code <= 0L) return null
            val booleans = parts.drop(1).map { it.toBooleanStrictOrNull() ?: return null }
            return KeyCombo(code, booleans[0], booleans[1], booleans[2], booleans[3])
        }

        fun fromEvent(event: KeyEvent): KeyCombo? {
            if (isModifierKey(event.key.keyCode)) return null
            return KeyCombo(event.key.keyCode, event.isCtrlPressed, event.isShiftPressed, event.isAltPressed, event.isMetaPressed)
        }
    }
}

fun AppSettings.shortcutCombo(action: ShortcutAction): KeyCombo? =
    if (keyboardShortcuts.containsKey(action)) keyboardShortcuts[action] else action.defaultCombo

fun isModifierKey(keyCode: Long): Boolean = keyCode in setOf(
    Key.CtrlLeft.keyCode, Key.CtrlRight.keyCode,
    Key.ShiftLeft.keyCode, Key.ShiftRight.keyCode,
    Key.AltLeft.keyCode, Key.AltRight.keyCode,
    Key.MetaLeft.keyCode, Key.MetaRight.keyCode,
)

private fun keyLabel(code: Long): String {
    val named = listOf(
        Key.Spacebar to "空格",
        Key.DirectionLeft to "向左箭头",
        Key.DirectionRight to "向右箭头",
        Key.DirectionUp to "向上箭头",
        Key.DirectionDown to "向下箭头",
        Key.Escape to "Esc",
        Key.Enter to "回车",
        Key.Tab to "Tab",
        Key.Backspace to "退格",
        Key.Delete to "Delete",
        Key.Insert to "Insert",
        Key.MoveHome to "Home",
        Key.MoveEnd to "End",
        Key.PageUp to "Page Up",
        Key.PageDown to "Page Down",
        Key.F1 to "F1", Key.F2 to "F2", Key.F3 to "F3", Key.F4 to "F4",
        Key.F5 to "F5", Key.F6 to "F6", Key.F7 to "F7", Key.F8 to "F8",
        Key.F9 to "F9", Key.F10 to "F10", Key.F11 to "F11", Key.F12 to "F12",
        Key.A to "A", Key.B to "B", Key.C to "C", Key.D to "D", Key.E to "E", Key.F to "F",
        Key.G to "G", Key.H to "H", Key.I to "I", Key.J to "J", Key.K to "K", Key.L to "L",
        Key.M to "M", Key.N to "N", Key.O to "O", Key.P to "P", Key.Q to "Q", Key.R to "R",
        Key.S to "S", Key.T to "T", Key.U to "U", Key.V to "V", Key.W to "W", Key.X to "X",
        Key.Y to "Y", Key.Z to "Z",
        Key.Zero to "0", Key.One to "1", Key.Two to "2", Key.Three to "3", Key.Four to "4",
        Key.Five to "5", Key.Six to "6", Key.Seven to "7", Key.Eight to "8", Key.Nine to "9",
    ).firstOrNull { it.first.keyCode == code }
    return named?.second ?: Key(code).toString().removePrefix("Key(").removeSuffix(")")
}

package com.melox.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.melox.player.AppController
import com.melox.player.AppUiState
import com.melox.player.SettingsPage
import com.melox.player.settings.KeyCombo
import com.melox.player.settings.ShortcutAction
import com.melox.player.settings.ShortcutGroup
import com.melox.player.settings.shortcutCombo
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ShortcutSettingsPage(controller: AppController, state: AppUiState, wide: Boolean) {
    var editorVisible by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ShortcutAction?>(null) }
    var draft by remember { mutableStateOf<KeyCombo?>(null) }
    var conflict by remember { mutableStateOf<String?>(null) }
    var editorActionTitle by remember { mutableStateOf<String?>(null) }

    fun conflictFor(action: ShortcutAction, combo: KeyCombo?): String? {
        if (combo == null) return null
        val other = ShortcutAction.entries.firstOrNull {
            it != action && state.settings.shortcutCombo(it) == combo
        }
        return other?.let { "该组合已用于“${it.title}”" }
    }

    fun updateBinding(action: ShortcutAction, combo: KeyCombo?) {
        val next = state.settings.keyboardShortcuts.toMutableMap()
        next[action] = combo
        controller.updateSettings(state.settings.copy(keyboardShortcuts = next))
    }

    fun resetBinding(action: ShortcutAction) {
        val next = state.settings.keyboardShortcuts.toMutableMap()
        next.remove(action)
        controller.updateSettings(state.settings.copy(keyboardShortcuts = next))
    }

    fun closeEditor() {
        ShortcutRecording.listener = null
        editorVisible = false
    }

    fun finishEditor() {
        if (!editorVisible) {
            editing = null
            draft = null
            conflict = null
            editorActionTitle = null
        }
    }

    LaunchedEffect(editing, editorVisible) {
        val action = editing
        if (action == null) {
            ShortcutRecording.listener = null
        } else {
            ShortcutRecording.listener = { combo ->
                draft = combo
                conflict = conflictFor(action, combo)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { ShortcutRecording.listener = null }
    }

    SettingsPageFrame(
        controller = controller,
        state = state,
        wide = wide,
        page = SettingsPage.SHORTCUTS,
        actions = {
            ShortcutOptionsMenu {
                controller.updateSettings(state.settings.copy(keyboardShortcuts = emptyMap()))
            }
        },
    ) {
        LazyColumn(
            state = LocalSettingsListState.current ?: androidx.compose.foundation.lazy.rememberLazyListState(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 160.dp).withPageTopPadding(),
        ) {
            ShortcutGroup.entries.forEach { group ->
                item(key = "title_${group.name}") { GroupTitle(group.title) }
                item(key = "group_${group.name}") {
                    SettingsCard {
                        val actions = ShortcutAction.entries.filter { it.group == group }
                        actions.forEachIndexed { index, action ->
                            if (index > 0) Spacer(Modifier.fillMaxWidth().height(1.dp))
                            val combo = state.settings.shortcutCombo(action)
                            ShortcutRow(
                                title = action.title,
                                comboLabel = combo?.label() ?: "未设置",
                                customized = action in state.settings.keyboardShortcuts,
                                onEdit = {
                                    editorActionTitle = action.title
                                    draft = combo
                                    conflict = conflictFor(action, combo)
                                    editing = action
                                    editorVisible = true
                                },
                                onReset = { resetBinding(action) },
                            )
                        }
                    }
                }
            }
        }
    }

    val current = editing
    MeloxDialog(
        show = editorVisible && current != null,
        backdrop = LocalMeloxBackdrop.current,
        title = editorActionTitle,
        summary = "按下所需的按键组合…",
        onDismissRequest = ::closeEditor,
        onDismissFinished = ::finishEditor,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                text = draft?.label() ?: "未设置",
                style = MiuixTheme.textStyles.title3,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
            conflict?.let { message ->
                Text(
                    message,
                    color = MiuixTheme.colorScheme.error,
                    style = MiuixTheme.textStyles.body2,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = ::closeEditor, modifier = Modifier.weight(1f)) {
                    CenteredButtonText("取消")
                }
                Button(
                    onClick = {
                        draft = null
                        conflict = null
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    CenteredButtonText("清除")
                }
                Button(
                    onClick = {
                        current?.let { updateBinding(it, draft) }
                        closeEditor()
                    },
                    enabled = conflict == null,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                ) {
                    CenteredButtonText("确定")
                }
            }
        }
    }
}

@Composable
private fun CenteredButtonText(text: String) {
    Text(text, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
}

@Composable
private fun ShortcutOptionsMenu(onRestoreDefault: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val anchor = rememberGlassPopupAnchor()
    GlassIconButton(
        onClick = { expanded = true },
        modifier = Modifier.glassPopupAnchor(anchor, cornerRadius = 22.dp, floating = true),
    ) {
        Box(Modifier.glassPopupAnchorContent(anchor)) {
            Icon(MiuixIcons.Symbol.More.toImageVector(), "快捷键选项", modifier = Modifier.size(26.dp))
        }
    }
    GlassToolbarMenu(
        show = expanded,
        anchor = anchor,
        entries = listOf(
            DropdownEntry(
                listOf(
                    DropdownItem("恢复默认", onClick = {
                        expanded = false
                        onRestoreDefault()
                    }),
                ),
            ),
        ),
        anchorContent = { Icon(MiuixIcons.Symbol.More.toImageVector(), null) },
        onDismiss = { expanded = false },
    )
}

@Composable
private fun ShortcutRow(
    title: String,
    comboLabel: String,
    customized: Boolean,
    onEdit: () -> Unit,
    onReset: () -> Unit,
) {
    BasicComponent(
        title = title,
        onClick = onEdit,
        endActions = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = comboLabel, style = MiuixTheme.textStyles.body2)
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = onReset, enabled = customized, modifier = Modifier.size(34.dp)) {
                    Icon(
                        MiuixIcons.Symbol.Reset.toImageVector(),
                        contentDescription = "恢复默认",
                        modifier = Modifier.size(20.dp),
                        tint = if (customized) {
                            MiuixTheme.colorScheme.onSurfaceVariantActions
                        } else {
                            MiuixTheme.colorScheme.disabledOnSurface
                        },
                    )
                }
            }
        },
    )
}

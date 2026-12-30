package com.melox.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog

object OverlayDismissRegistry {
    private data class Entry(val modal: Boolean, val dismiss: () -> Unit)
    private val entries = LinkedHashMap<Any, Entry>()

    @Synchronized
    fun register(key: Any, modal: Boolean, dismiss: () -> Unit) {
        entries.remove(key)
        entries[key] = Entry(modal, dismiss)
    }

    @Synchronized
    fun unregister(key: Any) {
        entries.remove(key)
    }

    private fun dismissNext(modal: Boolean): Boolean {
        val callback = synchronized(this) {
            val candidate = entries.entries.lastOrNull { it.value.modal == modal } ?: return false
            entries.remove(candidate.key)
            candidate.value.dismiss
        }
        callback()
        return true
    }

    fun dismissModal(): Boolean = dismissNext(true)
    fun dismissSheet(): Boolean = dismissNext(false)
}

object ShortcutRecording {
    var listener: ((com.melox.player.settings.KeyCombo) -> Unit)? = null
}

internal class DialogTextRetainer {
    var title: String? = null
        private set
    var summary: String? = null
        private set

    fun update(show: Boolean, nextTitle: String?, nextSummary: String?) {
        if (show) {
            title = nextTitle
            summary = nextSummary
        }
    }
}

@Composable
fun MeloxDialog(
    show: Boolean,
    backdrop: Backdrop?,
    title: String? = null,
    summary: String? = null,
    onDismissRequest: (() -> Unit)?,
    onDismissFinished: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val key = remember { Any() }
    val latestDismiss by rememberUpdatedState(onDismissRequest)
    DisposableEffect(show, onDismissRequest) {
        if (show && onDismissRequest != null) {
            OverlayDismissRegistry.register(key, modal = true) { latestDismiss?.invoke() }
        }
        onDispose { OverlayDismissRegistry.unregister(key) }
    }
    val textRetainer = remember { DialogTextRetainer() }
    textRetainer.update(show, title, summary)
    GlassDialog(
        show = show,
        backdrop = backdrop,
        title = textRetainer.title,
        summary = textRetainer.summary,
        onDismissRequest = { onDismissRequest?.invoke() },
        onDismissFinished = { onDismissFinished?.invoke() },
        content = content,
    )
}

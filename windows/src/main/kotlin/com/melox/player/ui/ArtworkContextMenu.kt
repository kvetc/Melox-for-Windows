package com.melox.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import com.melox.player.library.ArtworkReader
import com.melox.player.model.Track
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Save
import top.yukonga.miuix.kmp.symbol.toImageVector

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun ArtworkContextMenuArea(
    track: Track,
    initialDirectory: Path,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val clipboard = LocalClipboard.current
    val snackbarHost = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val entries = remember(track, initialDirectory, clipboard, snackbarHost) {
        listOf(
            GlassMenuEntry(text = "复制封面", icon = MiuixIcons.Symbol.Copy.toImageVector()) {
                scope.launch {
                    val bytes = withContext(Dispatchers.IO) { ArtworkReader.read(track.path) }
                    if (bytes == null) {
                        snackbarHost?.showSnackbar("暂无封面")
                        return@launch
                    }
                    val image = artworkToBufferedImage(bytes)
                    if (image == null) {
                        snackbarHost?.showSnackbar("无法复制封面")
                        return@launch
                    }
                    clipboard.setClipEntry(ClipEntry(ArtworkImageSelection(image)))
                    snackbarHost?.showSnackbar("已复制")
                }
            },
            GlassMenuEntry(text = "保存封面", icon = MiuixIcons.Symbol.Save.toImageVector()) {
                scope.launch {
                    val bytes = withContext(Dispatchers.IO) { ArtworkReader.read(track.path) }
                    if (bytes == null) {
                        snackbarHost?.showSnackbar("暂无封面")
                        return@launch
                    }
                    val target = chooseArtworkSave(track.title, artworkFileExtension(bytes), initialDirectory)
                        ?: return@launch
                    val result = runCatching {
                        withContext(Dispatchers.IO) { Files.write(target, bytes) }
                    }
                    snackbarHost?.showSnackbar(if (result.isSuccess) "封面已保存" else "保存封面失败")
                }
            },
        )
    }
    GlassContextMenuArea(
        entries = entries,
        modifier = modifier,
        layer = GLASS_CONTEXT_MENU_LAYER_PLAYER,
        content = content,
    )
}

internal fun artworkFileExtension(bytes: ByteArray): String = when {
    bytes.size >= 8 && bytes.copyOfRange(0, 8).contentEquals(
        byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A),
    ) -> "png"
    bytes.size >= 6 && bytes.copyOfRange(0, 6).decodeToString().let { it == "GIF87a" || it == "GIF89a" } -> "gif"
    bytes.size >= 2 && bytes[0] == 0x42.toByte() && bytes[1] == 0x4D.toByte() -> "bmp"
    bytes.size >= 12 && bytes.copyOfRange(0, 4).decodeToString() == "RIFF" &&
        bytes.copyOfRange(8, 12).decodeToString() == "WEBP" -> "webp"
    else -> "jpg"
}

internal fun safeArtworkFileName(title: String): String = title
    .trim()
    .replace(Regex("[<>:\"/\\\\|?*\\x00-\\x1F]"), "_")
    .trim()
    .ifEmpty { "封面" }

internal fun artworkToBufferedImage(bytes: ByteArray): BufferedImage? {
    runCatching { ImageIO.read(ByteArrayInputStream(bytes)) }.getOrNull()?.let { return it }
    val bitmap = decodeArtwork(bytes, 4096) ?: return null
    return bitmap.use {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height) { index -> bitmap.getColor(index % width, index / width) }
        BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB).apply {
            setRGB(0, 0, width, height, pixels, 0, width)
        }
    }
}

private class ArtworkImageSelection(private val image: BufferedImage) : Transferable {
    override fun getTransferDataFlavors(): Array<DataFlavor> = arrayOf(DataFlavor.imageFlavor)

    override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = DataFlavor.imageFlavor.equals(flavor)

    override fun getTransferData(flavor: DataFlavor): Any {
        if (!isDataFlavorSupported(flavor)) throw UnsupportedFlavorException(flavor)
        return image
    }
}

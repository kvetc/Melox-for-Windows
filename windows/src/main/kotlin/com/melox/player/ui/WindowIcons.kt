package com.melox.player.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

private fun windowIcon(name: String, build: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(build).build()

private fun ImageVector.Builder.windowStroke(build: PathBuilder.() -> Unit) {
    path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2.2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = build,
    )
}

val WindowOptionsIcon: ImageVector by lazy {
    windowIcon("WindowOptions") {
        windowStroke {
            moveTo(14f, 22f)
            lineTo(18f, 2f)
            moveTo(6f, 22f)
            lineTo(10f, 2f)
            moveTo(23f, 8f)
            lineTo(3f, 8f)
            moveTo(1f, 16f)
            lineTo(21f, 16f)
        }
    }
}

val WindowCloseIcon: ImageVector by lazy {
    windowIcon("WindowClose") {
        windowStroke {
            moveTo(3.25f, 3.25f)
            lineTo(20.75f, 20.75f)
            moveTo(3.25f, 20.75f)
            lineTo(20.75f, 3.25f)
        }
    }
}

val WindowRestoreIcon: ImageVector by lazy {
    windowIcon("WindowRestore") {
        windowStroke {
            moveTo(4.5f, 6.5f)
            horizontalLineTo(15f)
            arcToRelative(2.5f, 2.5f, 0f, false, true, 2.5f, 2.5f)
            verticalLineTo(19.5f)
            arcToRelative(2.5f, 2.5f, 0f, false, true, -2.5f, 2.5f)
            horizontalLineTo(4.5f)
            arcToRelative(2.5f, 2.5f, 0f, false, true, -2.5f, -2.5f)
            verticalLineTo(9f)
            arcToRelative(2.5f, 2.5f, 0f, false, true, 2.5f, -2.5f)
            close()
            moveTo(7f, 2f)
            horizontalLineTo(18f)
            arcToRelative(4f, 4f, 0f, false, true, 4f, 4f)
            verticalLineTo(17f)
        }
    }
}

val WindowMinimizeIcon: ImageVector by lazy {
    windowIcon("WindowMinimize") {
        windowStroke {
            moveTo(2f, 12f)
            lineTo(22f, 12f)
        }
    }
}

val WindowMaximizeIcon: ImageVector by lazy {
    windowIcon("WindowMaximize") {
        windowStroke {
            moveTo(5f, 3f)
            horizontalLineTo(19f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            verticalLineTo(19f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            horizontalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            close()
        }
    }
}

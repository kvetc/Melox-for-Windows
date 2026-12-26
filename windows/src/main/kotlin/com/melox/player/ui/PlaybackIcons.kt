package com.melox.player.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.unit.dp

private fun playbackIcon(name: String, build: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(build).build()

val PlayIcon: ImageVector by lazy {
    playbackIcon("Play") {
        group(translationX = -10f, translationY = -10f) {
            path(fill = SolidColor(Color.Black)) {
                moveTo(29.1308f, 24.3584f)
                curveTo(30.3986f, 23.5779f, 31.0325f, 23.1877f, 31.249f, 22.6863f)
                curveTo(31.438f, 22.2484f, 31.438f, 21.7519f, 31.249f, 21.3141f)
                curveTo(31.0325f, 20.8126f, 30.3986f, 20.4224f, 29.1308f, 19.642f)
                lineTo(18.5658f, 13.1382f)
                curveTo(17.1866f, 12.2892f, 16.4971f, 11.8647f, 15.9287f, 11.9131f)
                curveTo(15.4332f, 11.9553f, 14.9797f, 12.2087f, 14.684f, 12.6085f)
                curveTo(14.3448f, 13.0672f, 14.3448f, 13.8769f, 14.3448f, 15.4964f)
                lineTo(14.3448f, 28.504f)
                curveTo(14.3448f, 30.1234f, 14.3448f, 30.9332f, 14.684f, 31.3918f)
                curveTo(14.9797f, 31.7917f, 15.4332f, 32.045f, 15.9287f, 32.0872f)
                curveTo(16.4971f, 32.1356f, 17.1866f, 31.7111f, 18.5657f, 30.8622f)
                lineTo(29.1308f, 24.3584f)
                close()
            }
        }
    }
}

val PauseIcon: ImageVector by lazy {
    ImageVector.Builder("Pause", 64.dp, 64.dp, 64f, 64f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(18f, 3f)
            curveTo(19.657f, 3f, 21f, 4.343f, 21f, 6f)
            verticalLineTo(59f)
            curveTo(21f, 60.657f, 19.657f, 62f, 18f, 62f)
            horizontalLineTo(12f)
            curveTo(10.343f, 62f, 9f, 60.657f, 9f, 59f)
            verticalLineTo(6f)
            curveTo(9f, 4.343f, 10.343f, 3f, 12f, 3f)
            horizontalLineTo(18f)
            close()
            moveTo(52f, 3f)
            curveTo(53.657f, 3f, 55f, 4.343f, 55f, 6f)
            verticalLineTo(59f)
            curveTo(55f, 60.657f, 53.657f, 62f, 52f, 62f)
            horizontalLineTo(46f)
            curveTo(44.343f, 62f, 43f, 60.657f, 43f, 59f)
            verticalLineTo(6f)
            curveTo(43f, 4.343f, 44.343f, 3f, 46f, 3f)
            horizontalLineTo(52f)
            close()
        }
    }.build()
}

val NextTrackIcon: ImageVector by lazy {
    playbackIcon("NextTrack") {
        path(fill = SolidColor(Color.Black)) {
            moveTo(18.3091f, 13.8933f)
            curveTo(17.9707f, 14.1245f, 17.5433f, 14.3878f, 17.0127f, 14.714f)
            lineTo(6.44606f, 21.2091f)
            curveTo(4.95244f, 22.1272f, 4.20551f, 22.586f, 3.58997f, 22.5333f)
            curveTo(3.05339f, 22.4874f, 2.56248f, 22.213f, 2.24231f, 21.78f)
            curveTo(1.87506f, 21.2832f, 1.875f, 20.4065f, 1.875f, 18.6533f)
            verticalLineTo(5.56605f)
            curveTo(1.875f, 3.80096f, 1.87505f, 2.91838f, 2.24451f, 2.42065f)
            curveTo(2.56657f, 1.9868f, 3.06019f, 1.7128f, 3.59875f, 1.66919f)
            curveTo(4.21657f, 1.61925f, 4.96545f, 2.08632f, 6.4629f, 3.02051f)
            lineTo(17.0295f, 9.61267f)
            curveTo(17.5518f, 9.93851f, 17.9741f, 10.2019f, 18.3091f, 10.4334f)
            curveTo(19.3691f, 11.1648f, 19.9f, 11.53f, 19.9f, 12.16335f)
            curveTo(19.9f, 12.7967f, 19.3691f, 13.1619f, 18.3091f, 13.8933f)
            close()
            moveTo(20.3309f, 0.75f)
            curveTo(20.8165f, 0.75f, 21.0595f, 0.749974f, 21.2582f, 0.805665f)
            curveTo(21.7622f, 0.94701f, 22.1561f, 1.34093f, 22.2975f, 1.84497f)
            curveTo(22.3532f, 2.04361f, 22.3531f, 2.28664f, 22.3531f, 2.77222f)
            verticalLineTo(21.375f)
            curveTo(22.3531f, 21.8605f, 22.3531f, 22.1032f, 22.2975f, 22.3019f)
            curveTo(22.1562f, 22.8059f, 21.7622f, 23.1998f, 21.2582f, 23.3412f)
            curveTo(21.0595f, 23.3969f, 20.8165f, 23.3972f, 20.3309f, 23.3972f)
            curveTo(19.8455f, 23.3972f, 19.6027f, 23.3969f, 19.404f, 23.3412f)
            curveTo(18.9f, 23.1998f, 18.5061f, 22.806f, 18.3648f, 22.3019f)
            curveTo(18.3091f, 22.1032f, 18.3091f, 21.8605f, 18.3091f, 21.375f)
            verticalLineTo(2.77222f)
            curveTo(18.3091f, 2.28665f, 18.309f, 2.04361f, 18.3648f, 1.84497f)
            curveTo(18.5061f, 1.34092f, 18.9f, 0.946995f, 19.404f, 0.805665f)
            curveTo(19.6027f, 0.749977f, 19.8455f, 0.75f, 20.3309f, 0.75f)
            close()
        }
    }
}

val LocateIcon: ImageVector by lazy {
    playbackIcon("Locate") {
        path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f) {
            moveTo(12f, 4f)
            curveTo(16.4f, 4f, 20f, 7.6f, 20f, 12f)
            curveTo(20f, 16.4f, 16.4f, 20f, 12f, 20f)
            curveTo(7.6f, 20f, 4f, 16.4f, 4f, 12f)
            curveTo(4f, 7.6f, 7.6f, 4f, 12f, 4f)
            close()
            moveTo(12f, 9f)
            curveTo(13.7f, 9f, 15f, 10.3f, 15f, 12f)
            curveTo(15f, 13.7f, 13.7f, 15f, 12f, 15f)
            curveTo(10.3f, 15f, 9f, 13.7f, 9f, 12f)
            curveTo(9f, 10.3f, 10.3f, 9f, 12f, 9f)
            close()
            moveTo(12f, 1f)
            lineTo(12f, 4f)
            moveTo(12f, 20f)
            lineTo(12f, 23f)
            moveTo(1f, 12f)
            lineTo(4f, 12f)
            moveTo(20f, 12f)
            lineTo(23f, 12f)
        }
    }
}

val ShuffleIcon: ImageVector by lazy {
    playbackIcon("Shuffle") {
        path(fill = SolidColor(Color.Black)) {
            moveTo(17.5f, 2.749f)
            verticalLineTo(4.225f)
            curveTo(14.37f, 4.942f, 11.8f, 7.308f, 10.89f, 10.494f)
            lineTo(10.187f, 12.956f)
            curveTo(9.334f, 15.942f, 6.605f, 18f, 3.5f, 18f)
            curveTo(2.948f, 18f, 2.5f, 18.448f, 2.5f, 19f)
            curveTo(2.5f, 19.552f, 2.948f, 20f, 3.5f, 20f)
            curveTo(7.498f, 20f, 11.012f, 17.35f, 12.11f, 13.506f)
            lineTo(12.813f, 11.044f)
            curveTo(13.476f, 8.723f, 15.274f, 6.962f, 17.5f, 6.293f)
            verticalLineTo(7.251f)
            curveTo(17.5f, 7.665f, 17.854f, 8f, 18.291f, 8f)
            curveTo(18.453f, 8f, 18.611f, 7.953f, 18.744f, 7.866f)
            lineTo(22.161f, 5.614f)
            curveTo(22.52f, 5.378f, 22.608f, 4.911f, 22.358f, 4.572f)
            curveTo(22.304f, 4.499f, 22.238f, 4.436f, 22.161f, 4.386f)
            lineTo(18.744f, 2.134f)
            curveTo(18.385f, 1.898f, 17.892f, 1.982f, 17.642f, 2.321f)
            curveTo(17.549f, 2.446f, 17.5f, 2.596f, 17.5f, 2.749f)
            close()
            moveTo(3.5f, 4f)
            curveTo(6.153f, 4f, 8.593f, 5.167f, 10.255f, 7.076f)
            curveTo(9.862f, 7.694f, 9.528f, 8.357f, 9.262f, 9.059f)
            curveTo(7.994f, 7.184f, 5.855f, 6f, 3.5f, 6f)
            curveTo(2.948f, 6f, 2.5f, 5.552f, 2.5f, 5f)
            curveTo(2.5f, 4.448f, 2.948f, 4f, 3.5f, 4f)
            close()
            moveTo(17.5f, 19.774f)
            curveTo(15.64f, 19.349f, 13.978f, 18.341f, 12.745f, 16.924f)
            curveTo(13.138f, 16.306f, 13.472f, 15.642f, 13.738f, 14.941f)
            curveTo(14.634f, 16.266f, 15.965f, 17.246f, 17.5f, 17.707f)
            verticalLineTo(16.749f)
            curveTo(17.5f, 16.596f, 17.549f, 16.447f, 17.642f, 16.321f)
            curveTo(17.892f, 15.982f, 18.385f, 15.898f, 18.744f, 16.134f)
            lineTo(22.161f, 18.386f)
            curveTo(22.238f, 18.436f, 22.304f, 18.499f, 22.358f, 18.572f)
            curveTo(22.608f, 18.912f, 22.52f, 19.378f, 22.161f, 19.614f)
            lineTo(18.744f, 21.866f)
            curveTo(18.611f, 21.953f, 18.453f, 22f, 18.291f, 22f)
            curveTo(17.854f, 22f, 17.5f, 21.665f, 17.5f, 21.251f)
            verticalLineTo(19.774f)
            close()
        }
    }
}

val PreviousTrackIcon: ImageVector by lazy {
    playbackIcon("PreviousTrack") {
        path(fill = SolidColor(Color.Black)) {
            moveTo(5.91907f, 13.8933f)
            curveTo(6.25744f, 14.1245f, 6.68486f, 14.3878f, 7.21545f, 14.714f)
            lineTo(17.7821f, 21.2091f)
            curveTo(19.2757f, 22.1272f, 20.0226f, 22.586f, 20.6382f, 22.5333f)
            curveTo(21.1747f, 22.4874f, 21.6657f, 22.213f, 21.9858f, 21.78f)
            curveTo(22.3531f, 21.2832f, 22.3531f, 20.4065f, 22.3531f, 18.6533f)
            verticalLineTo(5.56605f)
            curveTo(22.3531f, 3.80096f, 22.3531f, 2.91838f, 21.9836f, 2.42065f)
            curveTo(21.6616f, 1.9868f, 21.168f, 1.7128f, 20.6294f, 1.66919f)
            curveTo(20.0116f, 1.61925f, 19.2627f, 2.08632f, 17.7653f, 3.02051f)
            lineTo(7.19861f, 9.61267f)
            curveTo(6.67631f, 9.93851f, 6.25406f, 10.2019f, 5.91907f, 10.4334f)
            curveTo(4.85907f, 11.1648f, 4.32817f, 11.53f, 4.32817f, 12.16335f)
            curveTo(4.32817f, 12.7967f, 4.85907f, 13.1619f, 5.91907f, 13.8933f)
            close()
            moveTo(3.89723f, 0.75f)
            curveTo(3.41165f, 0.75f, 3.16861f, 0.749974f, 2.96997f, 0.805665f)
            curveTo(2.46593f, 0.94701f, 2.07201f, 1.34093f, 1.93066f, 1.84497f)
            curveTo(1.87497f, 2.04361f, 1.875f, 2.28664f, 1.875f, 2.77222f)
            verticalLineTo(21.375f)
            curveTo(1.875f, 21.8605f, 1.875f, 22.1032f, 1.93066f, 22.3019f)
            curveTo(2.07198f, 22.8059f, 2.46593f, 23.1998f, 2.96997f, 23.3412f)
            curveTo(3.16861f, 23.3969f, 3.41165f, 23.3972f, 3.89723f, 23.3972f)
            curveTo(4.3827f, 23.3972f, 4.62547f, 23.3969f, 4.82411f, 23.3412f)
            curveTo(5.32815f, 23.1998f, 5.72209f, 22.806f, 5.86339f, 22.3019f)
            curveTo(5.91908f, 22.1032f, 5.91907f, 21.8605f, 5.91907f, 21.375f)
            verticalLineTo(2.77222f)
            curveTo(5.91907f, 2.28665f, 5.91911f, 2.04361f, 5.86339f, 1.84497f)
            curveTo(5.72205f, 1.34092f, 5.32815f, 0.946995f, 4.82411f, 0.805665f)
            curveTo(4.62547f, 0.749977f, 4.3827f, 0.75f, 3.89723f, 0.75f)
            close()
        }
    }
}

val QueuePlayNextStartIcon: ImageVector by lazy {
    playbackIcon("QueuePlayNextStart") {
        path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.5f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(16.5f, 19f)
            horizontalLineTo(3.5f)
            moveTo(16.5f, 12.5f)
            horizontalLineTo(3.5f)
            moveTo(9.5f, 6f)
            horizontalLineTo(3.5f)
            moveTo(16.5f, 9f)
            lineTo(13.5f, 6f)
            lineTo(16.5f, 3f)
            moveTo(20.5f, 19f)
            verticalLineTo(7.857f)
            curveTo(20.5f, 7.365f, 20.316f, 6.892f, 19.987f, 6.544f)
            curveTo(19.659f, 6.196f, 19.214f, 6f, 18.75f, 6f)
            horizontalLineTo(13.5f)
        }
    }
}

val QueuePlayNextEndIcon: ImageVector by lazy {
    playbackIcon("QueuePlayNextEnd") {
        path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.5f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(16.5f, 5f)
            horizontalLineTo(3.5f)
            moveTo(16.5f, 11.5f)
            horizontalLineTo(3.5f)
            moveTo(9.5f, 18f)
            horizontalLineTo(3.5f)
            moveTo(16.5f, 15f)
            lineTo(13.5f, 18f)
            lineTo(16.5f, 21f)
            moveTo(20.5f, 5f)
            verticalLineTo(16.143f)
            curveTo(20.5f, 16.635f, 20.316f, 17.108f, 19.987f, 17.456f)
            curveTo(19.659f, 17.804f, 19.214f, 18f, 18.75f, 18f)
            horizontalLineTo(13.5f)
        }
    }
}


private fun repeatIcon(name: String, includeOne: Boolean): ImageVector = playbackIcon(name) {
    path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
    ) {
        moveTo(2.5f, 9f)
        curveTo(2.5f, 6.791f, 4.291f, 5f, 6.5f, 5f)
        horizontalLineTo(18.5f)
        moveTo(21.5f, 15f)
        curveTo(21.5f, 17.209f, 19.709f, 19f, 17.5f, 19f)
        horizontalLineTo(5.5f)
    }
    path(fill = SolidColor(Color.Black)) {
        moveTo(16.5f, 2.749f)
        verticalLineTo(7.251f)
        curveTo(16.5f, 7.665f, 16.854f, 8f, 17.291f, 8f)
        curveTo(17.453f, 8f, 17.611f, 7.953f, 17.744f, 7.866f)
        lineTo(21.161f, 5.614f)
        curveTo(21.52f, 5.378f, 21.608f, 4.911f, 21.358f, 4.572f)
        curveTo(21.304f, 4.499f, 21.238f, 4.436f, 21.161f, 4.386f)
        lineTo(17.744f, 2.134f)
        curveTo(17.385f, 1.898f, 16.892f, 1.982f, 16.642f, 2.321f)
        curveTo(16.549f, 2.446f, 16.5f, 2.596f, 16.5f, 2.749f)
        close()
        moveTo(7.5f, 16.749f)
        verticalLineTo(21.251f)
        curveTo(7.5f, 21.665f, 7.146f, 22f, 6.709f, 22f)
        curveTo(6.547f, 22f, 6.389f, 21.953f, 6.256f, 21.866f)
        lineTo(2.839f, 19.614f)
        curveTo(2.48f, 19.378f, 2.392f, 18.912f, 2.642f, 18.572f)
        curveTo(2.696f, 18.499f, 2.762f, 18.436f, 2.839f, 18.386f)
        lineTo(6.256f, 16.134f)
        curveTo(6.615f, 15.898f, 7.108f, 15.982f, 7.358f, 16.321f)
        curveTo(7.45f, 16.447f, 7.5f, 16.596f, 7.5f, 16.749f)
        close()
        if (includeOne) {
            moveTo(11.875f, 14.533f)
            curveTo(11.875f, 14.978f, 12.236f, 15.338f, 12.681f, 15.338f)
            curveTo(13.126f, 15.338f, 13.486f, 14.978f, 13.486f, 14.533f)
            verticalLineTo(10f)
            curveTo(13.486f, 9.448f, 13.038f, 9f, 12.486f, 9f)
            horizontalLineTo(12.236f)
            curveTo(12.081f, 9f, 11.928f, 9.036f, 11.789f, 9.106f)
            lineTo(11f, 9.5f)
            lineTo(10.616f, 9.692f)
            curveTo(10.254f, 9.873f, 10.106f, 10.382f, 10.237f, 10.765f)
            curveTo(10.397f, 11.23f, 10.875f, 11.356f, 11.333f, 11.18f)
            lineTo(11.788f, 11.005f)
            curveTo(11.796f, 11.002f, 11.803f, 11.001f, 11.811f, 11.001f)
            curveTo(11.847f, 11.001f, 11.875f, 11.03f, 11.875f, 11.065f)
            verticalLineTo(14.533f)
            close()
        }
    }
}

val RepeatAllIcon: ImageVector by lazy { repeatIcon("RepeatAll", includeOne = false) }
val RepeatOneIcon: ImageVector by lazy { repeatIcon("RepeatOne", includeOne = true) }


val NextTrackTriangleIcon: ImageVector by lazy {
    playbackIcon("NextTrackTriangle") {
        path(fill = SolidColor(Color.Black)) {
            moveTo(18.3091f, 13.8933f)
            curveTo(17.9707f, 14.1245f, 17.5433f, 14.3878f, 17.0127f, 14.714f)
            lineTo(6.44606f, 21.2091f)
            curveTo(4.95244f, 22.1272f, 4.20551f, 22.586f, 3.58997f, 22.5333f)
            curveTo(3.05339f, 22.4874f, 2.56248f, 22.213f, 2.24231f, 21.78f)
            curveTo(1.87506f, 21.2832f, 1.875f, 20.4065f, 1.875f, 18.6533f)
            verticalLineTo(5.56605f)
            curveTo(1.875f, 3.80096f, 1.87505f, 2.91838f, 2.24451f, 2.42065f)
            curveTo(2.56657f, 1.9868f, 3.06019f, 1.7128f, 3.59875f, 1.66919f)
            curveTo(4.21657f, 1.61925f, 4.96545f, 2.08632f, 6.4629f, 3.02051f)
            lineTo(17.0295f, 9.61267f)
            curveTo(17.5518f, 9.93851f, 17.9741f, 10.2019f, 18.3091f, 10.4334f)
            curveTo(19.3691f, 11.1648f, 19.9f, 11.53f, 19.9f, 12.16335f)
            curveTo(19.9f, 12.7967f, 19.3691f, 13.1619f, 18.3091f, 13.8933f)
            close()
        }
    }
}

val NextTrackBarIcon: ImageVector by lazy {
    playbackIcon("NextTrackBar") {
        path(fill = SolidColor(Color.Black)) {
            moveTo(20.3309f, 0.75f)
            curveTo(20.8165f, 0.75f, 21.0595f, 0.749974f, 21.2582f, 0.805665f)
            curveTo(21.7622f, 0.94701f, 22.1561f, 1.34093f, 22.2975f, 1.84497f)
            curveTo(22.3532f, 2.04361f, 22.3531f, 2.28664f, 22.3531f, 2.77222f)
            verticalLineTo(21.375f)
            curveTo(22.3531f, 21.8605f, 22.3531f, 22.1032f, 22.2975f, 22.3019f)
            curveTo(22.1562f, 22.8059f, 21.7622f, 23.1998f, 21.2582f, 23.3412f)
            curveTo(21.0595f, 23.3969f, 20.8165f, 23.3972f, 20.3309f, 23.3972f)
            curveTo(19.8455f, 23.3972f, 19.6027f, 23.3969f, 19.404f, 23.3412f)
            curveTo(18.9f, 23.1998f, 18.5061f, 22.806f, 18.3648f, 22.3019f)
            curveTo(18.3091f, 22.1032f, 18.3091f, 21.8605f, 18.3091f, 21.375f)
            verticalLineTo(2.77222f)
            curveTo(18.3091f, 2.28665f, 18.309f, 2.04361f, 18.3648f, 1.84497f)
            curveTo(18.5061f, 1.34092f, 18.9f, 0.946995f, 19.404f, 0.805665f)
            curveTo(19.6027f, 0.749977f, 19.8455f, 0.75f, 20.3309f, 0.75f)
            close()
        }
    }
}

val PreviousTrackTriangleIcon: ImageVector by lazy {
    playbackIcon("PreviousTrackTriangle") {
        path(fill = SolidColor(Color.Black)) {
            moveTo(5.91907f, 13.8933f)
            curveTo(6.25744f, 14.1245f, 6.68486f, 14.3878f, 7.21545f, 14.714f)
            lineTo(17.7821f, 21.2091f)
            curveTo(19.2757f, 22.1272f, 20.0226f, 22.586f, 20.6382f, 22.5333f)
            curveTo(21.1747f, 22.4874f, 21.6657f, 22.213f, 21.9858f, 21.78f)
            curveTo(22.3531f, 21.2832f, 22.3531f, 20.4065f, 22.3531f, 18.6533f)
            verticalLineTo(5.56605f)
            curveTo(22.3531f, 3.80096f, 22.3531f, 2.91838f, 21.9836f, 2.42065f)
            curveTo(21.6616f, 1.9868f, 21.168f, 1.7128f, 20.6294f, 1.66919f)
            curveTo(20.0116f, 1.61925f, 19.2627f, 2.08632f, 17.7653f, 3.02051f)
            lineTo(7.19861f, 9.61267f)
            curveTo(6.67631f, 9.93851f, 6.25406f, 10.2019f, 5.91907f, 10.4334f)
            curveTo(4.85907f, 11.1648f, 4.32817f, 11.53f, 4.32817f, 12.16335f)
            curveTo(4.32817f, 12.7967f, 4.85907f, 13.1619f, 5.91907f, 13.8933f)
            close()
        }
    }
}

val PreviousTrackBarIcon: ImageVector by lazy {
    playbackIcon("PreviousTrackBar") {
        path(fill = SolidColor(Color.Black)) {
            moveTo(3.89723f, 0.75f)
            curveTo(3.41165f, 0.75f, 3.16861f, 0.749974f, 2.96997f, 0.805665f)
            curveTo(2.46593f, 0.94701f, 2.07201f, 1.34093f, 1.93066f, 1.84497f)
            curveTo(1.87497f, 2.04361f, 1.875f, 2.28664f, 1.875f, 2.77222f)
            verticalLineTo(21.375f)
            curveTo(1.875f, 21.8605f, 1.875f, 22.1032f, 1.93066f, 22.3019f)
            curveTo(2.07198f, 22.8059f, 2.46593f, 23.1998f, 2.96997f, 23.3412f)
            curveTo(3.16861f, 23.3969f, 3.41165f, 23.3972f, 3.89723f, 23.3972f)
            curveTo(4.3827f, 23.3972f, 4.62547f, 23.3969f, 4.82411f, 23.3412f)
            curveTo(5.32815f, 23.1998f, 5.72209f, 22.806f, 5.86339f, 22.3019f)
            curveTo(5.91908f, 22.1032f, 5.91907f, 21.8605f, 5.91907f, 21.375f)
            verticalLineTo(2.77222f)
            curveTo(5.91907f, 2.28665f, 5.91911f, 2.04361f, 5.86339f, 1.84497f)
            curveTo(5.72205f, 1.34092f, 5.32815f, 0.946995f, 4.82411f, 0.805665f)
            curveTo(4.62547f, 0.749977f, 4.3827f, 0.75f, 3.89723f, 0.75f)
            close()
        }
    }
}

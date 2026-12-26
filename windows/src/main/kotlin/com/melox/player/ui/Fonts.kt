package com.melox.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.TextStyles

val LocalMiSansFontFamily = staticCompositionLocalOf<FontFamily?> { null }

private const val MI_SANS_RESOURCE =
    "composeResources/com.melox.player.meloxwindows.generated.resources/font/MiSansVF.ttf"

private val MI_SANS_WEIGHTS = listOf(
    FontWeight.Thin,
    FontWeight.ExtraLight,
    FontWeight.Light,
    FontWeight(350),
    FontWeight.Normal,
    FontWeight.Medium,
    FontWeight.SemiBold,
    FontWeight(650),
    FontWeight.Bold,
    FontWeight.Black,
)

@Composable
fun rememberMiSansFontFamily(): FontFamily {
    val family by produceState<FontFamily?>(null) {
        value = withContext(Dispatchers.IO) {
            val data = requireNotNull(ClassLoader.getSystemResourceAsStream(MI_SANS_RESOURCE)).use { it.readBytes() }
            FontFamily(
                MI_SANS_WEIGHTS.map { weight ->
                    Font(
                        identity = "MiSansVF",
                        data = data,
                        weight = weight,
                        style = FontStyle.Normal,
                        variationSettings = FontVariation.Settings(weight, FontStyle.Normal),
                    )
                },
            )
        }
    }
    return family ?: FontFamily.Default
}

@Composable
fun rememberMiSansTextStyles(fontFamily: FontFamily): TextStyles {
    val base = MiuixTheme.textStyles
    return remember(base, fontFamily) {
        base.copy(
            main = base.main.copy(fontFamily = fontFamily),
            paragraph = base.paragraph.copy(fontFamily = fontFamily),
            body1 = base.body1.copy(fontFamily = fontFamily),
            body2 = base.body2.copy(fontFamily = fontFamily),
            button = base.button.copy(fontFamily = fontFamily),
            footnote1 = base.footnote1.copy(fontFamily = fontFamily),
            footnote2 = base.footnote2.copy(fontFamily = fontFamily),
            headline1 = base.headline1.copy(fontFamily = fontFamily),
            headline2 = base.headline2.copy(fontFamily = fontFamily),
            subtitle = base.subtitle.copy(fontFamily = fontFamily),
            title1 = base.title1.copy(fontFamily = fontFamily),
            title2 = base.title2.copy(fontFamily = fontFamily),
            title3 = base.title3.copy(fontFamily = fontFamily),
            title4 = base.title4.copy(fontFamily = fontFamily),
        )
    }
}

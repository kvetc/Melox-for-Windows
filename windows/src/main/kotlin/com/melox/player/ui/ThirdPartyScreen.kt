package com.melox.player.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.melox.player.AppController
import com.melox.player.AppUiState
import com.melox.player.SettingsPage
import java.awt.Desktop
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

data class ThirdPartyComponent(
    val name: String,
    val attribution: String,
    val licenseResource: String,
    val officialUrl: String,
)

internal val MELOX_COMPONENT = ThirdPartyComponent(
    name = "Melox",
    attribution = "Inefy-03",
    licenseResource = "licenses/GPL-3.0.txt",
    officialUrl = "https://github.com/Inefy-03/Melox",
)

internal val THIRD_PARTY_COMPONENTS = listOf(
    MELOX_COMPONENT,
    ThirdPartyComponent("Miuix", "compose-miuix-ui contributors", "licenses/Apache-2.0.txt", "https://github.com/compose-miuix-ui/miuix"),
    ThirdPartyComponent("SMTC_Windows", "KRTirtho", "licenses/MIT.txt", "https://github.com/KRTirtho/smtc_windows"),
    ThirdPartyComponent("Lyrics UpFront", "ijuice-j", "licenses/Lyrics-UpFront-MIT.txt", "https://github.com/ijuice-j/lyrics-upfront"),
    ThirdPartyComponent("MiSans", "小米科技有限责任公司", "licenses/MiSans-license.pdf", "https://hyperos.mi.com/font/zh/"),
    ThirdPartyComponent("BeatNet", "Mojtaba Heydari / MeiloX", "licenses/BeatNet-NOTICE.txt", "https://github.com/mjhydri/BeatNet"),
    ThirdPartyComponent("VLC", "VideoLAN", "licenses/VLC-GPL-2.0.txt", "https://www.videolan.org/vlc/"),
    ThirdPartyComponent("vlcj", "Caprica Software Limited", "licenses/GPL-3.0.txt", "https://github.com/caprica/vlcj"),
    ThirdPartyComponent("Compose Multiplatform", "JetBrains and Compose contributors", "licenses/Apache-2.0.txt", "https://www.jetbrains.com/compose-multiplatform/"),
    ThirdPartyComponent("Kotlin", "JetBrains and Kotlin contributors", "licenses/Apache-2.0.txt", "https://kotlinlang.org/"),
    ThirdPartyComponent("kotlinx.coroutines", "JetBrains and kotlinx.coroutines contributors", "licenses/Apache-2.0.txt", "https://github.com/Kotlin/kotlinx.coroutines"),
    ThirdPartyComponent("JAudiotagger", "JThink", "licenses/LGPL-2.1.txt", "https://central.sonatype.com/artifact/net.jthink/jaudiotagger/3.0.1"),
    ThirdPartyComponent("JNA", "Java Native Access project", "licenses/Apache-2.0.txt", "https://github.com/java-native-access/jna"),
    ThirdPartyComponent("AndroidX Navigation Event", "The Android Open Source Project", "licenses/Apache-2.0.txt", "https://developer.android.com/jetpack/androidx/releases/navigationevent"),
)

@Composable
fun ThirdPartyScreen(controller: AppController, state: AppUiState, wide: Boolean) {
    SettingsPageFrame(controller, state, wide, SettingsPage.THIRD_PARTY) {
        LazyColumn(
            state = LocalSettingsListState.current ?: androidx.compose.foundation.lazy.rememberLazyListState(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 160.dp).withPageTopPadding(),
        ) {
            item {
                Text(
                    "Melox for Windows 由以下开源项目驱动：",
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            items(THIRD_PARTY_COMPONENTS, key = ThirdPartyComponent::name) { component ->
                ThirdPartyComponentCard(component) {
                    if (component == MELOX_COMPONENT) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Melox 是本项目的核心界面与功能参考来源，本项目是在 Windows 平台复刻 Melox 的界面与功能的独立项目，使用了部分 Melox 的代码。",
                            style = MiuixTheme.textStyles.body2,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "本项目不是 Melox 的官方 Windows 版本。",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ThirdPartyComponentCard(
    component: ThirdPartyComponent,
    extraContent: @Composable ColumnScope.() -> Unit = {},
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        cornerRadius = 20.dp,
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text(component.name, style = MiuixTheme.textStyles.title4)
            Spacer(Modifier.height(8.dp))
            Text(
                component.attribution,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            extraContent()
            Spacer(Modifier.height(14.dp))
            Row {
                ThirdPartyAction("许可协议") { openBundledLicense(component.licenseResource) }
                Spacer(Modifier.width(24.dp))
                ThirdPartyAction("官方链接") { openOfficialLink(component.officialUrl) }
            }
        }
    }
}

@Composable
private fun ThirdPartyAction(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.body1,
        color = MiuixTheme.colorScheme.primary,
        modifier = Modifier.clickable(onClick = onClick),
    )
}

internal fun openBundledLicense(resource: String) = runCatching {
    val bytes = requireNotNull(ClassLoader.getSystemResourceAsStream(resource)).use { it.readAllBytes() }
    val target = Path.of(System.getProperty("java.io.tmpdir"), "Melox for Windows", "licenses", Path.of(resource).fileName.toString())
    Files.createDirectories(target.parent)
    Files.write(target, bytes)
    Desktop.getDesktop().open(target.toFile())
}

internal fun openOfficialLink(url: String) {
    runCatching { Desktop.getDesktop().browse(URI(url)) }
}

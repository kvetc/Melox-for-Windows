import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.compose.desktop.application.tasks.AbstractJPackageTask
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

plugins {
    kotlin("jvm") version "2.5.0"
    id("org.jetbrains.compose") version "1.13.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0"
}

group = "com.melox.player"
version = "0.1.0"

repositories {
    google()
    mavenCentral()
    maven("https://repo1.maven.org/maven2")
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.components.resources)
    implementation("top.yukonga.miuix.kmp:miuix-ui:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-icons-symbol:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-preference:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-material:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-blur:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-glass:0.9.5-rc06")
    implementation("uk.co.caprica:vlcj:4.12.1")
    implementation("net.jthink:jaudiotagger:3.0.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
    implementation("androidx.navigationevent:navigationevent-compose:1.2.0")
    testImplementation(kotlin("test-junit5"))
}

kotlin {
    jvmToolchain(21)
    sourceSets.getByName("main").kotlin.srcDir("../third_party/miuix/glass/src/top/yukonga/miuix/kmp/upstream/glass")
    sourceSets.getByName("main").kotlin.srcDir("../third_party/miuix/desktop-fixes/src")
}

val associatedAudioExtensions = listOf(
    "mp3", "flac", "wav", "wave", "ogg", "oga", "opus", "m4a", "aac", "wma", "aif", "aiff", "ape",
)

val vlcVersion = "3.0.21"
val vlcArchive = layout.buildDirectory.file("vendor/vlc-$vlcVersion-win64.zip")
val vlcHome = layout.buildDirectory.dir("vendor/vlc-$vlcVersion")

val downloadVlc = tasks.register("downloadVlc") {
    outputs.file(vlcArchive)
    onlyIf { !vlcArchive.get().asFile.isFile }
    doLast {
        val target = vlcArchive.get().asFile
        target.parentFile.mkdirs()
        val cached = file("D:/Tools/vlc-$vlcVersion-win64.zip")
        if (cached.isFile) {
            cached.copyTo(target, overwrite = true)
        } else {
            URI("https://get.videolan.org/vlc/$vlcVersion/win64/vlc-$vlcVersion-win64.zip").toURL().openStream().use { input ->
                Files.copy(input, target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        }
        val digest = MessageDigest.getInstance("SHA-256")
        target.inputStream().buffered().use { input ->
            val buffer = ByteArray(1024 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        check(actual == "a0b7ec02b50adf6417eed014fb8df50af39690505a4225b85b3dc2ed17d14843") {
            "VLC archive checksum mismatch: $actual"
        }
    }
}

val prepareVlc = tasks.register<Copy>("prepareVlc") {
    dependsOn(downloadVlc)
    from({ zipTree(vlcArchive.get().asFile) })
    into(layout.buildDirectory.dir("vendor"))
    outputs.dir(vlcHome)
}

val retainedVlcPlugins = listOf(
    "access/libattachment_plugin.dll",
    "access_output/libaccess_output_file_plugin.dll",
    "access/libfilesystem_plugin.dll",
    "access/libidummy_plugin.dll",
    "audio_filter/**",
    "audio_mixer/**",
    "audio_output/**",
    "codec/libadpcm_plugin.dll",
    "codec/libaes3_plugin.dll",
    "codec/libaraw_plugin.dll",
    "codec/libavcodec_plugin.dll",
    "codec/libfaad_plugin.dll",
    "codec/libflac_plugin.dll",
    "codec/libg711_plugin.dll",
    "codec/liblpcm_plugin.dll",
    "codec/libmpg123_plugin.dll",
    "codec/liboggspots_plugin.dll",
    "codec/libopus_plugin.dll",
    "codec/libspeex_plugin.dll",
    "codec/libvorbis_plugin.dll",
    "demux/libaiff_plugin.dll",
    "demux/libasf_plugin.dll",
    "demux/libau_plugin.dll",
    "demux/libcaf_plugin.dll",
    "demux/libes_plugin.dll",
    "demux/libflacsys_plugin.dll",
    "demux/libmp4_plugin.dll",
    "demux/libmpc_plugin.dll",
    "demux/libnoseek_plugin.dll",
    "demux/libogg_plugin.dll",
    "demux/librawaud_plugin.dll",
    "demux/libtta_plugin.dll",
    "demux/libvoc_plugin.dll",
    "demux/libwav_plugin.dll",
    "logger/libconsole_logger_plugin.dll",
    "mux/libmux_dummy_plugin.dll",
    "packetizer/libpacketizer_copy_plugin.dll",
    "packetizer/libpacketizer_flac_plugin.dll",
    "packetizer/libpacketizer_mpeg4audio_plugin.dll",
    "packetizer/libpacketizer_mpegaudio_plugin.dll",
    "stream_filter/**",
    "stream_out/libstream_out_standard_plugin.dll",
    "stream_out/libstream_out_transcode_plugin.dll",
)

val desktopLyricsDirectory = layout.projectDirectory.dir("native/desktop-lyrics")
val desktopLyricsExecutable = desktopLyricsDirectory.file("target/release/melox-desktop-lyrics.exe")
val buildDesktopLyrics = tasks.register<Exec>("buildDesktopLyrics") {
    inputs.files(fileTree(desktopLyricsDirectory) {
        include("src/**", "assets/**", "Cargo.toml", "Cargo.lock", "build.rs")
    }).withPropertyName("desktopLyricsSources")
    outputs.file(desktopLyricsExecutable)
    environment("RUSTUP_HOME", "D:/Android/rustup")
    environment("CARGO_HOME", "D:/Android/cargo")
    environment("RUSTFLAGS", "-C target-feature=+crt-static")
    commandLine(
        "cmd.exe",
        "/c",
        "D:\\Android\\VSBuildTools\\VC\\Auxiliary\\Build\\vcvars64.bat && D:\\Android\\cargo\\bin\\cargo.exe build --release --manifest-path ${desktopLyricsDirectory.file("Cargo.toml").asFile.absolutePath}",
    )
}

val beatNetNativeDirectory = layout.buildDirectory.dir("native/beatnet")
val beatNetNativeLibrary = beatNetNativeDirectory.map { it.file("beatnet_native.dll") }
val compileBeatNet = tasks.register<Exec>("compileBeatNet") {
    inputs.files(
        fileTree("native/beatnet") { include("*.cpp", "*.h") },
    ).withPropertyName("beatNetSources")
    outputs.file(beatNetNativeLibrary)
    doFirst { beatNetNativeDirectory.get().asFile.mkdirs() }
    val jdkHome = System.getProperty("java.home")
    commandLine(
        "cmd.exe",
        "/c",
        "D:\\Android\\VSBuildTools\\VC\\Auxiliary\\Build\\vcvars64.bat && " +
            "cl.exe /nologo /std:c++17 /O2 /EHsc /MT /DNDEBUG /LD " +
            "${file("native/beatnet/beatnet_native.cpp").absolutePath} " +
            "${file("native/beatnet/jni_bridge.cpp").absolutePath} " +
            "/I\"$jdkHome\\include\" /I\"$jdkHome\\include\\win32\" " +
            "/Fo${beatNetNativeDirectory.get().asFile.absolutePath}/ " +
            "/Fe${beatNetNativeLibrary.get().asFile.absolutePath}",
    )
}

val prepareMeloxAppResources = tasks.register<Sync>("prepareMeloxAppResources") {
    dependsOn(prepareVlc, buildDesktopLyrics, compileBeatNet)
    from(beatNetNativeLibrary) {
        into("windows")
    }
    from(desktopLyricsExecutable) {
        into("windows")
        rename { "desktop-lyrics.exe" }
    }
    from(vlcHome) {
        into("windows/vlc")
        include("libvlc.dll", "libvlccore.dll", "COPYING.txt", "hrtfs/**")
    }
    from(vlcHome.map { it.dir("plugins") }) {
        into("windows/vlc/plugins")
        include(retainedVlcPlugins)
    }
    from("../LICENSE") {
        into("common/licenses")
        rename { "Melox-LICENSE.txt" }
    }
    from("../app/src/main/assets/beatnet-notice.txt") {
        into("common/licenses")
        rename { "BeatNet-NOTICE.txt" }
    }
    into(layout.buildDirectory.dir("app-resources"))
}

tasks.configureEach {
    if (name == "run" || name == "packageMsi" || name == "packageDistributionForCurrentOS" || name == "createDistributable" || name == "createDistributableImpl" || name == "prepareAppResources") {
        dependsOn(prepareMeloxAppResources)
    }
}

tasks.test {
    useJUnitPlatform()
    dependsOn(compileBeatNet)
    systemProperty("melox.beatnet.native", beatNetNativeLibrary.get().asFile.absolutePath)
}

tasks.named<Copy>("processResources") {
    from("../app/src/main/cpp/beatnet_weights.bin") {
        into("beatnet")
    }
    from("../app/src/main/assets/beatnet-notice.txt") {
        into("licenses")
        rename { "BeatNet-NOTICE.txt" }
    }
}

compose.desktop {
    application {
        mainClass = "com.melox.player.MainKt"
        jvmArgs("-Xms64m", "-Xmx512m")

        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            appResourcesRootDir.set(layout.buildDirectory.dir("app-resources"))
            packageName = "Melox for Windows"
            packageVersion = "1.0.10"
            description = "Melox for Windows"
            vendor = "Melox"
            windows {
                console = false
                dirChooser = true
                upgradeUuid = "8A9E66C8-0D24-4B1F-9EF4-0D20A2D41E3A"
                iconFile.set(file("src/main/resources/icon.ico"))
            }
        }
    }
}

tasks.withType<AbstractJPackageTask>().configureEach {
    if (name == "packageMsi") {
        inputs.files(fileTree("src/main/installer"))
            .withPropertyName("installerResources")
            .withPathSensitivity(org.gradle.api.tasks.PathSensitivity.RELATIVE)
        doFirst {
            delete(layout.buildDirectory.dir("wix-temp"))
        }
        freeArgs.addAll(
            "--resource-dir",
            file("src/main/installer").absolutePath,
            "--temp",
            layout.buildDirectory.dir("wix-temp").get().asFile.absolutePath,
        )
        associatedAudioExtensions.forEach { extension ->
            freeArgs.addAll(
                "--file-associations",
                file("src/main/installer/associations/$extension.properties").absolutePath,
            )
        }
    }
}

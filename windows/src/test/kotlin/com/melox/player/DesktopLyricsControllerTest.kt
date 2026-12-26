package com.melox.player

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.jupiter.api.io.TempDir

class DesktopLyricsControllerTest {
    @TempDir
    lateinit var temporaryDirectory: Path

    @Test
    fun usesComposePackagedResourcesDirectory() {
        val executable = Files.write(temporaryDirectory.resolve("desktop-lyrics.exe"), byteArrayOf(0))
        val previous = System.getProperty("compose.application.resources.dir")
        try {
            System.setProperty("compose.application.resources.dir", temporaryDirectory.toString())
            assertEquals(executable, findDesktopLyricsExecutable())
        } finally {
            if (previous == null) System.clearProperty("compose.application.resources.dir")
            else System.setProperty("compose.application.resources.dir", previous)
        }
    }
}

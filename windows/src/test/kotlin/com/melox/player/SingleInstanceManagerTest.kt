package com.melox.player

import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

class SingleInstanceManagerTest {
    @TempDir
    lateinit var temporaryDirectory: Path

    @Test
    fun forwardsOpenRequestsToTheRunningInstance() {
        val namespace = "test-${UUID.randomUUID()}"
        val requests = temporaryDirectory.resolve("requests")
        val primary = SingleInstanceManager(namespace, requests)
        val secondary = SingleInstanceManager(namespace, requests)
        val path = temporaryDirectory.resolve("music with spaces.mp3")
        val received = CountDownLatch(1)
        val actual = AtomicReference<List<Path>>()
        try {
            assertTrue(primary.acquire())
            assertFalse(secondary.acquire(listOf(path)))
            primary.onActivate = { paths ->
                actual.set(paths)
                received.countDown()
            }
            assertTrue(received.await(5, TimeUnit.SECONDS))
            assertEquals(listOf(path), actual.get())
        } finally {
            secondary.close()
            primary.close()
        }
    }

    @Test
    fun acceptsOnlySupportedAudioCommandLineArguments() {
        val audio = temporaryDirectory.resolve("song.flac")
        val unsupported = temporaryDirectory.resolve("cover.jpg")
        assertEquals(
            listOf(audio),
            audioFileArguments(arrayOf("unused-option", audio.toString(), unsupported.toString(), audio.toString())),
        )
    }
}

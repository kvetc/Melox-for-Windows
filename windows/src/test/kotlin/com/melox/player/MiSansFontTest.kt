package com.melox.player

import com.melox.player.meloxwindows.generated.resources.Res
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class MiSansFontTest {
    @Test
    fun packagesCompleteVariableFont() = runBlocking {
        val bytes = Res.readBytes("font/MiSansVF.ttf")
        assertTrue(bytes.size > 20_000_000)
        assertTrue(bytes.take(4).toByteArray().contentEquals(byteArrayOf(0, 1, 0, 0)))
        assertNotNull(ClassLoader.getSystemResourceAsStream("licenses/MiSans-license.pdf"))
        Unit
    }
}

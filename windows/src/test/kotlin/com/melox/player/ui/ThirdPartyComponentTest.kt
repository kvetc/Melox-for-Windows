package com.melox.player.ui

import java.net.URI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ThirdPartyComponentTest {
    @Test
    fun acknowledgementHasBundledLicenseAndRepository() {
        assertNotNull(ClassLoader.getSystemResourceAsStream(MELOX_COMPONENT.licenseResource))
        assertEquals("https://github.com/Inefy-03/Melox", MELOX_COMPONENT.officialUrl)
    }

    @Test
    fun everyComponentHasBundledLicenseAndOfficialLink() {
        assertEquals(THIRD_PARTY_COMPONENTS.size, THIRD_PARTY_COMPONENTS.map { it.name }.distinct().size)
        for (component in THIRD_PARTY_COMPONENTS) {
            assertNotNull(ClassLoader.getSystemResourceAsStream(component.licenseResource), component.name)
            val uri = URI(component.officialUrl)
            assertTrue(uri.isAbsolute, component.name)
        }
    }
}

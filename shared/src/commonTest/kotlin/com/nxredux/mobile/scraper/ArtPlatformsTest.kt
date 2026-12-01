package com.nxredux.mobile.scraper

import com.nxredux.mobile.runner.CoreRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ArtPlatformsTest {
    @Test fun listStartsWithAndroidThenTheNinePorts() {
        assertEquals(
            listOf("ANDROID", "SWITCH", "PC", "X360", "XBOX", "XONE", "PS3", "PS4", "VITA", "MAC"),
            ArtPlatforms.all.take(10).map { it.key },
        )
    }

    @Test fun consolesFollowInRegistryOrderByDefaultTag() {
        assertEquals(
            CoreRegistry.consoles.map { it.defaultTag }.filter { ScraperSystems.baseIdFor(it) != null },
            ArtPlatforms.all.drop(10).map { it.key },
        )
    }

    @Test fun everyKeyHasAScreenScraperId() {
        for (p in ArtPlatforms.all) assertNotNull(ArtPlatforms.systemId(p.key), p.key)
        assertEquals(225, ArtPlatforms.systemId("SWITCH")); assertEquals(63, ArtPlatforms.systemId("ANDROID"))
        assertNull(ArtPlatforms.systemId("NOPE"))
    }

    @Test fun baseTagKeyResolves() {
        assertNotNull(ArtPlatforms.of("SMS"))
        assertEquals(ArtPlatforms.of("SMS")?.key, ArtPlatforms.of("GPGX_SMS")?.key)
    }
}

package com.nxredux.mobile.settings

import com.nxredux.mobile.scraper.ArtSearch
import kotlin.test.Test
import kotlin.test.assertEquals

class AndroidSavedTest {
    @Test fun namesWithTabsAndNewlinesRoundTrip() {
        val saved = AndroidSaved.decodeNames(AndroidSaved.encodeNames(mapOf("a/A" to "A\tB\nC", "b/B" to "Beta")))
        assertEquals(mapOf("a/A" to "A B C", "b/B" to "Beta"), saved)
    }

    @Test fun searchesRoundTripAndDropBrokenLines() {
        val searches = mapOf("a/A" to ArtSearch("Tab\tName", "SWITCH"), "b/B" to ArtSearch("Beta", "ANDROID", strict = false))
        assertEquals(
            mapOf("a/A" to ArtSearch("Tab Name", "SWITCH"), "b/B" to ArtSearch("Beta", "ANDROID")),   // strict is runtime only
            AndroidSaved.decodeSearches(AndroidSaved.encodeSearches(searches)),
        )
        assertEquals(emptyMap(), AndroidSaved.decodeSearches("a/A\tonly-name\n\nnonsense"))
    }
}

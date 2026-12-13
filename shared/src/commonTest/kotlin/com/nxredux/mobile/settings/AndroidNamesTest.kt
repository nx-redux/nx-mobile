package com.nxredux.mobile.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class AndroidNamesTest {
    @Test fun namesWithTabsAndNewlinesRoundTrip() {
        val saved = AndroidNames.decode(AndroidNames.encode(mapOf("a/A" to "A\tB\nC", "b/B" to "Beta")))
        assertEquals(mapOf("a/A" to "A B C", "b/B" to "Beta"), saved)
    }

    @Test fun brokenLinesAreDropped() {
        assertEquals(mapOf("a/A" to "Alpha"), AndroidNames.decode("a/A\tAlpha\n\nnonsense\n\tno id\nb/B\t   "))
    }
}

package com.nxredux.mobile.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class RetiredKeysTest {
    private var writes = 0
    private val counting = PrefsChannel { _, _, _ -> writes++; mapOf(PrefsProvider.RESULT_OK to true) }

    @Test fun nothingIsWrittenWhenNoRetiredKeyIsStored() {
        val p = memoryPrefs("accent" to "blue", owner = counting)
        repeat(3) { AndroidAppSettings.dropRetiredKeys(p) }
        assertEquals(0, writes)
    }

    @Test fun aStoredRetiredKeyIsRemovedOnce() {
        val p = memoryPrefs("option_text_size" to "LARGE", "accent" to "blue", owner = counting)
        repeat(3) { AndroidAppSettings.dropRetiredKeys(p) }
        assertFalse(p.contains("option_text_size"))
        assertEquals("blue", p.getString("accent", null))
        assertEquals(1, writes)
    }

    @Test fun theGameSwitchersLayoutIsDropped() {
        val p = memoryPrefs("switcher_layout" to "LIST", owner = counting)
        AndroidAppSettings.dropRetiredKeys(p)
        assertFalse(p.contains("switcher_layout"))
    }
}

package com.nxredux.mobile.runner

import android.view.View
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The bare buttons fade in at their reveal only, and the fade is a factor of the opacity they would have anyway. */
class BareRevealTest {
    @Test fun shownAfterWaitingForThePictureTheyFadeIn() = assertTrue(bareRevealFades(View.INVISIBLE, View.VISIBLE))

    @Test fun backFromUnderTheMenuTheyCutIn() = assertFalse(bareRevealFades(View.GONE, View.VISIBLE))

    @Test fun alreadyShownNothingStartsAgain() = assertFalse(bareRevealFades(View.VISIBLE, View.VISIBLE))

    @Test fun hiddenNothingFades() {
        assertFalse(bareRevealFades(View.VISIBLE, View.INVISIBLE))
        assertFalse(bareRevealFades(View.INVISIBLE, View.GONE))
    }

    @Test fun theFadeScalesPadOpacity() {
        assertEquals(0f, bareAlphaAt(clear = false, opacity = 0.6f, reveal = 0f), 0f)
        assertEquals(0.3f, bareAlphaAt(clear = false, opacity = 0.6f, reveal = 0.5f), 1e-6f)
        assertEquals(0.6f, bareAlphaAt(clear = false, opacity = 0.6f, reveal = 1f), 0f)
    }

    @Test fun clearOfThePictureTheyEndSolid() {
        assertEquals(0.5f, bareAlphaAt(clear = true, opacity = 0.6f, reveal = 0.5f), 1e-6f)
        assertEquals(1f, bareAlphaAt(clear = true, opacity = 0.6f, reveal = 1f), 0f)
    }
}

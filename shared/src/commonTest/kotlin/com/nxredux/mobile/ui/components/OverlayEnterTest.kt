package com.nxredux.mobile.ui.components

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OverlayEnterTest {
    @Test
    fun theFirstOverlayEnters() = assertTrue(overlayEnters(live = 0, sinceLeftMs = null))

    @Test
    fun anOverlayEntersOnceTheLastOneIsWellGone() = assertTrue(overlayEnters(live = 0, sinceLeftMs = 101))

    @Test
    fun anOverlayStraightAfterAnotherDoesNotEnter() {
        assertFalse(overlayEnters(live = 0, sinceLeftMs = 100))
        assertFalse(overlayEnters(live = 0, sinceLeftMs = 0))
    }

    @Test
    fun anOverlayOverAnotherDoesNotEnter() {
        assertFalse(overlayEnters(live = 1, sinceLeftMs = null))
        assertFalse(overlayEnters(live = 1, sinceLeftMs = 5000))
    }
}

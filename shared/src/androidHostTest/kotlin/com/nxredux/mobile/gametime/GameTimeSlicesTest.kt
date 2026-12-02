package com.nxredux.mobile.gametime

import kotlin.test.Test
import kotlin.test.assertEquals

class GameTimeSlicesTest {
    private var clock = 10_000_000L
    private val store = testStore({ clock }).first

    @Test fun slicesAreClippedToTheWindow() {
        val id = store.start("/Roms/GB/Tetris.gb", "GB", "Tetris"); clock += 60_000; store.end(id)
        clock += 1_000
        val id2 = store.start("/Roms/GB/Kirby.gb", "GB", "Kirby"); clock += 30_000; store.end(id2)
        val since = 10_030_000L
        assertEquals(listOf(since until 10_060_000L, 10_061_000L until 10_091_000L), store.slices(since, clock).sortedBy { it.first })
    }
}

package com.nxredux.mobile.skin

import kotlin.test.Test
import kotlin.test.assertEquals

/** Which skin layout set a console's games get ([SkinChoice.variantFor]). */
class SkinVariantForTest {
    @Test
    fun eachConsoleGetsItsButtonSet() {
        assertEquals(SkinVariant.DS, SkinChoice.variantFor("NDS", ds = true))
        for (t in listOf("GB", "GBC", "SGB", "FC")) assertEquals(SkinVariant.GB, SkinChoice.variantFor(t, false), t)
        for (t in listOf("GBA", "MGBA")) assertEquals(SkinVariant.GBA, SkinChoice.variantFor(t, false), t)
        assertEquals(SkinVariant.SINGLE, SkinChoice.variantFor("SFC", false))
        // the two-button 8-bits: their pair on the face's spot
        for (t in listOf("SMS", "SG1000")) assertEquals(SkinVariant.SMS, SkinChoice.variantFor(t, false), t)
        assertEquals(SkinVariant.GG, SkinChoice.variantFor("GG", false))
        assertEquals(SkinVariant.A7800, SkinChoice.variantFor("A7800", false))
        for (t in listOf("NGP", "NGPC")) assertEquals(SkinVariant.NGP, SkinChoice.variantFor(t, false), t)
        assertEquals(SkinVariant.PCE, SkinChoice.variantFor("PCE", false))
        assertEquals(SkinVariant.A2600, SkinChoice.variantFor("A2600", false))
        assertEquals(SkinVariant.LYNX, SkinChoice.variantFor("LYNX", false))
        assertEquals(SkinVariant.PKM, SkinChoice.variantFor("PKM", false))
        assertEquals(SkinVariant.COLECO, SkinChoice.variantFor("COLECO", false))
        assertEquals(SkinVariant.VB, SkinChoice.variantFor("VB", false))
        for (t in listOf("WS", "WSC")) assertEquals(SkinVariant.WS, SkinChoice.variantFor(t, false), t)
        assertEquals(SkinVariant.DOOM, SkinChoice.variantFor("PRBOOM", false))   // the standard pad with L2 R2 L3 R3
        assertEquals(SkinVariant.DOOM, SkinChoice.variantFor("X68000", false))   // px68k's menu and keyboard on L2 R2
        assertEquals(SkinVariant.WIIU, SkinChoice.variantFor("WIIU", false))   // the GamePad: two screens, two sticks
        // a console with no layout of its own (an added core's tag) takes the shared one-screen layout
        for (t in listOf("", "XYZ", "SNES9X_CUSTOM")) assertEquals(SkinVariant.SINGLE, SkinChoice.variantFor(t, false), t)
    }

    @Test
    fun theSegaPadConsolesGetTheSegaPadBySize() {
        // Genesis / Mega Drive (either core's tag), Sega CD, 32X: the 6-button pad, or the 3-button one when resolved so
        for (t in listOf("MD", "GPGX", "SEGACD", "32X")) {
            assertEquals(SkinVariant.MD, SkinChoice.variantFor(t, false), t)
            assertEquals(SkinVariant.MD3, SkinChoice.variantFor(t, false, segaThree = true), t)
        }
        assertEquals(SkinVariant.SMS, SkinChoice.variantFor("SMS", false, segaThree = true))   // the 8-bit Segas: their own two-button pad
        for (t in listOf("SATURN", "SS")) assertEquals(SkinVariant.SATURN, SkinChoice.variantFor(t, false), t)
    }

    @Test
    fun fdsGetsTheFdsLayout() {
        assertEquals(SkinVariant.FDS, SkinChoice.variantFor("FDS", ds = false))
        assertEquals(SkinVariant.GB, SkinChoice.variantFor("FC", ds = false))   // the NES: the Game Boy set, no DISK (fceumm's X / Y turbo on by default)
    }

    @Test
    fun arcadeGetsTheArcadeLayout() {
        assertEquals(SkinVariant.ARCADE, SkinChoice.variantFor("FBN", ds = false))
    }

    @Test
    fun dreamcastDiscsGetTheirsAndArcadeSetsTheArcadeOne() {
        assertEquals(SkinVariant.DC, SkinChoice.variantFor("DC", ds = false))
        assertEquals(SkinVariant.ARCADE, SkinChoice.variantFor("DC", ds = false, arcadeSet = true))
    }

    @Test
    fun n3dsGetsItsOwnLayout() {
        assertEquals(SkinVariant.N3DS_REGULAR, SkinChoice.variantFor("3DS", ds = false))   // the regular 3DS unless New 3DS Controls
        assertEquals(SkinVariant.N3DS, SkinChoice.variantFor("3DS", ds = false, n3dsNew = true))
    }

    @Test
    fun n64GetsItsOwnLayout() {
        assertEquals(SkinVariant.N64, SkinChoice.variantFor("N64", ds = false))
    }

    @Test
    fun gameCubeGetsItsOwnLayout() {   // a GC disc run under the Wii tag too
        assertEquals(SkinVariant.GC, SkinChoice.variantFor("GC", ds = false))
        assertEquals(SkinVariant.GC, SkinChoice.variantFor("WII", ds = false, gameCube = true))
        assertEquals(SkinVariant.WII_CLASSIC, SkinChoice.variantFor("WII", ds = false))   // a Wii disc, its pad not resolved
    }

    @Test
    fun wiiPadsGetTheirOwnLayouts() {   // the Classic Controller's until the pad resolves
        assertEquals(SkinVariant.WII_CLASSIC, SkinChoice.variantFor("WII", ds = false, wiiPad = com.nxredux.mobile.runner.WiiPad.CLASSIC))
        assertEquals(SkinVariant.WII_NUNCHUK, SkinChoice.variantFor("WII", ds = false, wiiPad = com.nxredux.mobile.runner.WiiPad.NUNCHUK))
        assertEquals(SkinVariant.WII_SIDEWAYS, SkinChoice.variantFor("WII", ds = false, wiiPad = com.nxredux.mobile.runner.WiiPad.SIDEWAYS))
        assertEquals(SkinVariant.WII_UPRIGHT, SkinChoice.variantFor("WII", ds = false, wiiPad = com.nxredux.mobile.runner.WiiPad.UPRIGHT))
        assertEquals(SkinVariant.WII_CLASSIC, SkinChoice.variantFor("WII", ds = false, wiiPad = null))
        assertEquals(SkinVariant.GC, SkinChoice.variantFor("WII", ds = false, gameCube = true, wiiPad = com.nxredux.mobile.runner.WiiPad.CLASSIC))
    }

    @Test
    fun playStationGetsItsOwnLayout() {   // both PS1 cores, the PS2 (the same skin) and the PSP
        assertEquals(SkinVariant.PS1, SkinChoice.variantFor("PS", ds = false))
        assertEquals(SkinVariant.PS1, SkinChoice.variantFor("PSX", ds = false))
        assertEquals(SkinVariant.PSP, SkinChoice.variantFor("PSP", ds = false))
        assertEquals(SkinVariant.PS1, SkinChoice.variantFor("PS2", ds = false))   // the PS2: the PlayStation skin
        assertEquals(SkinVariant.P8, SkinChoice.variantFor("P8", ds = false))
        assertEquals(SkinVariant.A5200, SkinChoice.variantFor("A5200", ds = false))
    }
}

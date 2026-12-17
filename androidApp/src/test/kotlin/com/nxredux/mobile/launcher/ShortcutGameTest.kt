package com.nxredux.mobile.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShortcutGameTest {
    private val view = "android.intent.action.VIEW"

    @Test fun aViewWithTheGameIsAShortcut() = assertEquals("/Roms/GB/Tetris.gb", shortcutGame(view, "/Roms/GB/Tetris.gb"))

    @Test fun theAppIconsLaunchIsNot() = assertNull(shortcutGame("android.intent.action.MAIN", "/Roms/GB/Tetris.gb"))

    @Test fun aViewWithoutAGameIsNot() {
        assertNull(shortcutGame(view, null))
        assertNull(shortcutGame(view, ""))
    }
}

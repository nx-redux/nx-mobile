package com.nxredux.mobile.launcher

import com.nxredux.mobile.ui.setHomePast
import com.nxredux.mobile.ui.PictureHolderSet
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.cancel

class AppIconsTest {
    /** Counts icon loads, each waiting for [gate]; no app has an icon (an ImageBitmap needs Android's Bitmap, absent from unit tests). */
    private class CountingLauncher : AppLauncher {
        val asked = mutableListOf<String>()
        var gate: CompletableDeferred<Unit>? = null
        override suspend fun installedApps() = emptyList<InstalledApp>()
        override fun label(id: String): String? = null
        override fun launch(id: String) = false
        override fun isHome() = false
        override fun setHome(on: Boolean) = Unit
        override suspend fun icon(id: String): ImageBitmap? { asked += id; gate?.await(); return null }
        override suspend fun silhouette(id: String): ImageBitmap? { asked += "mono $id"; gate?.await(); return null }
        override suspend fun layers(id: String): AppIconLayers? { asked += "layers $id"; gate?.await(); return null }
    }

    @Test fun nothingIsCachedBeforeALoad() = runTest {
        assertNull(AppIcons(CountingLauncher(), backgroundScope).cached("a/A"))
    }

    // A missing icon (the tile draws the generic app glyph) is remembered too: the platform is asked once per app.
    @Test fun eachAppIsAskedOnce() = runTest {
        val launcher = CountingLauncher()
        val icons = AppIcons(launcher, backgroundScope)
        assertNull(icons.load("a/A"))
        assertNull(icons.load("a/A"))
        assertNull(icons.load("b/B"))
        assertNull(icons.cached("a/A"))
        assertEquals(listOf("a/A", "b/B"), launcher.asked)
    }

    // Two tiles asking for the same app while its icon loads share that one load.
    @Test fun concurrentLoadsShareOne() = runTest {
        val launcher = CountingLauncher().apply { gate = CompletableDeferred() }
        val icons = AppIcons(launcher, backgroundScope)
        val first = async { icons.load("a/A") }
        val second = async { icons.load("a/A") }
        testScheduler.advanceUntilIdle()
        launcher.gate!!.complete(Unit)
        first.await(); second.await()
        assertEquals(listOf("a/A"), launcher.asked)
    }

    // Retaining drops every other app's icon: the next load asks again; a kept one is still cached.
    @Test fun retainDropsTheRest() = runTest {
        val launcher = CountingLauncher()
        val icons = AppIcons(launcher, backgroundScope)
        icons.load("a/A"); icons.load("b/B")
        icons.retain(listOf("a/A"))
        icons.load("a/A"); icons.load("b/B")
        assertEquals(listOf("a/A", "b/B", "b/B"), launcher.asked)
    }

    // An app dropped while its icon loads is not cached when the load ends.
    @Test fun aLoadDroppedMidwayIsNotKept() = runTest {
        val launcher = CountingLauncher().apply { gate = CompletableDeferred() }
        val icons = AppIcons(launcher, backgroundScope)
        val pending = async { icons.load("b/B") }
        testScheduler.advanceUntilIdle()
        icons.retain(emptyList())
        launcher.gate!!.complete(Unit)
        pending.await()
        launcher.gate = null
        icons.load("b/B")
        assertEquals(listOf("b/B", "b/B"), launcher.asked)
    }

    // The colour icon and the mono one are separate loads, each cached once; retaining an app keeps both.
    @Test fun monoIsItsOwnLoad() = runTest {
        val launcher = CountingLauncher()
        val icons = AppIcons(launcher, backgroundScope)
        icons.load("a/A"); icons.load("a/A", mono = true); icons.load("a/A", mono = true); icons.load("b/B", mono = true)
        icons.retain(listOf("a/A"))
        icons.load("a/A"); icons.load("a/A", mono = true); icons.load("b/B", mono = true)
        assertEquals(listOf("a/A", "mono a/A", "mono b/B", "mono b/B"), launcher.asked)
    }

    // An adaptive icon's layers are a load of their own, cached once (none too: a legacy icon), apart from the icon.
    @Test fun layersAreTheirOwnLoad() = runTest {
        val launcher = CountingLauncher()
        val icons = AppIcons(launcher, backgroundScope)
        assertNull(icons.loadLayers("a/A")); assertNull(icons.loadLayers("a/A")); icons.load("a/A")
        icons.retain(emptyList())
        icons.loadLayers("a/A")
        assertEquals(listOf("layers a/A", "a/A", "layers a/A"), launcher.asked)
    }

    // Layers count their picture's bytes.
    @Test fun layersCountTheirPicture() = runTest {
        val launcher = IconLauncher()
        val icons = AppIcons(launcher, backgroundScope, PictureHolderSet(), maxBytes = 1000)
        icons.loadLayers("a/A"); icons.loadLayers("b/B")    // 2 x 400 bytes: both kept
        icons.loadLayers("a/A"); icons.loadLayers("b/B")
        icons.loadLayers("c/C")                              // 1500: A goes
        icons.loadLayers("a/A")
        assertEquals(listOf("layers a/A", "layers b/B", "layers c/C", "layers a/A"), launcher.asked)
    }

    /** A [w] x [h] icon of [config] with no pixels: enough for the holder to count its bytes. */
    private class FakeIcon(override val width: Int, override val height: Int, override val config: ImageBitmapConfig) : ImageBitmap {
        override val colorSpace: ColorSpace get() = ColorSpaces.Srgb
        override val hasAlpha: Boolean get() = true
        override fun prepareToDraw() = Unit
        override fun readPixels(buffer: IntArray, startX: Int, startY: Int, width: Int, height: Int, bufferOffset: Int, stride: Int) = Unit
    }

    /** Every app has a 10 x 10 colour icon (400 bytes) and a 10 x 10 alpha silhouette (100 bytes). */
    private class IconLauncher : AppLauncher {
        val asked = mutableListOf<String>()
        override suspend fun installedApps() = emptyList<InstalledApp>()
        override fun label(id: String): String? = null
        override fun launch(id: String) = false
        override fun isHome() = false
        override fun setHome(on: Boolean) = Unit
        override suspend fun icon(id: String): ImageBitmap { asked += id; return FakeIcon(10, 10, ImageBitmapConfig.Argb8888) }
        override suspend fun silhouette(id: String): ImageBitmap { asked += "mono $id"; return FakeIcon(10, 10, ImageBitmapConfig.Alpha8) }
        override suspend fun layers(id: String): AppIconLayers {
            asked += "layers $id"; return AppIconLayers(FakeIcon(10, 10, ImageBitmapConfig.Argb8888), ground = 0, light = false)
        }
    }

    // Past the bound the icon used longest ago goes; one a tile has just drawn stays.
    @Test fun iconsOverTheBoundDropTheLeastRecentlyUsed() = runTest {
        val launcher = IconLauncher()
        val icons = AppIcons(launcher, backgroundScope, PictureHolderSet(), maxBytes = 1000)
        icons.load("a/A"); icons.load("b/B")                 // 800 bytes
        icons.cached("a/A")                                  // drawn again: the most recent
        icons.load("c/C")                                    // 1200: B goes
        assertNull(icons.cached("b/B"))
        icons.load("a/A"); icons.load("c/C"); icons.load("b/B")
        assertEquals(listOf("a/A", "b/B", "c/C", "b/B"), launcher.asked)
    }

    // A silhouette counts a quarter of a colour icon, so the drawer's many silhouettes fit where few colour icons do.
    @Test fun silhouettesCountTheirOwnBytes() = runTest {
        val launcher = IconLauncher()
        val icons = AppIcons(launcher, backgroundScope, PictureHolderSet(), maxBytes = 1000)
        for (i in 0 until 10) icons.load("p$i/A", mono = true)   // 1000 bytes: all kept
        for (i in 0 until 10) icons.load("p$i/A", mono = true)
        assertEquals(10, launcher.asked.size)
    }

    // The system's memory signal empties the holder; an icon asked again loads again, in place.
    @Test fun theMemorySignalReleasesEveryIcon() = runTest {
        val launcher = IconLauncher()
        val holders = PictureHolderSet()
        val icons = AppIcons(launcher, backgroundScope, holders)
        icons.load("a/A"); icons.load("a/A", mono = true)
        holders.releaseAll()
        assertNull(icons.cached("a/A")); assertNull(icons.cached("a/A", mono = true))
        icons.load("a/A"); icons.load("a/A", mono = true)
        assertEquals(listOf("a/A", "mono a/A", "a/A", "mono a/A"), launcher.asked)
    }

    // The holder leaves the memory signal's set with its scope (the screen that built it gone), so the set never keeps
    // a finished session's launcher and icons; a newer session's holder under the same name stays.
    @Test fun theHolderLeavesWithItsScope() = runTest {
        val holders = PictureHolderSet()
        val oldLauncher = IconLauncher()
        val oldScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Job())
        val old = AppIcons(oldLauncher, oldScope, holders)
        old.load("a/A")
        val newLauncher = IconLauncher()
        val new = AppIcons(newLauncher, backgroundScope, holders)
        new.load("b/B")
        oldScope.cancel()
        holders.releaseAll()
        new.load("b/B")
        assertEquals(listOf("b/B", "b/B"), newLauncher.asked)        // the newer holder was still released
        val other = PictureHolderSet()
        val gone = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Job())
        AppIcons(IconLauncher(), gone, other).load("c/C")
        gone.cancel()
        assertTrue(!other.release(APP_ICONS_HOLDER))                   // nothing left under its name
    }
}

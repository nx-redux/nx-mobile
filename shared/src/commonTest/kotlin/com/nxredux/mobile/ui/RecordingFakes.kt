package com.nxredux.mobile.ui

import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.ImageBitmap
import com.nxredux.mobile.launcher.AppLauncher
import com.nxredux.mobile.launcher.InstalledApp
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.EmulatorRunner
import com.nxredux.mobile.runner.GameSession
import com.nxredux.mobile.runner.SwitcherHandOver
import com.nxredux.mobile.runner.SwitcherRequest
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.settings.FolderPicker
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.RecentsRecorder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

/** [starts] false: the runner refuses every game (never reports a start); [started] holds the recents of games that did. */
internal class RecordingRunner(private val starts: Boolean = true) : EmulatorRunner {
    val launched = ArrayList<GameSession>()
    val started = ArrayList<Recent>()
    /** What the menu does with a started record (its LaunchRecords drain): record it; null when the test wires none. */
    var menu: RecentsRecorder? = null
    /** Set: each launch suspends until it completes (the runner waiting for a previous game's process to end). */
    var gate: CompletableDeferred<Unit>? = null
    override suspend fun launch(session: GameSession, recent: Recent) {
        launched += session
        if (starts) { started += recent; menu?.record(recent) }
        gate?.await()
    }
}

/**
 * A game's requests for the switcher, set by the test; [alive]: the game still runs behind the menu; [checks]: how often
 * that was asked. The game is gone after 100 checks: runTest runs what is left once a test ends, a live card's check too.
 */
internal class FakeHandOver : SwitcherHandOver {
    override val requests = MutableStateFlow<SwitcherRequest?>(null)
    val taken = ArrayList<Long>()
    var alive = true
    var checks = 0
    override fun taken(id: Long) { taken += id }
    override fun gameAlive(gamePath: String) = ++checks < 100 && alive
    override fun menuArea(area: PxRect, windowW: Int, windowH: Int) = Unit
}

/** A game's frame, never drawn. */
internal object FakeFrame : ImageBitmap {
    override val width = 4
    override val height = 3
    override val colorSpace = ColorSpaces.Srgb
    override val hasAlpha = false
    override val config = ImageBitmapConfig.Argb8888
    override fun readPixels(buffer: IntArray, startX: Int, startY: Int, width: Int, height: Int, bufferOffset: Int, stride: Int) = Unit
    override fun prepareToDraw() = Unit
}

/** Counts the folder pickers opened and keeps the grants forgotten. */
internal class RecordingPicker : FolderPicker {
    var picks = 0; var extraPicks = 0; val forgotten = ArrayList<ContentRef>()
    override fun pickHome() { picks++ }
    override fun pickExtra() { extraPicks++ }
    override fun forget(ref: ContentRef) { forgotten += ref }
}

/**
 * The installed [apps]; [home]: NX Redux is the home app. [launches] false: no app opens. An id in [missing] reads as
 * uninstalled (no label, no launch).
 */
internal class FakeLauncher(var apps: List<InstalledApp> = emptyList(), @set:JvmName("putHome") var home: Boolean = false, private val launches: Boolean = true) : AppLauncher {   // the setter's JVM name would clash with setHome()
    val launched = mutableListOf<String>()
    val homeRequests = mutableListOf<Boolean>()
    var missing = emptySet<String>()
    override suspend fun installedApps() = apps
    override fun label(id: String) = if (id in missing) null else apps.firstOrNull { it.id == id }?.label
    override fun launch(id: String): Boolean { launched += id; return launches && id !in missing }
    override fun isHome() = home
    override fun setHome(on: Boolean) { homeRequests += on }
    val iconAsks = mutableListOf<String>()
    override suspend fun icon(id: String): ImageBitmap? { iconAsks += id; return null }   // no icon: tiles draw the generic app glyph
    var userInstalled = emptySet<String>()
    val uninstallAsks = mutableListOf<String>()
    val appInfoAsks = mutableListOf<String>()
    override fun canUninstall(id: String) = id in userInstalled
    override fun uninstall(id: String): Boolean { uninstallAsks += id; return true }
    override fun openAppInfo(id: String): Boolean { appInfoAsks += id; return true }
}

package com.nxredux.mobile.runner

import com.nxredux.mobile.cheats.CheatSet
import com.nxredux.mobile.cheats.DolphinCheats
import com.nxredux.mobile.cheats.DolphinPatches
import com.nxredux.mobile.cheats.Ps2PatchSet
import com.nxredux.mobile.cheats.Ps2Patches
import com.nxredux.mobile.ui.ingame.InGameMenuModel
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.LibretroDroid
import com.swordfish.libretrodroid.NxLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** What [GameCheats] needs from [GameActivity]: the game's state it reads and the open menu it publishes to. */
internal interface GameCheatsHost : GameScreenHost {
    val gameReady: Boolean
    val isDolphin: Boolean
    val isWii: Boolean
    fun withMenu(block: (InGameMenuModel) -> Unit)
}

/**
 * This game's cheats and its PS2 or GameCube / Wii patches: the sets the launch resolves ([LaunchPipeline]), the menu
 * and the second-screen panel toggle, and the core is sent. Main thread; the core's calls are queued to its GL thread.
 */
internal class GameCheats(private val host: GameCheatsHost, private val dual: DualScreenController, private val wii: WiiDolphinController) {
    var cheatsSupported = true   // false for a core that ignores cheats (the panels hide their Cheats tab); set at launch
    var cheatSet: CheatSet = CheatSet.EMPTY   // resolved on IO after start; toggles live here until Save Changes
    var dolphinPlayerCheats: CheatSet? = null  // the player's own set; kept while Dolphin's built-in file is not written yet
    var dolphinSavedCheats: List<String> = emptyList()
    var dolphinBuiltInPath: String? = null     // named after the ROM-cache copy Dolphin loads
    var cheatsLoad: Job? = null               // done once cheatSet holds the resolved (and saved-state-applied) set
    var pendingCheatsLoad: (() -> Job)? = null // deferred when no cheats are saved until menu or dual panel opens
    var cheatsFolder = ""                     // the folder the empty Cheats tab names (CheatFolders.primary), set at start

    /** Starts the deferred cheat scan (no saved active cheats at launch) once the in-game menu or dual panel needs it. */
    fun ensureCheatsLoaded() {
        val load = pendingCheatsLoad ?: return
        pendingCheatsLoad = null
        cheatsLoad = load()
    }

    // ---- PS2 and GameCube / Wii patches ----
    var patchesSupported = false   // the panels' Patches tab; set at launch
    var patchSet: Ps2PatchSet = Ps2PatchSet.EMPTY   // toggles live here until Save Changes
    var patchListPath: String? = null   // the core's list of the game's patches (Ps2Patches.listPath, DolphinPatches.listPath)
    // That file's text when it was last read; reads take turns, so an older one never lands after a newer one. By
    // content, not timestamp: a FAT32 card's 2-second steps can hide a rewrite (a loader's list, then the game's).
    private var patchListText: String? = null
    private val patchListReads = Mutex()
    var gameCubeSwitches = DolphinPatches.GameCubeSwitches()
    fun patchRowsSaved(savedPatches: List<String>?, savedCheats: List<String>?) = wii.rowsSaved(DolphinPatches.SavedRows(savedPatches, savedCheats))
    val dolphinPatchCodes: Boolean get() = patchesSupported && host.isDolphin
    val launchNotes: DolphinPatches.LaunchNotes? get() = when {
        !dolphinPatchCodes -> null
        host.isWii -> wii.launchShape
        else -> gameCubeSwitches
    }

    suspend fun readDolphinBuiltIn(): String? = withContext(Dispatchers.IO) {
        val file = File(dolphinBuiltInPath ?: return@withContext null)
        if (file.isFile) runCatching { file.readText() }.onFailure { NxLog.w(TAG_LOG, "cannot read Dolphin's cheats", it) }.getOrNull() else null
    }

    /** First launch of a Wii/GameCube game: Dolphin has written its built-in list by the first frame, so combine again. */
    suspend fun refreshDolphinCheats() {
        val player = dolphinPlayerCheats ?: return
        val builtIn = readDolphinBuiltIn() ?: return
        dolphinPlayerCheats = null
        cheatSet = DolphinCheats.refresh(builtIn, player, cheatSet.enabledKeys(), dolphinSavedCheats)
        publishCheats()
    }

    fun publishCheats() {
        host.withMenu { it.setCheats(cheatSet.entries, cheatsFolder, cheatSet.expected) }
        dual.refreshDualPanel()
    }

    /**
     * PS2: the enabled patch groups to the core in one job, after a reset that drops the last set ([applyCheats]'s calls).
     * Dolphin: every listed patch's wanted state (so a default-on one can be switched off), never a reset, which would
     * drop the player's cheats; before the list, the enabled names. The PS2 reset clears the core's whole list: safe
     * because the PS2 core takes no code cheats (its descriptor's cheats = false), so applyCheats never resets it after
     * this.
     */
    fun applyPatches(view: GLRetroView) {
        if (host.isDolphin) {
            val states = patchSet.states().ifEmpty { patchSet.enabled.sorted().map { it to true } }
            view.queueEvent {
                runCatching {
                    states.forEachIndexed { i, (name, on) -> view.setCheat(i, on, Ps2Patches.code(name), useEmulationThread = false) }
                }.onFailure { NxLog.w(TAG_LOG, "applying patches failed", it) }
            }
            return
        }
        val codes = patchSet.codes()
        view.queueEvent {
            runCatching {
                LibretroDroid.resetCheat()
                codes.forEachIndexed { i, code -> view.setCheat(i, true, code, useEmulationThread = false) }
            }.onFailure { NxLog.w(TAG_LOG, "applying patches failed", it) }
        }
    }

    suspend fun refreshPatchList() {
        val path = patchListPath ?: return
        patchListReads.withLock { readPatchList(path) }
    }

    private suspend fun readPatchList(path: String) {
        val text = withContext(Dispatchers.IO) { runCatching { File(path).takeIf { it.isFile }?.readText() }.getOrNull() }
        if (text == null || text == patchListText) return
        val list = Ps2Patches.parseList(text) ?: return
        patchListText = text
        val before = patchSet
        patchSet = patchSet.withList(list)
        publishPatches()
        if (!host.gameReady) return
        val resend = if (host.isDolphin) DolphinPatches.resendAfterList(patchSet) else Ps2PatchSet.resendAfterList(before, patchSet)
        if (resend) host.retroView?.let(::applyPatches)
    }

    fun publishPatches() {
        host.withMenu { it.setPatches(patchSet) }
        dual.refreshDualPanel()
    }

    fun applyPatch(view: GLRetroView, name: String, on: Boolean) {
        val code = Ps2Patches.code(name)
        view.queueEvent {
            runCatching { view.setCheat(0, on, code, useEmulationThread = false) }.onFailure { NxLog.w(TAG_LOG, "applying a patch failed", it) }
        }
    }

    /**
     * Sends the enabled cheats to the core on the emulation thread in one job: a reset, then only the enabled
     * ones with contiguous indices (PCSX-ReARMed treats the index as a slot and skips a cheat behind a gap,
     * libretro issue #116), and the enabled RAM patches, which replace the last set. Caught so a JNI failure never kills
     * the GL thread.
     */
    fun applyCheats(view: GLRetroView) {
        val codes = cheatSet.enabledCodes()
        // RetroArch RAM patches: the native side writes them before every frame, never in a netplay or link session.
        val patches = cheatSet.enabledPatches().flatMap { it.packed().asList() }.toIntArray()
        view.queueEvent {
            runCatching {
                LibretroDroid.resetCheat()
                codes.forEachIndexed { i, code -> view.setCheat(i, true, code, useEmulationThread = false) }
                LibretroDroid.setMemoryCheats(patches)
            }.onFailure { NxLog.w(TAG_LOG, "applying cheats failed", it) }
        }
    }
}

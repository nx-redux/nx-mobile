package com.nxredux.mobile.runner

import com.nxredux.mobile.cheats.CheatFolders
import com.nxredux.mobile.cheats.CheatResolver
import com.nxredux.mobile.cheats.CheatSet
import com.swordfish.libretrodroid.NxLog
import java.io.File

/** Cheat files under [com.nxredux.mobile.tools.CheatsRoot] (RetroArch `.cht` files in `Cheats/<TAG>/`, where the Cheats & Patches tool unpacks too). */
object Cheats {
    /**
     * The cheat set for [romFileName] shown as [title], from the first of its folders ([CheatFolders.tagsFor]) that yields
     * any; [readSerial] is invoked lazily only when a folder actually has `.cht` files (avoids reading PSP ISOs when none
     * exist). Blocking I/O; never throws.
     */
    fun resolve(sdRoot: File, tag: String, romFileName: String, title: String, coreExtensions: Set<String>, readSerial: () -> String? = { null }): CheatSet {
        var set = CheatSet.EMPTY
        var serialRead = false
        var serial: String? = null
        fun serialOnce(): String? {
            if (!serialRead) { serialRead = true; serial = readSerial() }
            return serial
        }
        for (folderTag in CheatFolders.tagsFor(tag, romFileName)) {
            set = resolveIn(File(sdRoot, "Cheats/$folderTag"), romFileName, title, coreExtensions, ::serialOnce)
            if (set.entries.isNotEmpty()) {
                NxLog.i("Cheats", "$romFileName: ${set.entries.size} cheats from Cheats/$folderTag" + (serial?.let { " (serial $it)" } ?: ""))
                break
            }
        }
        return set
    }

    private fun resolveIn(dir: File, romFileName: String, title: String, coreExtensions: Set<String>, serial: () -> String?): CheatSet {
        val files = runCatching {
            dir.listFiles()?.filter { it.isFile && it.name.endsWith(".cht", ignoreCase = true) }?.map { it.name }.orEmpty()
        }.getOrDefault(emptyList())
        if (files.isEmpty()) return CheatSet.EMPTY
        return CheatResolver.resolve(
            files, romFileName, title, coreExtensions,
            read = { name ->
                runCatching { File(dir, name).readText() }.onFailure { NxLog.w("Cheats", "cannot read $name", it) }.getOrNull()
            },
            serial = serial(),
            onSkipped = { name, reason -> NxLog.w("Cheats", "skipping $name: $reason") },
        )
    }
}

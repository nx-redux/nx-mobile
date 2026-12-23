package com.nxredux.mobile.ui.games

import coil3.PlatformContext
import java.io.File

internal actual fun cutOutAspectsFile(context: PlatformContext): CutOutAspectsFile {
    // No backup: the shapes are measured again from the pictures on any device.
    val file = File(context.applicationContext.noBackupFilesDir, "cut-out-aspects.txt")
    return object : CutOutAspectsFile {
        override fun read(): String? = file.takeIf { it.isFile }?.readText()

        override fun write(text: String) {
            // Written aside and renamed over, so a kill mid-write never leaves half a file.
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(text)
            if (!tmp.renameTo(file)) tmp.delete()
        }
    }
}

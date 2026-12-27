package com.nxredux.mobile.tools

import android.content.Context
import com.nxredux.mobile.storage.DataRoot
import java.io.File

/**
 * Where `Cheats/<TAG>/` and the Cheats & Patches manifest live: the data root ([DataRoot]), so an uninstall keeps the
 * download and the folders match the handheld's card.
 */
object CheatsRoot {
    /** The root to read and write cheats in: [DataRoot.of]. */
    fun of(context: Context): File = DataRoot.of(context)

    /** One root for a whole install ([DataRoot.settled]). */
    fun settled(context: Context): File = DataRoot.settled(context)
}

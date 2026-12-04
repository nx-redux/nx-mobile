package com.nxredux.mobile.scraper

import android.content.Context
import com.nxredux.mobile.storage.AndroidHomeLocator
import com.nxredux.mobile.storage.AndroidPrivateFiles
import com.nxredux.mobile.storage.AndroidRomsSources
import kotlinx.coroutines.Dispatchers

/**
 * The process's one Android games art store: the menu and the artwork job share what it read, so a picture the job
 * writes is the console's at its next build. In the current home tree, else app-private ([HomeAndroidArt]).
 */
object AndroidArtStores {
    @Volatile private var instance: AndroidArtStore? = null

    fun of(context: Context): AndroidArtStore = instance ?: synchronized(this) {
        instance ?: context.applicationContext.let { app ->
            // The home is read at each load, so a new home folder (or the media fallback) is honoured.
            val homes = AndroidHomeLocator(app)
            HomeAndroidArt(AndroidRomsSources.of(app), homes::current, AndroidArtFiles(app), AndroidPrivateFiles(app), Dispatchers.IO)
        }.also { instance = it }
    }
}

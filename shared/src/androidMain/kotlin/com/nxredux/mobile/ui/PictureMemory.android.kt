package com.nxredux.mobile.ui

import android.app.ActivityManager
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.memory.MemoryCache
import coil3.memoryCacheMaxSizePercentWhileInBackground

internal actual fun ImageLoader.Builder.pictureMemory(context: PlatformContext): ImageLoader.Builder =
    memoryCache {
        val am = context.getSystemService(ActivityManager::class.java)
        MemoryCache.Builder().maxSizeBytes(pictureCacheBytes(am?.isLowRamDevice == true, am?.memoryClass ?: 0)).build()
    }
        // Coil applies it when the system says the app's screens are hidden, and restores the size when one starts.
        .memoryCacheMaxSizePercentWhileInBackground(0.0)

package com.nxredux.mobile.ui.pad

import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
actual fun rememberHasTouchscreen(): Boolean {
    val context = LocalContext.current
    return remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) }
}

internal actual val blurDraws: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

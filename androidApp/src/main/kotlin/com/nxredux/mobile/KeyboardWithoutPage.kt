package com.nxredux.mobile

import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest

/**
 * [content], whose text fields stay in sight over Android's keyboard. Compose asks it not to go full screen, which
 * Gboard ignores on a short landscape screen (a 1280x960 handheld): its own text page then covers the box typed in. Asked
 * for no such page too, it leaves the app showing above its keys.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun KeyboardWithoutPage(content: @Composable () -> Unit) = InterceptPlatformTextInput(withoutPage, content)

@OptIn(ExperimentalComposeUiApi::class)
private val withoutPage = PlatformTextInputInterceptor { request, session ->
    session.startInputMethod(PlatformTextInputMethodRequest { info ->
        request.createInputConnection(info).also { info.imeOptions = info.imeOptions or EditorInfo.IME_FLAG_NO_EXTRACT_UI }
    })
}

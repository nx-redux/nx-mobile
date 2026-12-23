package com.nxredux.mobile.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.library.path
import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.background
import com.nxredux.mobile.shared.res.nx_logo
import com.nxredux.mobile.ui.components.NxScreenBackground
import com.nxredux.mobile.ui.components.footerModeFor
import com.nxredux.mobile.ui.components.nxScreenInsets
import com.nxredux.mobile.ui.pad.LocalPortrait
import com.nxredux.mobile.ui.pad.LocalWindowSize
import com.nxredux.mobile.ui.pad.rememberControllerConnected
import com.nxredux.mobile.ui.pad.rememberHasTouchscreen
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.NxColors
import com.nxredux.mobile.ui.theme.NxTheme
import com.nxredux.mobile.ui.topscreen.TopDetailsPage
import com.nxredux.mobile.ui.topscreen.TopStatsPage
import com.nxredux.mobile.ui.topscreen.statsKey
import org.jetbrains.compose.resources.painterResource

/**
 * The top screen while the main menu is on the second display ([AppState.dualMenu]): the same [AppState] as [App], drawn
 * by [DualMenu.top]: information about what the bottom screen highlights, never focused UI. It has the theme and the
 * launcher locals [App] has ([MenuLocals]), from the same settings; the image loader is App's (process-wide).
 * There is no pad here, so the footer follows a connected controller alone. [inSkin]: drawn in the menu skin's top glass
 * (two screens in one window), already inside the shell's insets.
 */
@Composable
fun MenuTopScreen(state: AppState, inSkin: Boolean = false) {
    val screen by state.screen.collectAsState()
    val dual by state.dualMenu.collectAsState()
    val selection by state.selection.collectAsState()
    val details by state.topDetails.collectAsState()
    val stats by state.topStats.collectAsState()
    val artLayout by state.artLayout.collectAsState()
    val look = rememberMenuLook(state, screen)
    val controllerConnected = rememberControllerConnected()
    val touchscreen = rememberHasTouchscreen()
    NxTheme(colors = look.colors) {
        MenuLocals(state, look, footerModeFor(controllerConnected, padVisible = inSkin), touchscreen, controllerConnected) {
            BoxWithConstraints(
                Modifier.fillMaxSize().background(LocalNxColors.current.background)
                    .let { if (inSkin) it else it.windowInsetsPadding(nxScreenInsets()) }.clipToBounds(),
            ) {
                // No HandheldShell here: the screen's own shape and size, as the shell gives App's pages.
                CompositionLocalProvider(LocalPortrait provides (maxHeight > maxWidth), LocalWindowSize provides DpSize(maxWidth, maxHeight)) {
                    when (val top = menuTop(dual, screen, selection.index, state.homeView.collectAsState().value.top)) {
                        // The feed may lag the highlight by a frame: never another game's page meanwhile.
                        is TopContent.GameDetails -> details?.takeIf { it.entry.game.path == top.entry.game.path }
                            ?.let { TopDetailsPage(it, onAchievements = state::openRaPanel) } ?: Backdrop()
                        // As the details: never another console's or collection's stats while the feed catches up.
                        is TopContent.ConsoleStats, is TopContent.CollectionStats -> stats?.takeIf { it.key == statsKey(top) }
                            ?.let { TopStatsPage(it, onLaunch = { state.launchFromTop(it) }, prefer = artLayout.backdrop) } ?: Backdrop()
                        TopContent.Backdrop -> Backdrop()
                    }
                }
            }
        }
    }
}

/** [DualMenu.top] while the menu is on the second display ([dual]); else the backdrop. */
internal fun menuTop(dual: Boolean, screen: Screen, index: Int, mostPlayed: Listed? = null): TopContent =
    if (dual) DualMenu.top(screen, index, mostPlayed) else TopContent.Backdrop

/**
 * What the menu's top screen shows with nothing to say ([Backdrop]), in [colors], for a window that is not the menu's:
 * nothing in it takes a touch or a key.
 */
@Composable
fun IdleTopScreen(colors: NxColors) {
    NxTheme(colors = colors) {
        Box(Modifier.fillMaxSize().background(LocalNxColors.current.background).windowInsetsPadding(nxScreenInsets()).clipToBounds()) {
            Backdrop()
        }
    }
}

/** Every other page: the app backdrop, dimmed, with the NX logo in the middle. */
@Composable
private fun Backdrop() {
    Box(Modifier.fillMaxSize()) {
        NxScreenBackground(url = null, fallback = Res.drawable.background, fade = false, modifier = Modifier.fillMaxSize(), centred = true)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = BACKDROP_DIM)))   // role: the other pages' app backdrop dim, lighter than a game's Backdrop (BACKDROP_OPACITY)
        Image(
            painterResource(Res.drawable.nx_logo), contentDescription = null, colorFilter = ColorFilter.tint(LocalNxColors.current.listText),
            modifier = Modifier.align(Alignment.Center).size(width = 96.dp, height = 92.dp),   // the mark's 80:77
        )
    }
}

private const val BACKDROP_DIM = 0.5f

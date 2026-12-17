package com.nxredux.mobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.ui.nx.FooterMode
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.LocalFooterMode
import com.nxredux.mobile.ui.nx.LocalLauncherChrome
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.LocalTopRow
import com.nxredux.mobile.ui.nx.mainMenuBodyChrome
import com.nxredux.mobile.ui.nx.tabSwipe

/**
 * The main menu's Widgets page ([Screen.Widgets]): the tab row (no word of its own, none lit; with the tab words off
 * its name alone, [pageWords]), the body a sideways swipe moves between the tabs on, and the bottom row's hints.
 */
@Composable
internal fun WidgetsPage(state: AppState, s: Screen.Widgets, selection: State<ListSelection>) {
    val shown = LocalLauncherChrome.current
    val chrome = remember(shown) { mainMenuBodyChrome(shown) }
    val bar = s.tabBar
    val tabWords = shown.toggles.tabWords
    val words = remember(bar, tabWords) { pageWords(tabBarWords(bar.categories, bar.index), MenuCategory.WIDGETS.label.uppercase(), bar.index, tabWords) }
    val title = tabBarTitle(bar)
    val topRow = shown.toggles.topRowShown(
        words = title != null || tabWords || shown.toggles.tabName,
        touchscreen = false, small = false, kidsLock = false, details = false,
    )
    CompositionLocalProvider(LocalLauncherChrome provides chrome, LocalFooterMode provides FooterMode.BUTTONS, LocalTopRow provides topRow) {
        Box(Modifier.fillMaxSize().tabSwipe(pagedTabs(s) != null && s.edit == null, state::swipeTab)) {
            MenuHintsRow(
                state::onButton, showHints = menuRowHintsShown(shown.buttonHints, shown.noBar, s),
                modifier = Modifier.align(Alignment.BottomStart).padding(bottom = menuEdge()), alone = true,
            ) { NO_HINTS }
            MenuTopRow(words.labels, words.selected, { state.selectTab(words.tabOf(it)) }, title, null, 0)
        }
    }
}

private val NO_HINTS = emptyList<Hint>()

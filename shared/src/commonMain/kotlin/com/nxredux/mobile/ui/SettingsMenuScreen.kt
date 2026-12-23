package com.nxredux.mobile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.LocalFooterMode
import com.nxredux.mobile.ui.components.LocalNxHintBarHidden
import com.nxredux.mobile.ui.components.NX_HINT_BAR_PAD
import com.nxredux.mobile.ui.components.NxHintBar
import com.nxredux.mobile.ui.components.nxPageInset
import com.nxredux.mobile.ui.components.nxScrollFade
import com.nxredux.mobile.ui.pad.NxButton

/** The Settings root's pad hints: A opens the section, B goes back to Tools. */
internal val SETTINGS_ROOT_HINTS = listOf(Hint(NxButton.A, "Open"), Hint(NxButton.B, "Back"))

/**
 * Tools -> Settings: the section block alone, as [SettingsRootScreen] draws it. A tap on a
 * section opens it ([onTap]); A opens, B goes back to Tools. [rowsFocused], [hintBar] and [onHint]: as [SettingsRootScreen].
 */
@Composable
fun SettingsMenuScreen(
    screen: Screen.SettingsMenu, selectedIndex: Int,
    onTap: (Int) -> Unit, modifier: Modifier = Modifier,
    rowsFocused: Boolean = false, hintBar: Boolean = false, onHint: ((NxButton) -> Unit)? = null,
) = SettingsRootScreen(
    SETTINGS_TITLE, screen.sections.map { it.label }, emptyList(), selectedIndex, onTap, modifier,
    rowsFocused = rowsFocused, hintBar = hintBar, onHint = onHint,
)

/**
 * A root page in the Settings style (Settings, Apps → Artwork): its word block ([SettingsWordBlock] with [title] and
 * [words]) anchored bottom-left at the gutter, [settingsContentBottom] up, while it leaves room to spare ([settingsRootBlockY]); the status [lines] ([SettingsStatusLines])
 * at the top left, [SETTINGS_MARK_TOP] down; [headline] and [description]: a tool's head in the block ([SettingsWordHead]). On a short screen the lines push the block down, never draw over it. The rest
 * of the screen is empty ([SettingsBackground]). A tap on a word calls [onTap];
 * A opens, B goes back to Tools. [rowsFocused]: the two-pane stage's left pane while its page has the focus (the current
 * word drops to the open grey with a "›"). [hintBar]: draw the page's [hints] (the root's A/B, [SETTINGS_ROOT_HINTS]) in a
 * row of their own right under the block ([settingsContentBottom]; [onHint] answers a tap on one); a two-pane left pane
 * passes no hints, its empty bar keeping the row its hints are drawn in beside it. [top]: drawn above the status lines
 * (Artwork's key card).
 */
@Composable
fun SettingsRootScreen(
    title: String, words: List<String>, lines: List<String>, selectedIndex: Int,
    onTap: (Int) -> Unit, modifier: Modifier = Modifier,
    rowsFocused: Boolean = false, hintBar: Boolean = false, onHint: ((NxButton) -> Unit)? = null,
    headline: String? = null, description: List<String> = emptyList(),
    hints: List<Hint> = SETTINGS_ROOT_HINTS, extra: (@Composable () -> Unit)? = null,
    top: (@Composable () -> Unit)? = null,
) {
    val barRow = settingsBarRow(hintBar, LocalFooterMode.current, LocalNxHintBarHidden.current)
    Column(modifier.fillMaxSize()) {
        // The block bottom-anchored (the lines at the top) while it leaves room to spare, else from the top
        // ([settingsRootBlockY]); where it can't fit (a skin's small touch screen), the page scrolls under the fade
        // ([nxScrollFade]), the current word kept in view clear of it ([SettingsWordBlock]).
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val scroll = rememberScrollState()
            Column(
                Modifier.fillMaxWidth().nxScrollFade(scroll).verticalScroll(scroll)
                    .heightIn(min = maxHeight),
                verticalArrangement = if (lines.isEmpty() && top == null) SettingsRootBlockArrangement else Arrangement.SpaceBetween,
            ) {
                if (lines.isNotEmpty() || top != null) Column(
                    Modifier.padding(start = settingsSectionStart(), top = SETTINGS_MARK_TOP, end = nxPageInset().end),
                ) {
                    top?.invoke()
                    if (lines.isNotEmpty()) SettingsStatusLines(lines)
                }
                SettingsWordBlock(
                    title, words, selectedIndex, rowsFocused, onTap,
                    // scrolled to its top (a skin's small touch screen), "Settings" as far off the screen's edge as the hints below
                    Modifier.padding(start = settingsSectionStart(), end = settingsPlateEnd(), top = NX_HINT_BAR_PAD, bottom = settingsContentBottom(barRow)),
                    headline = headline, description = description, extra = extra,
                )
            }
        }
        if (barRow) NxHintBar(hints, onHint = onHint)
    }
}

/**
 * Where a root page's lone word block starts in a page [total] px tall: on the bottom while the room it leaves above is
 * a quarter of the page or more, else near the top, [topGap] down (as far as the room allows). On the bottom a short
 * screen (a small handheld held sideways) would leave a thin band of nothing over a block that fills the page, the words
 * pressed to its foot.
 */
internal fun settingsRootBlockY(total: Int, block: Int, topGap: Int): Int =
    (total - block).let { free -> if (free * 4 >= total) free else topGap.coerceIn(0, maxOf(free, 0)) }

/**
 * [settingsRootBlockY] as the root page column's arrangement (its one child, the word block). Near the top, the block's
 * label sits where a Settings page's first row does ([SETTINGS_ROWS_TOP]); its own top padding is already part of it.
 */
private object SettingsRootBlockArrangement : Arrangement.Vertical {
    override fun Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
        var y = settingsRootBlockY(totalSize, sizes.sum(), (SETTINGS_ROWS_TOP - NX_HINT_BAR_PAD).roundToPx())
        sizes.forEachIndexed { i, h -> outPositions[i] = y; y += h }
    }
}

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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.nx.FooterMode
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.LocalFooterMode
import com.nxredux.mobile.ui.nx.LocalNxHintBarHidden
import com.nxredux.mobile.ui.nx.NX_HINT_BAR_PAD
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxHintBar
import com.nxredux.mobile.ui.nx.hintBarDrawn
import com.nxredux.mobile.ui.nx.nxPageInset
import com.nxredux.mobile.ui.nx.nxScrollFade

/** The Settings root's pad hints: A opens the section, B goes back to Tools. */
internal val SETTINGS_ROOT_HINTS = listOf(Hint(NxButton.A, "Open"), Hint(NxButton.B, "Back"))

/**
 * Tools -> Settings: the section block ([SettingsSectionBlock]) alone, as [SettingsRootScreen] draws it. A tap on a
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
 * A root page in the Settings style (Settings, Tools → Artwork): its word block ([SettingsWordBlock] with [title] and
 * [words]) anchored bottom-left at the gutter, [settingsWordsBottom] up; the status [lines] ([SettingsStatusLines])
 * at the top left, [SETTINGS_MARK_TOP] down; [headline] and [description]: a tool's head in the block ([SettingsWordHead]). On a short screen the lines push the block down, never draw over it. The rest
 * of the screen is empty ([SettingsBackground]). A tap on a word calls [onTap];
 * A opens, B goes back to Tools. [rowsFocused]: the two-pane stage's left pane while its page has the focus (the current
 * word drops to the open grey with a "›"). [hintBar]: draw the page's [hints] (the root's A/B, [SETTINGS_ROOT_HINTS]) in a
 * row of their own right under the block ([settingsWordsBottom]; [onHint] answers a tap on one); a two-pane left pane
 * passes no hints, its empty bar keeping the row its hints are drawn in beside it.
 */
@Composable
fun SettingsRootScreen(
    title: String, words: List<String>, lines: List<String>, selectedIndex: Int,
    onTap: (Int) -> Unit, modifier: Modifier = Modifier,
    rowsFocused: Boolean = false, hintBar: Boolean = false, onHint: ((NxButton) -> Unit)? = null,
    headline: String? = null, description: List<String> = emptyList(),
    hints: List<Hint> = SETTINGS_ROOT_HINTS, extra: (@Composable () -> Unit)? = null,
) {
    val barRow = settingsWordsBarRow(hintBar, LocalFooterMode.current, LocalNxHintBarHidden.current)
    Column(modifier.fillMaxSize()) {
        // The block bottom-anchored (the lines at the top) while it fits; where it can't (a skin's small touch screen),
        // the page scrolls under the fade ([nxScrollFade]), the current word kept in view clear of it ([SettingsWordBlock]).
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val scroll = rememberScrollState()
            Column(
                Modifier.fillMaxWidth().nxScrollFade(scroll).verticalScroll(scroll)
                    .heightIn(min = maxHeight),
                verticalArrangement = if (lines.isEmpty()) Arrangement.Bottom else Arrangement.SpaceBetween,
            ) {
                if (lines.isNotEmpty()) SettingsStatusLines(
                    lines,
                    Modifier.padding(
                        start = settingsSectionStart(), top = SETTINGS_MARK_TOP, end = settingsPlateEnd(),
                    ),
                )
                SettingsWordBlock(
                    title, words, selectedIndex, rowsFocused, onTap,
                    // scrolled to its top (a skin's small touch screen), "Settings" as far off the screen's edge as the hints below
                    Modifier.padding(start = settingsSectionStart(), end = settingsPlateEnd(), top = NX_HINT_BAR_PAD, bottom = settingsWordsBottom(barRow)),
                    headline = headline, description = description, extra = extra,
                )
            }
        }
        if (barRow) NxHintBar(hints, onHint = onHint)
    }
}

/**
 * Whether a root page draws its hint bar's row under the block: asked for ([hintBar]) and drawn under [footer] and
 * [hidden] ([hintBarDrawn]); an empty bar keeps its row too.
 */
internal fun settingsWordsBarRow(hintBar: Boolean, footer: FooterMode, hidden: Boolean): Boolean =
    hintBar && hintBarDrawn(footer, hidden, always = false)

/**
 * The block's bottom inset: none on a bar's row ([barRow]), whose own room is the gap, so the last line sits on it;
 * else [SETTINGS_WORDS_BOTTOM], the last word on the bottom line. Inside a pad skin the same.
 */
internal fun settingsWordsBottom(barRow: Boolean): Dp = if (barRow) 0.dp else SETTINGS_WORDS_BOTTOM

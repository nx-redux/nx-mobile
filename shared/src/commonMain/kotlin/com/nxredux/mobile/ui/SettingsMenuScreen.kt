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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.nx.LocalFooterMode
import com.nxredux.mobile.ui.nx.LocalNxHintBarEnd
import com.nxredux.mobile.ui.nx.LocalNxHintBarHidden
import com.nxredux.mobile.ui.nx.LocalNxHintBarStart
import com.nxredux.mobile.ui.nx.NxFittedHints
import com.nxredux.mobile.ui.nx.hintBarDrawn
import com.nxredux.mobile.ui.nx.openedLabel
import com.nxredux.mobile.ui.nx.visibleBarHints
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxHintBar
import com.nxredux.mobile.ui.nx.NX_HINT_BAR_PAD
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
 * [words]) anchored bottom-left at the gutter and [SETTINGS_WORDS_BOTTOM] up; the status [lines] ([SettingsStatusLines])
 * at the top left, [SETTINGS_MARK_TOP] down; [headline] and [description]: a tool's head in the block ([SettingsWordHead]). On a short screen the lines push the block down, never draw over it. The rest
 * of the screen is empty ([SettingsBackground]). A tap on a word calls [onTap];
 * A opens, B goes back to Tools. [rowsFocused]: the two-pane stage's left pane while its page has the focus (the current
 * word drops to the open grey with a "›"). [hintBar]: draw the page's [hints] (the root's A/B, [SETTINGS_ROOT_HINTS])
 * ([onHint] answers a tap on one): on the last word's line at the right where they fit beside it, else in a row of
 * their own under the block ([wordsHintsPlace]); the wide stage draws its own bar, so it passes false.
 */
@Composable
fun SettingsRootScreen(
    title: String, words: List<String>, lines: List<String>, selectedIndex: Int,
    onTap: (Int) -> Unit, modifier: Modifier = Modifier,
    rowsFocused: Boolean = false, hintBar: Boolean = false, onHint: ((NxButton) -> Unit)? = null,
    headline: String? = null, description: List<String> = emptyList(),
    hints: List<Hint> = SETTINGS_ROOT_HINTS, extra: (@Composable () -> Unit)? = null,
) {
    val scroll = rememberScrollState()
    val barDrawn = hintBar && hintBarDrawn(LocalFooterMode.current, LocalNxHintBarHidden.current, always = false)
    val shown = visibleBarHints(hints)
    val wordStart = settingsSectionStart()
    val lastWord = words.lastOrNull()?.let { openedLabel(it, rowsFocused && selectedIndex == words.lastIndex) }.orEmpty()
    val wordStyle = settingsWordStyle()
    val measurer = rememberTextMeasurer()
    val pageInset = nxPageInset()
    val barEnd = LocalNxHintBarEnd.current ?: LocalNxHintBarStart.current ?: pageInset.end
    Layout(
        content = {
            // The block bottom-anchored (the lines at the top) while it fits; where it can't (a skin's small touch screen),
            // the page scrolls under the fade ([nxScrollFade]), the current word kept in view clear of it ([SettingsWordBlock]).
            BoxWithConstraints(Modifier.fillMaxWidth()) {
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
                        Modifier.padding(start = settingsSectionStart(), end = settingsPlateEnd(), top = NX_HINT_BAR_PAD, bottom = SETTINGS_WORDS_BOTTOM),
                        headline = headline, description = description, extra = extra,
                    )
                }
            }
            if (barDrawn) {
                NxHintBar(hints, onHint = onHint)
                // Beside the last word: measured and placed from its right edge, so its ground never reaches the words.
                CompositionLocalProvider(LocalNxHintBarStart provides 0.dp, LocalNxHintBarEnd provides barEnd) {
                    NxHintBar(hints, onHint = onHint)
                }
                NxFittedHints(shown, room = HINTS_PROBE_ROOM, onHint = null)   // only measured: the hints' width in a bar
            }
        },
        modifier = modifier.fillMaxSize(),
    ) { measurables, c ->
        val width = c.maxWidth
        val height = c.maxHeight
        val wordEnd = wordStart.roundToPx() + measurer.measure(lastWord, wordStyle, maxLines = 1, softWrap = false).size.width
        val hintsWidth = measurables.getOrNull(3)?.measure(Constraints())?.width ?: 0
        // The words scrolling: a word past the last one's right edge may slide under hints beside it. Not yet measured
        // (Int.MAX_VALUE) counts as not scrolling.
        val scrolls = scroll.maxValue in 1 until Int.MAX_VALUE
        val place = wordsHintsPlace(barDrawn, hintsWidth, wordEnd, WORDS_HINTS_GAP.roundToPx(), width, barEnd.roundToPx(), scrolls)
        val bar = when (place) {
            WordsHintsPlace.ROW -> measurables[1].measure(Constraints(maxWidth = width, maxHeight = height))
            WordsHintsPlace.BESIDE -> (wordEnd + WORDS_HINTS_GAP.roundToPx()).let { x -> measurables[2].measure(Constraints.fixedWidth(width - x).copy(maxHeight = height)) }
            WordsHintsPlace.NONE -> null
        }
        val blockHeight = if (place == WordsHintsPlace.ROW) (height - (bar?.height ?: 0)).coerceAtLeast(0) else height
        val block = measurables[0].measure(Constraints.fixed(width, blockHeight))
        layout(width, height) {
            block.place(0, 0)
            when (place) {
                WordsHintsPlace.ROW -> bar?.place(0, blockHeight)
                WordsHintsPlace.BESIDE -> bar?.place(width - bar.width, height - bar.height)
                WordsHintsPlace.NONE -> Unit
            }
        }
    }
}

/** Where a word page's hint bar goes in one pane ([SettingsRootScreen], [wordsHintsPlace]). */
internal enum class WordsHintsPlace {
    /** No bar and no row kept for it: the last word rests on the bottom line. */
    NONE,
    /** On the last word's line at the right end, the word on the bottom line. */
    BESIDE,
    /** In a row of its own under the block. */
    ROW,
}

/**
 * Where a word page's hint bar goes (all px): none while it is not drawn ([barDrawn]) or shows no hints ([hintsWidth]
 * 0); beside the last word when the hints fit between its right edge ([wordEnd], from the row's left) plus [gap] and
 * the bar's right padding ([barEnd]) in [rowWidth], and the words do not scroll ([scrolls]: another word could slide
 * under them); else a row of its own.
 */
internal fun wordsHintsPlace(
    barDrawn: Boolean, hintsWidth: Int, wordEnd: Int, gap: Int, rowWidth: Int, barEnd: Int, scrolls: Boolean,
): WordsHintsPlace = when {
    !barDrawn || hintsWidth <= 0 -> WordsHintsPlace.NONE
    !scrolls && wordEnd + gap + hintsWidth <= rowWidth - barEnd -> WordsHintsPlace.BESIDE
    else -> WordsHintsPlace.ROW
}

/** The clear room between the last word and hints beside it. */
private val WORDS_HINTS_GAP = 24.dp

/** Room enough for any bar's hints in one line: the width probe's. */
private val HINTS_PROBE_ROOM = 10_000.dp

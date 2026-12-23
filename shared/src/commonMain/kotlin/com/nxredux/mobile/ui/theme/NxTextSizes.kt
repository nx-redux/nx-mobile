package com.nxredux.mobile.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.ui.components.HINT_GLYPH_SIZE

/**
 * The app's text sizes. Every size here is a role, named for what the text is, and defined once; a page asks for a
 * role and never writes a size or multiplies one at its call site.
 *
 * - **Roles that follow the list label** ([listLabel]: 62% of the target row pitch, [NxListPitch], never of the rows a
 *   list's height fits, so it is the same in either orientation): the headline above it ([headline]), the secondary
 *   text one [STEP] below it ([secondary]), a caption two steps below ([caption]), and their line boxes ([line]).
 * - **Fixed roles**, the same on every screen: the page title, the hint bar, the pad's badge labels, a button's word, a
 *   panel's, a group's and a setup page's titles, a page's lines, a list of bare words, the modal and dialog
 *   texts, the in-game menu's message and info texts, a setting's name, value and description, the notices.
 * - **Roles with steps by layout**: the selection's name ([selectionName], [selectionNameLarge],
 *   [selectionNameDisplay]), the facts that go with it ([selectionFacts]) and its description ([selectionSynopsis]).
 * - **Roles of cards and tiles**: a card's main line, in words ([cardTitle], [cardTitleLarge]) or a figure
 *   ([cardFigure]), its small grey line ([cardSmall]), a tile's name ([tileName], [tileNameLarge]) and the words in
 *   place of a missing picture ([artPlaceholder]).
 * - **Roles of an empty or waiting state**, each the size of the role it stands beside: an empty page's title and
 *   description ([emptyTitle], [emptyBody]), an empty box's ([emptyBoxTitle], [emptyBoxBody]) and the one line in
 *   place of content ([emptyNote], [emptyNotePanel]).
 *
 * No text is a share of the screen height. Sizes are sp: a text follows the system font size unless its site pins it
 * ([pinned]: text on a fixed shape).
 *
 * A size owned by a component is defined with that component:
 * - the tag pill's word and its line: [NX_TAG_TEXT_SP], [NX_TAG_LINE_SP] (NxTagPill.kt);
 * - the art panel's "In use" mark (ArtPanelView.kt) and the welcome card's steps (HomeCards.kt);
 * - text sized to fit its shape: a Backdrop slot's name and count, the PIN pad's digits, a swatch's letter and the
 *   words printed on a pad.
 *
 * The pill button and the hint bar own none: they draw [button] and [hint].
 */
object NxTextSizes {
    /** The list label as a share of its row pitch. */
    const val LABEL_OF_PITCH = 0.62f
    /**
     * One step smaller than the text it goes with: the secondary text. Of the list label it is a row's muted secondary
     * span, a detail line under a headline, an achievement's info lines and a rich row's title; of a rich title, its
     * second line.
     */
    const val STEP = 0.8f
    /** A line box as a share of its text size (rich rows, the achievement page). */
    const val LINE = 1.2f
    /** A rich row's two line boxes together (title and its secondary), as a share of the title. */
    const val RICH_BLOCK_OF_TITLE = (1f + STEP) * LINE
    /** The bold headline of a detail, progress, achievement or empty page, the PIN prompt's title, Kids Mode's clock, the address a netplay guest joins. */
    const val HEADLINE = 1.15f
    /** The hint bar's words as a share of the glyph height. */
    const val HINT_OF_GLYPH = 0.6f
    /** A badge glyph's text as a share of its disc. */
    const val BADGE_OF_DISC = 0.62f

    // --- The list label and its shares (all follow the target row pitch) ---

    /** The list label of rows aiming at [pitch] apart. */
    fun listLabel(pitch: Dp): TextUnit = (pitch.value * LABEL_OF_PITCH).sp
    /** One step smaller than [size] ([STEP]); of the list label, the secondary text. */
    fun secondary(size: TextUnit): TextUnit = size * STEP
    /** Two steps below the list label: a caption, a rich row's second line. */
    fun caption(label: TextUnit): TextUnit = secondary(secondary(label))
    /** The line height (box) for text of [size]. */
    fun line(size: TextUnit): TextUnit = size * LINE
    fun headline(label: TextUnit): TextUnit = label * HEADLINE

    // --- Fixed: not the screen ---

    /** The page title, and a panel's tab words, either orientation. The main menu's own tab words are at [hint]. */
    val pageTitle: TextUnit = 14.sp
    /** The hint bar's words. */
    val hint: TextUnit = (HINT_GLYPH_SIZE.value * HINT_OF_GLYPH).sp
    /** A letter or a mark on a disc [disc] across: a pad label's badge, a warning's !, a widget's ✕ and +. */
    fun badge(disc: Dp): TextUnit = (disc.value * BADGE_OF_DISC).sp
    /** A modal's body text: a text field, a popup list's rows, a help note. */
    val modalText: TextUnit = 16.sp
    /**
     * A modal's small text: a field's label, its notes, and the row's name over a picker's choices or a help note's text
     * (the label of what is read there).
     */
    val modalSmall: TextUnit = 12.sp
    /** A dialog's message. */
    val dialogBody: TextUnit = 15.sp
    /** The in-game menu's message page and its line height. */
    val menuMessage: TextUnit = 16.sp
    val menuMessageLine: TextUnit = 22.sp
    /** The in-game options page's info area and its line height. */
    val menuInfo: TextUnit = 13.sp
    val menuInfoLine: TextUnit = 17.sp

    // --- Titles ---

    /** The title of a panel or a pop-up: a slide panel's, the game panel's (the game's name), a modal's. */
    val panelTitle: TextUnit = 16.sp
    /**
     * The small grey line of a panel's or a page's head: under a panel's title (the console, the progress, the play
     * time, the clock beside it), the Settings pages' title and status lines, a setup page's step counter.
     */
    val panelLine: TextUnit = 13.sp
    /** The title over a group inside a page or a panel, in small capitals ([NxSectionTitle]). */
    val sectionTitle: TextUnit = 11.sp
    /** The lines on a page under its big title, or alone on it: what a tool does, a setup step's lines, when Kids Mode's games open. */
    val pageText: TextUnit = 16.sp
    /** A row of a list of bare words, the selected one in the accent: the in-game menu, a drawer's list. */
    val wordList: TextUnit = 22.sp
    /** The same where the words are the page: Settings' sections. */
    val wordListLarge: TextUnit = 26.sp
    /** The big title of a page that is one step or one tool: a setup page's question, a tool's name, the welcome. */
    val displayTitle: TextUnit = 30.sp

    /** A small technical readout over the game (a Cable Link session's input delay). */
    val readout: TextUnit = 12.sp

    // --- A setting's row ---
    //
    // One setting: its name, its value or the control that changes it, and the text that explains it. The same three
    // sizes wherever a setting is: the Settings and options pages, the in-game Options page and adjust strip, the game
    // panel's Settings tab, the Layout popup.

    /** A setting's name on its row. */
    val settingName: TextUnit = 16.sp
    /** A setting's name in the Layout popup, a small panel whose name, arrows and value share a narrow row: its value's size. */
    val settingNameCompact: TextUnit = 13.sp
    /** A setting's value on its row, whatever draws it: the text, a picker's, a stepper's, a choice's word in a segmented control. */
    val settingValue: TextUnit = 13.sp
    /** The text that explains a setting: under its name, across the list, or a note beside the rows; not the lines under a page's title ([pageText]). */
    val settingDescription: TextUnit = 13.sp
    val settingDescriptionLine: TextUnit = 17.sp

    /** A short message that appears, and a standing warning: a toast, the progress pill, the menu's message, a warning box, a wrong PIN. */
    val notice: TextUnit = 15.sp

    // --- Buttons ---

    /** The word on a button: every pill button wherever it stands, a touch shortcut's. */
    val button: TextUnit = 16.sp
    /**
     * The word on a button of fixed, narrow room: the PIN pad's keys, the button layout editor's four in a row, a
     * choice's in a modal's segmented control.
     */
    val buttonCompact: TextUnit = 14.sp
    /** The word on a button that is its screen's one thing to press: the welcome page's, the Bottom screen step's. */
    val buttonLarge: TextUnit = 20.sp

    // --- The selection's name ---
    //
    // The name of the item selected right now (a game, a console, a collection, a tool): the main thing on its screen,
    // drawn in the accent. One role in three steps, by how the layout shows the name:
    // - [selectionName]: the name on a line of its own or in a caption;
    // - [selectionNameLarge]: the name is the page itself;
    // - [selectionNameDisplay]: the name read from further away.

    /**
     * The selection's name on a line of its own or in a caption: Home's and the Grid's name line, the Carousel's and
     * Backdrop's captions in either orientation, the Game Switcher's full screen name. 18, and 16 on a small screen
     * ([com.nxredux.mobile.ui.smallScreen]), where the name shares a short box with its card.
     */
    fun selectionName(smallScreen: Boolean): TextUnit = if (smallScreen) 16.sp else 18.sp
    /**
     * The selection's name where the name is the page itself: Minimal's names, the launch cover. 38, and 30 where the
     * room is [short] (a Minimal band holding too few rows, the cover on a small screen).
     */
    fun selectionNameLarge(short: Boolean): TextUnit = if (short) 30.sp else 38.sp
    /** The selection's name read from further away: a tablet's top block, the top screen's title. 40 on every screen. */
    val selectionNameDisplay: TextUnit = 40.sp

    // --- The selection's facts ---
    //
    // The text that goes with the selection's name: its console, genre, year and publisher, its play time and
    // trophies, why it is on Home, its place in the list ("12 / 340"), the dot that parts them, and the line over the
    // name (a console, a kind word). One role wherever the name is, in each site's own colours (the hint grey, values
    // in the ink).

    /**
     * The selection's facts, beside the name, under it or over it: a name line's facts and place, the line under the
     * name in a two-line block, the Carousel's and Backdrop's caption rows in either orientation, the Game Switcher's
     * lines, the Details panel's facts line, a tablet's top block and the top screen's lines. 13 on every screen.
     * [small]: 12, the step a small screen ([com.nxredux.mobile.ui.smallScreen]) takes where the facts share a block
     * of fixed room with the name ([nxSelectionBlockFacts]).
     */
    fun selectionFacts(small: Boolean = false): TextUnit = if (small) 12.sp else 13.sp
    /**
     * The selected game's description, a paragraph read with its facts and at their size: the captions', the Details
     * panel's, a tablet's top block's, the top screen's.
     */
    val selectionSynopsis: TextUnit = selectionFacts()
    /** The description's line height at its [size], a little open for a paragraph. */
    fun selectionSynopsisLine(size: TextUnit = selectionSynopsis): TextUnit = size * 1.35f

    // --- Cards and tiles ---
    //
    // What is written on a card or a tile: its main line (words, or a figure that is the point of the card), its small
    // grey line, a tile's name, and the words that stand where its picture would be.

    /** A card's main line in words: the most played game's name, a collection's. [small]: a narrow card, or one lying on its side. */
    fun cardTitle(small: Boolean = false): TextUnit = if (small) 14.sp else 16.sp
    /** The one line written across a whole picture card (Pick a game). */
    val cardTitleLarge: TextUnit = 20.sp
    /**
     * A figure shown big because it is the point: the month's play time, the library's count, a tablet's stats.
     * [small]: a narrow card, one lying on its side, or figures side by side (the RetroAchievements profile's sums).
     */
    fun cardFigure(small: Boolean = false): TextUnit = if (small) 18.sp else 24.sp
    /** The small grey line of a card or a tile: a card's label at its top, what stands under its main line, a tile's second line. */
    val cardSmall: TextUnit = 12.sp
    /** A tile's name under its icon or picture. */
    val tileName: TextUnit = 12.sp
    /** A tile's name where tiles are large and few: Kids Mode's, the top screen's shelf. */
    val tileNameLarge: TextUnit = 14.sp
    /** The words in place of a missing picture: the game's name, "Empty", "No preview". */
    val artPlaceholder: TextUnit = 14.sp

    // --- Empty and waiting states ---
    //
    // What a page, a box or a panel says where its content would be: it has nothing to list, or the content is still
    // coming (then with the spinner, [NxSpinner]). Three blocks draw them: a whole page ([NxEmptyState]), a box where
    // rows or tiles would be ([NxEmptyBoxMessage]) and one line in place of content ([CentredNote]).

    /** An empty page's title, saying what is missing ("No play activity"): the page's headline. */
    fun emptyTitle(label: TextUnit): TextUnit = headline(label)
    /** An empty page's description under its title, saying how to get some: the secondary text. */
    fun emptyBody(label: TextUnit): TextUnit = secondary(label)
    /** An empty or waiting box's title inside a tab or a panel ("No 3D box found", "Searching for 3D box…"): the modal's body text. */
    val emptyBoxTitle: TextUnit = modalText
    /** An empty or waiting box's body under its title: the modal's small text. */
    val emptyBoxBody: TextUnit = modalSmall
    /** The one line in place of a page's content ("No results", "Reading your achievements…"): the secondary text. */
    fun emptyNote(label: TextUnit): TextUnit = secondary(label)
    /** The one line in place of content inside a modal, a sheet or a slide panel ("None found", "Loading…"): the modal's small text. */
    val emptyNotePanel: TextUnit = modalSmall
}

/** [NxTextSizes.selectionName] on this screen. */
@androidx.compose.runtime.Composable
internal fun nxSelectionName(): TextUnit = NxTextSizes.selectionName(com.nxredux.mobile.ui.smallScreen())

/**
 * [NxTextSizes.selectionFacts] in a block that shares fixed room with the name, on this screen: a centred caption's
 * rows and the line over its name, the line under the name in a two-line block (Home's reason, a game list Grid's
 * console and stats). The small step on a small screen; every other site draws the role at 13 on any screen.
 */
@androidx.compose.runtime.Composable
internal fun nxSelectionBlockFacts(): TextUnit = NxTextSizes.selectionFacts(small = com.nxredux.mobile.ui.smallScreen())

/**
 * A modal's text sizes under Android's font size, as every list's text (held by [NxTheme]): [NxTextSizes.modalText]
 * and its siblings.
 */
@androidx.compose.runtime.Composable
internal fun nxModalText(): TextUnit = NxTextSizes.modalText

@androidx.compose.runtime.Composable
internal fun nxModalSmall(): TextUnit = NxTextSizes.modalSmall

@androidx.compose.runtime.Composable
internal fun nxDialogBody(): TextUnit = NxTextSizes.dialogBody

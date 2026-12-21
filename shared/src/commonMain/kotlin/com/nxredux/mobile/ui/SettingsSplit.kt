package com.nxredux.mobile.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.nx.HomeFace
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.homeUnits

/** Which pane of the two-pane Settings a screen is: the categories (left) or a category's pages (right). */
enum class SettingsPane { LEFT, RIGHT }

/** The left pane's share of the width. */
internal const val SETTINGS_SPLIT_LEFT = 0.35f

/** How wide a window must be, against its height, for Settings to split. The unfolded Fold's landscape (933 × 704) is 1.33. */
private const val SPLIT_MIN_ASPECT = 1.3f

/** The narrowest window Settings splits in. */
private val SPLIT_MIN_WIDTH = 600.dp

/**
 * Settings shows its categories and the selected category's options side by side on a wide landscape window (the
 * Flip's 21:9, 16:9–20:9 phones, the unfolded Fold); portrait and narrow windows keep one page at a time.
 */
fun settingsSplit(window: DpSize): Boolean =
    window.width >= SPLIT_MIN_WIDTH && window.width.value >= window.height.value * SPLIT_MIN_ASPECT

/**
 * Whether Settings runs in a tablet's window, by the rule Home's face uses ([homeUnits]) on the whole window (Settings
 * lays out no Home body to measure). A tablet shows every game info element, so the Info groups leave.
 */
fun settingsTablet(window: DpSize): Boolean =
    homeUnits(HomeFrame(window.width.value, window.height.value, window.height > window.width)).face == HomeFace.TV

/**
 * The Settings categories: the sections the Settings root lists (sub-pages open from them). Second screen only while one
 * is connected; Kids Mode only where the platform has it ([kids]).
 */
fun settingsCategories(secondScreen: Boolean = false, kids: Boolean = false): List<SettingsSection> {
    val shown = SettingsSection.entries.filter {
        it.parent == null && it != SettingsSection.KIDS && (it != SettingsSection.SECOND_SCREEN || secondScreen)
    }
    if (!kids) return shown
    // Kids Mode just above System, where a parent looks for it.
    val at = shown.indexOf(SettingsSection.SYSTEM).takeIf { it >= 0 } ?: shown.size
    return shown.toMutableList().apply { add(at, SettingsSection.KIDS) }
}

/**
 * The pane [screen] is drawn in when Settings splits: the Settings root is the left pane (focused there), a Settings
 * page, sub-page or Emulator Settings page the right; null for any other screen (drawn whole), a game's own Game
 * Settings (a modal over its list, [gameSettingsModal]) included.
 */
fun settingsPane(screen: Screen): SettingsPane? = when (screen) {
    is Screen.SettingsMenu -> SettingsPane.LEFT
    is Screen.EmulatorOptions -> if (gameSettingsModal(screen)) null else SettingsPane.RIGHT
    is Screen.Settings, is Screen.EmulatorList, is Screen.EmulatorConsoles -> SettingsPane.RIGHT
    is Screen.ToolApps -> if (screen.pick == AppPick.GAMES) SettingsPane.RIGHT else null   // the app drawer is a tool, drawn whole
    else -> null
}

/** Whether [screen] draws as the two-pane Settings in [window]: a split window and a Settings pane. */
fun settingsSplitView(window: DpSize, screen: Screen): Boolean = settingsSplit(window) && settingsPane(screen) != null

/**
 * A game's own Game Settings (opened from its context menu, [Screen.EmulatorOptions.game] set), its categories
 * included: a modal over the game list it came from, the same on every window. The console-wide page is not.
 */
fun gameSettingsModal(screen: Screen): Boolean = screen is Screen.EmulatorOptions && screen.game != null

/**
 * Whether [screen]'s hint bars follow Layouts → Button hints as Settings' do: Settings and every page reached from the
 * Tools tab, in one pane or two. Every button there does what a console menu's does, so hidden, the hints go. The
 * launcher screens have their own rule ([LauncherChrome]); a game's own Game Settings is a modal with its own footer.
 */
fun followsButtonHints(screen: Screen): Boolean = when (screen) {
    is Screen.SettingsMenu, is Screen.Settings, is Screen.EmulatorList, is Screen.EmulatorConsoles, is Screen.ToolApps,
    is Screen.CheatDb, Screen.DeviceSync,
    Screen.RetroAchievements, is Screen.RaDownload, Screen.RaProfile, is Screen.RaConsoles, is Screen.RaGames, is Screen.RaGame,
    is Screen.RaAchievement, is Screen.RaSettings,
    is Screen.GameTime, is Screen.GameTimeSessions,
    is Screen.Artwork, is Screen.ArtworkConsoles, is Screen.ArtworkProgress, is Screen.ArtworkSettings, is Screen.ArtworkReset -> true
    is Screen.EmulatorOptions -> !gameSettingsModal(screen)
    else -> false
}

/**
 * No hint bar on [screen], in any pane, and no room kept for one ([com.nxredux.mobile.ui.nx.LocalNxHintBarHidden]):
 * [buttonHints] (Layouts → Button hints) hidden on a page that follows it ([followsButtonHints]).
 */
fun pageHintBarHidden(screen: Screen, buttonHints: Boolean): Boolean = !buttonHints && followsButtonHints(screen)

/**
 * How far the NX-mark watermark moves right (the column browsers only; Settings' background has none,
 * [SettingsBackground]), as a share of the width: split, it centres on the right pane (the left pane's share plus half
 * the rest, less the middle); one page, it stays centred.
 */
fun settingsMarkShift(split: Boolean): Float =
    if (split) SETTINGS_SPLIT_LEFT + (1f - SETTINGS_SPLIT_LEFT) / 2f - 0.5f else 0f

/** The category a right-pane [screen] belongs to (its top section; Emulator Settings is under Emulators, Android games under Library); null otherwise. */
fun settingsCategoryOf(screen: Screen): SettingsSection? = when (screen) {
    is Screen.Settings -> generateSequence(screen.section) { it.parent }.last()
    is Screen.EmulatorList, is Screen.EmulatorConsoles, is Screen.EmulatorOptions -> SettingsSection.EMULATORS
    is Screen.ToolApps -> if (screen.pick == AppPick.GAMES) SettingsSection.LIBRARY else null
    else -> null
}

/**
 * The RetroAchievements column browser on a split window ([settingsSplit], the same rule): a level below the
 * RetroAchievements page (its Settings, the games list, a game's achievements, one achievement) is the focused right
 * pane, the level it came from the dimmed left pane with the row that opened it highlighted ([AppState.raParent]). The
 * page itself is drawn whole (B from the first level returns to it full width), as is every window [settingsSplit]
 * does not split.
 */
fun raSplitView(window: DpSize, screen: Screen): Boolean = settingsSplit(window) && raSplitLevel(screen)

/**
 * The RetroAchievements left pane's width beside a level ([raSplitView]) while it shows the page: its share
 * ([SETTINGS_SPLIT_LEFT]), or wider so the word block (its head included) ends at [sectionRight] with the [gutter] after
 * it, as on the page itself, as Settings' stage keeps its words whole; the list keeps [SETTINGS_FRAME_MIN] unless the
 * share itself leaves less.
 */
// Unlike Settings' stage ([settingsFrameLeft]), the left pane grows rather than the frame shrinking: the right side is a list, not a fixed frame.
fun raSplitLeftWidth(stageWidth: Dp, sectionRight: Dp, gutter: Dp): Dp =
    maxOf(stageWidth * SETTINGS_SPLIT_LEFT, minOf(sectionRight + gutter, stageWidth - SETTINGS_FRAME_MIN))

/** [raSplitLeftWidth] as [SplitPanes]' left share of the stage. */
fun raSplitLeftShare(stageWidth: Dp, sectionRight: Dp, gutter: Dp): Float =
    if (stageWidth > 0.dp) raSplitLeftWidth(stageWidth, sectionRight, gutter) / stageWidth else SETTINGS_SPLIT_LEFT

/** Whether [screen] is a RetroAchievements level drawn beside its parent when the window splits ([raSplitView]). */
fun raSplitLevel(screen: Screen): Boolean =
    screen is Screen.RaSettings || screen is Screen.RaConsoles || screen is Screen.RaGames || screen is Screen.RaGame || screen is Screen.RaAchievement || screen is Screen.RaProfile

/**
 * The Game Tracker column browser on a split window ([settingsSplit], the same rule): a game's sessions are the focused
 * right pane, the tracker list the dimmed left pane with that game's row highlighted ([AppState.gameTimeParent]). The
 * list itself is drawn whole and previews nothing, as the RetroAchievements levels.
 */
fun gameTimeSplitView(window: DpSize, screen: Screen): Boolean = settingsSplit(window) && screen is Screen.GameTimeSessions

/**
 * Artwork on Settings' wide stage ([settingsSplit], the same rule): the Artwork page and every page under it (Fetch by
 * console, Progress, Settings, Reset artwork), its words on the left, the page or the highlighted word's preview on the
 * right ([ArtworkStageScreen]). Narrow and portrait windows draw one page at a time.
 */
fun artworkSplitView(window: DpSize, screen: Screen): Boolean =
    settingsSplit(window) && (screen is Screen.Artwork || artworkSplitLevel(screen))

/** The Artwork page's words whose page opens in the right frame: RIGHT goes into it, as A. Fetch missing details has none. */
private val ARTWORK_OPENS = setOf(ArtworkAction.FETCH_BY_CONSOLE, ArtworkAction.PROGRESS, ArtworkAction.SETTINGS)

/**
 * [button] as an Artwork page hears it on the split stage ([artworkSplitView]), as the two-pane Settings: RIGHT on a word
 * whose page opens in the right frame ([selected] row) is A, LEFT on a page under it is B (back a level). Artwork's
 * Settings rows get theirs from the row edit ([rowEditTwoPane]); a confirm or the key card keeps LEFT / RIGHT.
 */
internal fun artworkTwoPaneButton(screen: Screen, button: NxButton, selected: Int): NxButton = when (screen) {
    is Screen.Artwork ->
        if (button == NxButton.RIGHT && screen.tipFocus < 0 && screen.rows.getOrNull(selected)?.action in ARTWORK_OPENS) NxButton.A else button
    is Screen.ArtworkConsoles -> if (button == NxButton.LEFT) NxButton.B else button
    is Screen.ArtworkProgress -> if (button == NxButton.LEFT && !screen.confirmCancel) NxButton.B else button
    is Screen.ArtworkReset -> if (button == NxButton.LEFT && !screen.confirm) NxButton.B else button
    else -> button
}

/** Whether [screen] is a page under the Artwork page, drawn in the stage's right frame when the window splits ([artworkSplitView]). */
fun artworkSplitLevel(screen: Screen): Boolean =
    screen is Screen.ArtworkConsoles || screen is Screen.ArtworkProgress || screen is Screen.ArtworkSettings || screen is Screen.ArtworkReset

/**
 * Whether [screen] is drawn as two panes in [window]: the two-pane Settings or a column browser (RetroAchievements,
 * Game Tracker). Artwork's stage has Settings' background, so no centred watermark to move ([artworkSplitView]).
 */
fun twoPaneView(window: DpSize, screen: Screen): Boolean =
    settingsSplitView(window, screen) || raSplitView(window, screen) || gameTimeSplitView(window, screen)

/** The RetroAchievements page's row that opened [screen] (Achievements, Settings), highlighted in the left pane; null below that. */
fun raPageRow(screen: Screen): Int? = when (screen) {
    Screen.RaProfile -> RaAction.entries.indexOf(RaAction.PROFILE)
    is Screen.RaConsoles -> RaAction.entries.indexOf(RaAction.ACHIEVEMENTS)
    is Screen.RaSettings -> RaAction.entries.indexOf(RaAction.SETTINGS)
    else -> null
}

/** The level a RetroAchievements left pane shows ([AppState.raParent]): its [screen] and the highlighted [row], the one that opened the right pane. */
data class RaParent(val screen: Screen, val row: Int)

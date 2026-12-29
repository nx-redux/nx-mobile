package com.nxredux.mobile.ui

import com.nxredux.mobile.library.MergedLabels
import com.nxredux.mobile.settings.BackdropArt
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.background
import com.nxredux.mobile.shared.res.nav_icon_delete
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.HintTouch
import com.nxredux.mobile.ui.components.KeepUntilLoaded
import com.nxredux.mobile.ui.components.LocalNxTapOpens
import com.nxredux.mobile.ui.components.NxDialog
import com.nxredux.mobile.ui.components.NxRow
import com.nxredux.mobile.ui.components.NxScreenBackground
import com.nxredux.mobile.ui.components.NxTapNeverOpens
import com.nxredux.mobile.ui.games.homeCoverTrim
import com.nxredux.mobile.ui.layouts.LocalLauncherChrome
import com.nxredux.mobile.ui.pad.LocalPortrait
import com.nxredux.mobile.ui.pad.NxButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.transformations

/** A Full screen card's picture: the resume frame, else the scraped screenshot unless it failed to load; null: the box chain. */
internal fun switcherCardPicture(resumeFrame: String?, screenshot: String?, failed: Set<String>): String? =
    resumeFrame ?: screenshot?.takeIf { it !in failed }

/**
 * The switcher's hints: B Back, and with a game Y Remove (touch: a trash icon) and A Resume (Start for one with no state
 * to resume). [gameBehind]: the switcher was opened from a running game, so A on another card is Switch; on that game's
 * own ([live]) A goes back to it, and there is no Remove.
 */
internal fun switcherHints(entry: SwitcherEntry?, live: Boolean = false, gameBehind: Boolean = false): List<Hint> = when {
    entry == null -> listOf(Hint(NxButton.B, "Back"))
    live -> listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Back to game"))
    else -> listOf(
        Hint(NxButton.B, "Back"), Hint(NxButton.Y, "Remove", HintTouch.Icon(Res.drawable.nav_icon_delete)),
        Hint(NxButton.A, if (gameBehind) "Switch" else if (entry.resume.canResume) "Resume" else "Start"),
    )
}

/**
 * The switcher's List rows (Layouts → Game Switcher layout: List), in its order: games sharing a name labelled as a
 * merged console list's ([MergedLabels]: "Tetris (GB)", "<stem> (GB)", the stem), and an extra folder's copy of one
 * file under one tag told apart by its folder subtitle, as a game list's.
 */
internal fun switcherListRows(entries: List<SwitcherEntry>): List<NxRow> {
    val labels = MergedLabels.labels(entries.map { MergedLabels.Row(it.game.shownName, it.game.fileName, it.system.tag) })
    return entries.mapIndexed { i, e -> NxRow(labels[i] ?: e.game.shownName, secondary = e.game.subtitle, tag = e.game.badge) }
}

/**
 * The Game Switcher in its layout (Layouts → Game Switcher layout): [Screen.Switcher.list] a game list's List of the
 * recent games ([GameSwitcherListScreen]), else Full screen. The List's [info]: the selected game's (kept to
 * its Info group); [headerInfo]: its line under the title ([gameListHeaderFor]). [dual]: the menu is on the second display.
 * [backdropArt]: Layouts → Art type, the kind a Full screen card's box shows first ([boxShown]).
 * [now]: the clock the cards' save times are told by. [onGrown]: a Full screen card has reached its game's place
 * ([Screen.Switcher.grown]).
 */
@Composable
fun GameSwitcherScreen(
    screen: Screen.Switcher, onButton: (NxButton) -> Unit, now: Long, modifier: Modifier = Modifier, info: () -> List<InfoLine> = { emptyList() },
    headerInfo: () -> List<InfoLine> = { emptyList() }, onSelect: (Int) -> Unit = {}, onOpen: (Int) -> Unit = {},
    backdropArt: BackdropArt = BackdropArt.BOX3D, dual: Boolean = false, onGrown: () -> Unit = {},
) {
    if (screen.list && screen.entries.isNotEmpty()) GameSwitcherListScreen(screen, onButton, onSelect, onOpen, modifier, info, headerInfo, dual)
    else GameSwitcherFullScreen(screen, onButton, onGrown, now, modifier, backdropArt)
}

/**
 * The switcher's List: a game list's List titled Recent over its games ([switcherListRows]), the
 * selected one's resume frame behind the rows (else its screenshot, else its abstract picture, as List Home's Continue);
 * the List's own band, glide, marquee and hidden-hints behaviour. UP/DOWN move (AppState); A Resume, Y Remove, B Back.
 */
@Composable
private fun GameSwitcherListScreen(
    screen: Screen.Switcher, onButton: (NxButton) -> Unit, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit,
    modifier: Modifier, info: () -> List<InfoLine>, headerInfo: () -> List<InfoLine>, dual: Boolean,
) {
    val entry = screen.entries.getOrNull(screen.index)
    // Equal hints keep one list, so the hint bar recomposes only when they change (a move between two resumable games: never).
    val hints = rememberUpdatedState(remember(entry?.resume?.canResume, entry == null) { switcherHints(entry) })
    val shownInfo = rememberUpdatedState(info)
    val shownHeader = rememberUpdatedState(headerInfo)
    val index = rememberUpdatedState(screen.index)
    Box(modifier.fillMaxSize().background(Color.Black)) {
        // The pictures in turn ([continuePictures]): one that will not load gives way to the next, as Home's Continue card.
        val portrait = LocalPortrait.current   // a hero screenshot never fills a portrait background
        val pictures = remember(entry, portrait) { entry?.let { continuePictures(it.resume.previewPath, Listed(it.system, it.game), portrait) }.orEmpty() }
        var failed by remember(entry) { mutableIntStateOf(0) }
        val picture = pictures.getOrNull(failed)
        // The resume frame is a copy of the whole game view: trimmed of its letterbox first ([homeCoverTrim]), as Continue's.
        val context = LocalPlatformContext.current
        val preview = entry?.resume?.previewPath
        if (picture == null) NxScreenBackground(url = null, fallback = Res.drawable.background, fade = false, modifier = Modifier.fillMaxSize(), centred = true)
        else KeepUntilLoaded(picture) { shown, done ->
            val request = remember(shown, context) {
                if (shown == preview) ImageRequest.Builder(context).data(shown).transformations(homeCoverTrim()).memoryCacheKey("$shown#trim").build() else null
            }
            NxScreenBackground(
                url = shown, fallback = null, fade = true, modifier = Modifier.fillMaxSize(), request = request,
                onFailed = { done(); if (shown == picture) failed++ }, onLoaded = done,
            )
        }
        // A row launches its game: tap to highlight, tap again to resume, as a game list's. Its header follows a console
        // list's rules, on two screens too ([gameListChrome]).
        CompositionLocalProvider(LocalNxTapOpens provides NxTapNeverOpens, LocalLauncherChrome provides gameListChrome(LocalLauncherChrome.current, dual)) {
            GameListFrame(
                "Recent", MenuStyle.LIST, hints, { index.value }, dataKey = screen.entries,
                gridTiles = { emptyList() }, backdropGames = { emptyList() },
                listRows = { switcherListRows(screen.entries) }, captionTitle = { entry?.game?.shownName },
                onSelect = onSelect, onOpen = onOpen, onHint = onButton, info = { shownInfo.value() }, headerInfo = { shownHeader.value() }, recentIcon = false,
            )
        }
        if (screen.confirmRemove && entry != null) RemoveDialog(entry, onButton)
    }
}

@Composable
internal fun RemoveDialog(entry: SwitcherEntry, onButton: (NxButton) -> Unit) = NxDialog(
    "Remove", "Remove \"${entry.game.shownName}\" from recents?",
    onConfirm = { onButton(NxButton.A) }, confirmLabel = "Remove", onCancel = { onButton(NxButton.B) },
)

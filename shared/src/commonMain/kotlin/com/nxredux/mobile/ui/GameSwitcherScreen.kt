package com.nxredux.mobile.ui

import com.nxredux.mobile.library.MergedLabels
import com.nxredux.mobile.library.path
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.settings.BackdropArt
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.background
import com.nxredux.mobile.shared.res.nav_icon_delete
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.HintTouch
import com.nxredux.mobile.ui.components.KeepUntilLoaded
import com.nxredux.mobile.ui.components.LocalNxHintBarHidden
import com.nxredux.mobile.ui.components.LocalNxTapOpens
import com.nxredux.mobile.ui.components.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.components.NxDialog
import com.nxredux.mobile.ui.components.NxEmptyState
import com.nxredux.mobile.ui.components.NxHintBar
import com.nxredux.mobile.ui.components.NxRow
import com.nxredux.mobile.ui.components.NxScreenBackground
import com.nxredux.mobile.ui.components.NxTapNeverOpens
import com.nxredux.mobile.ui.components.NxTopIcons
import com.nxredux.mobile.ui.components.TOP_ICON_INSET
import com.nxredux.mobile.ui.components.detectStepSwipe
import com.nxredux.mobile.ui.components.nxPageInset
import com.nxredux.mobile.ui.components.swallowTaps
import com.nxredux.mobile.ui.components.touchIcons
import com.nxredux.mobile.ui.components.touchOnly
import com.nxredux.mobile.ui.games.NX_EASED_FADE_REACH
import com.nxredux.mobile.ui.games.SWITCHER_CARD_CORNER_DP
import com.nxredux.mobile.ui.games.SwitcherCardPicture
import com.nxredux.mobile.ui.games.SwitcherInfoRow
import com.nxredux.mobile.ui.games.homeCoverTrim
import com.nxredux.mobile.ui.games.nxTopBandFade
import com.nxredux.mobile.ui.games.switcherCardRect
import com.nxredux.mobile.ui.layouts.BoxCover
import com.nxredux.mobile.ui.layouts.LocalLauncherChrome
import com.nxredux.mobile.ui.pad.LocalPortrait
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.theme.nxSelectionName
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.compose.AsyncImagePainter

/** How far a horizontal swipe travels before it moves to the next or previous game. */
private val SWIPE_THRESHOLD = 24.dp

/** The full-screen layout's picture: the resume frame, else the scraped screenshot unless it failed to load; null: the box chain. */
internal fun switcherCardPicture(resumeFrame: String?, screenshot: String?, failed: Set<String>): String? =
    resumeFrame ?: screenshot?.takeIf { it !in failed }

/** The switcher's hints: B Back, and with a game Y Remove (touch: a trash icon) and A Resume (Start for one with no state to resume). */
internal fun switcherHints(entry: SwitcherEntry?): List<Hint> =
    if (entry == null) listOf(Hint(NxButton.B, "Back"))
    else listOf(
        Hint(NxButton.B, "Back"), Hint(NxButton.Y, "Remove", HintTouch.Icon(Res.drawable.nav_icon_delete)),
        Hint(NxButton.A, if (entry.resume.canResume) "Resume" else "Start"),
    )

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
 * recent games ([GameSwitcherListScreen]), else Full screen. [info]: the selected game's (kept to its Info group);
 * [headerInfo]: its line under the List's title ([gameListHeaderFor]). [dual]: the menu is on the second display.
 * [backdropArt]: Layouts → Art type, the kind Full screen's box shows first ([boxShown]).
 */
@Composable
fun GameSwitcherScreen(
    screen: Screen.Switcher, onButton: (NxButton) -> Unit, modifier: Modifier = Modifier, info: () -> List<InfoLine> = { emptyList() },
    headerInfo: () -> List<InfoLine> = { emptyList() }, onSelect: (Int) -> Unit = {}, onOpen: (Int) -> Unit = {},
    backdropArt: BackdropArt = BackdropArt.BOX3D, dual: Boolean = false,
) {
    if (screen.list && screen.entries.isNotEmpty()) GameSwitcherListScreen(screen, onButton, onSelect, onOpen, modifier, info, headerInfo, dual)
    else GameSwitcherFullScreen(screen, onButton, modifier, info(), backdropArt)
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

/** [url] fitted in [modifier]'s box; a failed load reports it to [onFailed]. */
@Composable
private fun FitPicture(url: String, modifier: Modifier, onFailed: (String) -> Unit) = AsyncImage(
    model = url, contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier,
    onState = { if (it is AsyncImagePainter.State.Error) onFailed(url) },
)

/**
 * [frame] as the switcher's card, on the pixels its game shrank its copy to: the same [switcherCardRect] of the same area,
 * this box being the content area the menu reports ([AppState.onContentArea]). Already decoded, so the first frame has it.
 */
@Composable
private fun LiveCard(frame: ImageBitmap) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val area = PxRect(0f, 0f, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
    val rect = switcherCardRect(area, frame.width.toFloat() / frame.height, LocalDensity.current.density)
    SwitcherCardPicture(remember(frame) { BitmapPainter(frame) }, rect, SWITCHER_CARD_CORNER_DP.dp, Modifier.fillMaxSize())
}

@Composable
private fun RemoveDialog(entry: SwitcherEntry, onButton: (NxButton) -> Unit) = NxDialog(
    "Remove", "Remove \"${entry.game.shownName}\" from recents?",
    onConfirm = { onButton(NxButton.A) }, confirmLabel = "Remove", onCancel = { onButton(NxButton.B) },
)

/**
 * nx-redux's Game Switcher: one recent game at a time — its resume screenshot (or box art) filling the
 * screen, the title on top (the system and n / N under it), the game's info at the start of the hints' row where it
 * fits there whole ([SwitcherInfoRow]), and B Back · Y Remove · A Resume. LEFT/RIGHT moves at once; a horizontal swipe
 * carries the picture with the finger (resisted past the first and last game), and past [SWIPE_THRESHOLD] or on a
 * fling moves too, the game arriving in a short slide from the side the finger was heading for.
 * Y asks for confirmation first ([Screen.Switcher.confirmRemove]). The info line follows its Info group
 * (the caller's [info]), and with Button hints hidden (where they can be) it has the bar's whole row, over its scrim.
 * The game the switcher was opened from is a card instead ([LiveCard]), where that game left its own picture.
 */
@Composable
private fun GameSwitcherFullScreen(screen: Screen.Switcher, onButton: (NxButton) -> Unit, modifier: Modifier, info: List<InfoLine>, backdropArt: BackdropArt) {
    val colors = LocalNxColors.current
    val hintsShown = !LocalLauncherChrome.current.emptyBarRoom
    val font = LocalNxFont.current
    val entry = screen.entries.getOrNull(screen.index)
    val inset = nxPageInset()
    // The picture's shift under a swipe, px: the finger's while it drags, then a settle to rest.
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    // Read at the finger's release, which can come many moves after the gesture's handler was built.
    val at by rememberUpdatedState(screen.index)
    val count by rememberUpdatedState(screen.entries.size)
    val asking by rememberUpdatedState(screen.confirmRemove)
    val press by rememberUpdatedState(onButton)
    Box(
        modifier.fillMaxSize().background(Color.Black)
            .pointerInput(screen.entries.size) {
                // No game to move to while Remove asks: LEFT and RIGHT do nothing then.
                detectStepSwipe(offset, scope, SWIPE_THRESHOLD, hasPrevious = { !asking && at > 0 }, hasNext = { !asking && at < count - 1 }) { step ->
                    press(if (step > 0) NxButton.RIGHT else NxButton.LEFT)
                }
            },
    ) {
        if (entry == null) {
            // Its ways out are the empty page's own, so no bar is drawn under it. They stand for the bar's hints, so
            // Button hints hidden hides them and their room, as on every empty page that follows the setting (B still
            // goes back on a pad).
            CompositionLocalProvider(LocalNxHintBarHidden provides !hintsShown) {
                NxEmptyState("No recents", "Play a game to see it here", switcherHints(null), onButton)
            }
        } else {
            // Tapping the preview resumes; the hint bar drawn on top swallows its own taps (see below).
            Box(Modifier.fillMaxSize().pointerInput(entry) { detectTapGestures { onButton(NxButton.A) } })
            // The resume preview, else the scraped screenshot or the wide art in its place ([switcherCardPicture],
            // [shotArt]); else the box chain by Art type then 3D → 2D → portrait → wheel ([boxShown]): the 3D box,
            // portrait art or a wheel Fit, a 2D front in the case; else an Android game's screenshot Fit; else "No preview".
            var failed by remember(entry) { mutableStateOf(emptySet<String>()) }
            val g = entry.game
            val preview = switcherCardPicture(entry.resume.previewPath, g.shotArt.url, failed)
            val box = boxShown(backdropArt, g.boxartRef?.value, g.box2dRef?.value, g.wheelRef?.value, failed, g.portraitRef?.value)
            val androidShot = g.androidShot?.takeIf { it !in failed }
            // The running game's own frame. Kept once shown: going back to the game takes [Screen.Switcher.live] away while this
            // screen is still up, and another picture would load in the card's place before the game covers it.
            val liveFrame = screen.live?.takeIf { it.gamePath == g.path }?.frame
            val keptFrame = remember(entry) { arrayOfNulls<ImageBitmap>(1) }
            if (liveFrame != null) keptFrame[0] = liveFrame
            val frame = keptFrame[0]
            // The picture alone follows the finger: the title above and the bar below stay put.
            Box(Modifier.fillMaxSize().graphicsLayer { translationX = offset.value }) {
                when {
                    frame != null -> LiveCard(frame)
                    preview != null -> KeepUntilLoaded(preview) { shown, done ->
                        AsyncImage(
                            model = shown, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(),
                            onState = {
                                if (it is AsyncImagePainter.State.Success || it is AsyncImagePainter.State.Error) done()
                                if (it is AsyncImagePainter.State.Error && shown != entry.resume.previewPath) failed = failed + shown
                            },
                        )
                    }
                    box is BoxShown.Art3d -> FitPicture(box.url, Modifier.fillMaxSize()) { failed = failed + it }
                    box is BoxShown.Cover -> BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        BoxCover(box.url, maxWidth.value, maxHeight.value * 0.8f, null) { failed = failed + box.url }
                    }
                    box is BoxShown.Wheel -> FitPicture(box.url, Modifier.fillMaxSize(0.6f).align(Alignment.Center)) { failed = failed + it }
                    androidShot != null -> FitPicture(androidShot, Modifier.fillMaxSize()) { failed = failed + it }
                    else -> Text("No preview", color = colors.hint, fontFamily = font, fontSize = NxTextSizes.artPlaceholder, modifier = Modifier.align(Alignment.Center))
                }
            }
            // The title, and under it the game's system and its place among the recents, on a full-width fade mirroring the
            // bottom row's: the switcher bar's alpha at the top edge, easing to clear [NX_EASED_FADE_REACH] below the
            // subtitle, still dark across the two lines.
            Column(
                Modifier.align(Alignment.TopStart).fillMaxWidth()
                    .nxTopBandFade(colors.background)
                    // On touch with the trash icon, the name stops short of its target.
                    .padding(start = inset.start, end = inset.end + if (touchOnly() && switcherHints(entry).touchIcons(onButton).isNotEmpty()) MENU_TAB_ROW_HEIGHT else 0.dp, top = 10.dp, bottom = NX_EASED_FADE_REACH),
            ) {
                Text(
                    text = entry.game.shownName,
                    color = colors.accent, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = nxSelectionName(),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Start,
                )
                Text(
                    text = switcherSubtitle(entry.system.displayName, screen.index, screen.entries.size),
                    color = colors.hint, fontFamily = font, fontSize = NxTextSizes.selectionFacts(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            // Touch only, Remove is a trash icon at the top right, level with the game's name.
            if (touchOnly()) NxTopIcons(
                switcherHints(entry).touchIcons(onButton),
                Modifier.align(Alignment.TopEnd).padding(end = inset.end - TOP_ICON_INSET),
            )
        }
        // The info and the hints at the bottom, darker than the menus' bar under an eased fade that stays dark across the
        // text: a light screenshot would wash the info line out.
        if (entry != null) Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()) {
            val hints = switcherHints(entry)
            // Consume taps on the bar itself so a miss between hints never falls through to the preview's resume.
            val swallow = Modifier.swallowTaps()
            // Hidden: the bar is laid out unseen, so an info line that fits keeps its room and its scrim.
            SwitcherInfoRow(info, swallow, hintsSeen = hintsShown) {
                val seen = if (hintsShown) Modifier else Modifier.alpha(0f)   // role: laid out unseen, the shown bar's room exactly
                // The row lays the scrim, under the info too.
                NxHintBar(hints, seen, onHint = onButton.takeIf { hintsShown }, scrim = Color.Transparent)
            }
        }
        if (screen.confirmRemove && entry != null) RemoveDialog(entry, onButton)
    }
}

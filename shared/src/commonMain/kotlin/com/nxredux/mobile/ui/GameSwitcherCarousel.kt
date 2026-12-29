package com.nxredux.mobile.ui

import com.nxredux.mobile.library.path
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.settings.BackdropArt
import com.nxredux.mobile.ui.components.KeepUntilLoaded
import com.nxredux.mobile.ui.components.LocalNxHintBarHidden
import com.nxredux.mobile.ui.components.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.components.NxEmptyState
import com.nxredux.mobile.ui.components.NxHintBar
import com.nxredux.mobile.ui.components.NxTopIcons
import com.nxredux.mobile.ui.components.TOP_ICON_INSET
import com.nxredux.mobile.ui.components.detectStepSwipe
import com.nxredux.mobile.ui.components.nxEdgeFades
import com.nxredux.mobile.ui.components.nxPageInset
import com.nxredux.mobile.ui.components.touchIcons
import com.nxredux.mobile.ui.components.touchOnly
import com.nxredux.mobile.ui.games.SWITCHER_ART_ASPECT
import com.nxredux.mobile.ui.games.SWITCHER_CARD_CORNER_DP
import com.nxredux.mobile.ui.games.SWITCHER_CARD_ROWS_DP
import com.nxredux.mobile.ui.games.SWITCHER_CARD_SIDE_DP
import com.nxredux.mobile.ui.games.SWITCHER_CARD_TOP_DP
import com.nxredux.mobile.ui.games.SWITCHER_INFO_GAP
import com.nxredux.mobile.ui.games.SwitcherCardPicture
import com.nxredux.mobile.ui.games.SwitcherInfoRow
import com.nxredux.mobile.ui.games.SwitcherRow
import com.nxredux.mobile.ui.games.homeCoverTrim
import com.nxredux.mobile.ui.games.switcherAspects
import com.nxredux.mobile.ui.games.switcherCardState
import com.nxredux.mobile.ui.layouts.BoxCover
import com.nxredux.mobile.ui.layouts.LocalLauncherChrome
import com.nxredux.mobile.ui.layouts.loadedAspect
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxMotion
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.theme.nxSelectionName
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Precision
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import coil3.size.Size as CoilSize

/** How far a horizontal swipe travels before it moves to the next or previous game. */
private val SWIPE_THRESHOLD = 24.dp

/** Between a card's name and its console. */
private val NAME_GAP = 10.dp

/** Between art and the edges of the card it sits in. */
private val ART_PAD = 12.dp

/** What a card shows. */
private sealed interface CardFace {
    /** The running game's own frame, already decoded. */
    class Live(val frame: ImageBitmap) : CardFace
    /** A picture the card takes its shape from. */
    class Shot(val url: String) : CardFace
    /** Box art or a wheel, whole inside a [SWITCHER_ART_ASPECT] card. */
    class Art(val box: BoxShown) : CardFace
    data object None : CardFace
}

/**
 * [entry]'s card: the running game's [frame]; else the resume frame or the scraped screenshot ([switcherCardPicture]);
 * else the box chain by Art type ([boxShown]); else an Android game's screenshot. [failed]: urls that did not load.
 */
private fun cardFace(entry: SwitcherEntry, frame: ImageBitmap?, failed: Set<String>, prefer: BackdropArt): CardFace {
    if (frame != null) return CardFace.Live(frame)
    val g = entry.game
    switcherCardPicture(entry.resume.previewPath, g.shotArt.url, failed)?.let { return CardFace.Shot(it) }
    val box = boxShown(prefer, g.boxartRef?.value, g.box2dRef?.value, g.wheelRef?.value, failed, g.portraitRef?.value)
    if (box != BoxShown.Placeholder) return CardFace.Art(box)
    return g.androidShot?.takeIf { it !in failed }?.let { CardFace.Shot(it) } ?: CardFace.None
}

/** Where the row is: [at] the card in focus, sliding from one to the next, and [drag] the finger's shift on top, px. */
private class RowSlide(index: Int) {
    val at = Animatable(index.toFloat())
    val drag = Animatable(0f)
    /** Swipes that asked for a step: the row goes back where the step was not taken. */
    var steps by mutableIntStateOf(0)
}

/**
 * The Game Switcher's Full screen: the recent games as cards in one row, each its picture's shape and held to the top
 * ([switcherCardRect][com.nxredux.mobile.ui.games.switcherCardRect]), the selected one in the middle and its neighbours
 * showing at its sides, fading out at the screen's edges. Under it the game's name, console and place with its state at
 * the end ([switcherCardState]), then its info and the hints ([SwitcherInfoRow]). LEFT / RIGHT slide the row by a card;
 * a swipe carries it with the finger (resisted past its ends). A tap on the selected card is A, on another a step towards
 * it. Y asks for confirmation first ([Screen.Switcher.confirmRemove]). [info] follows its Info group (the caller's), and
 * with Button hints hidden (where they can be) it has the bar's whole row.
 *
 * Opened from a running game, that game's card is there from the first frame, on the pixels the game shrank its own
 * picture to; the rest fades in round it.
 */
@Composable
internal fun GameSwitcherFullScreen(
    screen: Screen.Switcher, onButton: (NxButton) -> Unit, now: Long, modifier: Modifier, info: List<InfoLine>, backdropArt: BackdropArt,
) = Box(modifier.fillMaxSize().background(Color.Black)) {
    val hintsShown = !LocalLauncherChrome.current.emptyBarRoom
    val entry = screen.entries.getOrNull(screen.index)
    if (entry == null) {
        // Its ways out are the empty page's own, so no bar is drawn under it. They stand for the bar's hints, so
        // Button hints hidden hides them and their room, as on every empty page that follows the setting (B still
        // goes back on a pad).
        CompositionLocalProvider(LocalNxHintBarHidden provides !hintsShown) {
            NxEmptyState("No recents", "Play a game to see it here", switcherHints(null), onButton)
        }
        return@Box
    }
    // Going back to the game, or on to another, changes nothing here before that game covers the menu.
    val game = screen.live ?: screen.held
    val live = game?.gamePath == entry.game.path
    val hints = switcherHints(entry, live, gameBehind = game != null)
    val arriving = remember(game) { Animatable(if (game == null) 1f else 0f) }
    LaunchedEffect(arriving) { arriving.animateTo(1f, NxMotion.fade()) }

    val paths = screen.entries.map { it.game.path }
    // Other cards or another game's request: the row is on its card at once, with no slide.
    val slide = remember(paths, game) { RowSlide(screen.index) }
    LaunchedEffect(slide, screen.index, slide.steps) {
        if (slide.at.value != screen.index.toFloat()) slide.at.animateTo(screen.index.toFloat(), NxMotion.glide())
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        // This box is the content area the menu reports ([AppState.onContentArea]), which the game takes its card from.
        val area = PxRect(0f, 0f, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val loaded = remember { mutableStateMapOf<String, Float>() }   // each game's last picture's shape
        var failed by remember { mutableStateOf(emptySet<String>()) }
        val faces = screen.entries.map { e -> cardFace(e, game?.takeIf { it.gamePath == e.game.path }?.frame, failed, backdropArt) }
        val aspects = switcherAspects(faces.mapIndexed { i, face ->
            when (face) {
                is CardFace.Live -> face.frame.width.toFloat() / face.frame.height
                is CardFace.Shot -> loaded[paths[i]]
                else -> SWITCHER_ART_ASPECT
            }
        })
        val row = remember(area, aspects, density.density) { SwitcherRow(area, aspects, density.density) }

        CardRow(screen, row, slide, onButton) { i, placed ->
            val face = faces[i]
            val isGame = paths[i] == game?.gamePath
            // The game's picture may be read from its file later on: its card keeps the frame's shape until then.
            if (face is CardFace.Live) LaunchedEffect(face.frame) { loaded[paths[i]] = aspects[i] }
            SwitcherCard(
                face, screen.entries[i].resume.previewPath, row.cards[i], area,
                placed.graphicsLayer { alpha = if (isGame) 1f else arriving.value },
                onShape = { loaded[paths[i]] = it }, onFailed = { failed = failed + it },
            )
        }
        NameRow(
            entry, screen.index, screen.entries.size, switcherCardState(live, entry.resume.savedAt, now),
            Modifier.offset { IntOffset(0, row.nameTop(slide.at.value).roundToInt()) }.graphicsLayer { alpha = arriving.value },
        )
        // Touch only, Remove is a trash icon at the top right.
        if (touchOnly()) NxTopIcons(hints.touchIcons(onButton), Modifier.align(Alignment.TopEnd).padding(end = nxPageInset().end - TOP_ICON_INSET), scrim = true)
        Box(Modifier.align(Alignment.BottomStart).graphicsLayer { alpha = arriving.value }) {
            // Hidden: the bar is laid out unseen, so an info line that fits keeps its room.
            SwitcherInfoRow(info, hintsSeen = hintsShown) {
                val seen = if (hintsShown) Modifier else Modifier.alpha(0f)   // role: laid out unseen, the shown bar's room exactly
                NxHintBar(hints, seen, onHint = onButton.takeIf { hintsShown }, scrim = Color.Transparent)
            }
        }
    }
    if (screen.confirmRemove) RemoveDialog(entry, onButton)
}

/** The cards of [row] near the one in focus, each drawn by [card] with the modifier that places it, with the swipe, the taps and the edge fades. */
@Composable
private fun CardRow(screen: Screen.Switcher, row: SwitcherRow, slide: RowSlide, onButton: (NxButton) -> Unit, card: @Composable (Int, Modifier) -> Unit) {
    val scope = rememberCoroutineScope()
    // Read at the finger's release, which can come many moves after the gesture's handler was built.
    val shown by rememberUpdatedState(screen)
    val cards by rememberUpdatedState(row)
    val press by rememberUpdatedState(onButton)
    val frame = screenFrame()
    val inset = with(LocalDensity.current) { frame.toPx() }
    val startRoom = { row.startRoom(slide.at.value, slide.drag.value, inset) }
    val endRoom = { row.endRoom(slide.at.value, slide.drag.value, inset) }
    val near by remember(row, slide) { derivedStateOf(structuralEqualityPolicy()) { row.near(slide.at.value, slide.drag.value) } }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(slide) {
                detectStepSwipe(
                    slide.drag, scope, SWIPE_THRESHOLD,
                    // No game to move to while Remove asks: LEFT and RIGHT do nothing then.
                    hasPrevious = { !shown.confirmRemove && shown.index > 0 }, hasNext = { !shown.confirmRemove && shown.index < shown.entries.lastIndex },
                    arrive = { step -> slide.drag.value + cards.centre((shown.index + step).toFloat()) - cards.centre(slide.at.value) },
                ) { step ->
                    // With the drag moved by as much, so nothing on screen jumps.
                    scope.launch(start = CoroutineStart.UNDISPATCHED) { slide.at.snapTo((shown.index + step).toFloat()) }
                    press(if (step > 0) NxButton.RIGHT else NxButton.LEFT)
                    slide.steps++
                }
            }
            .pointerInput(slide) {
                detectTapGestures { p ->
                    val tapped = cards.cardAt(p.x, p.y, slide.at.value, slide.drag.value) ?: return@detectTapGestures
                    press(if (tapped < shown.index) NxButton.LEFT else if (tapped > shown.index) NxButton.RIGHT else NxButton.A)
                }
            }
            .nxEdgeFades(
                vertical = false, start = { startRoom() > inset }, end = { endRoom() > inset }, inset = frame,
                room = { first -> if (first) startRoom() else endRoom() },
            ),
    ) {
        for (i in near) key(screen.entries[i].game.path) {
            card(i, Modifier.fillMaxSize().graphicsLayer { translationX = row.shift(i, slide.at.value) + slide.drag.value })
        }
    }
}

/**
 * One card: [face] in [rect] (px in [area]), on a plain ground where the picture is not there yet or does not fill it.
 * [resumeFrame]: a copy of the whole game view, so it is trimmed of its letterbox first ([homeCoverTrim]).
 */
@Composable
private fun SwitcherCard(
    face: CardFace, resumeFrame: String?, rect: PxRect, area: PxRect, modifier: Modifier, onShape: (Float) -> Unit, onFailed: (String) -> Unit,
) = Box(modifier) {
    val corner = SWITCHER_CARD_CORNER_DP.dp
    val colors = LocalNxColors.current
    if (face !is CardFace.Live) SwitcherCardPicture(remember(colors) { ColorPainter(colors.pictureGround) }, rect, corner, Modifier.fillMaxSize())
    when (face) {
        is CardFace.Live -> SwitcherCardPicture(remember(face.frame) { BitmapPainter(face.frame) }, rect, corner, Modifier.fillMaxSize())
        is CardFace.Shot -> KeepUntilLoaded(face.url) { shown, done ->
            val context = LocalPlatformContext.current
            val density = LocalDensity.current.density
            // Decoded for the largest card of this area, whatever the picture's shape turns out to be.
            val request = remember(shown, context, area, density) {
                val width = (area.width - 2 * SWITCHER_CARD_SIDE_DP * density).roundToInt().coerceAtLeast(1)
                val height = (area.height - (SWITCHER_CARD_TOP_DP + SWITCHER_CARD_ROWS_DP) * density).roundToInt().coerceAtLeast(1)
                ImageRequest.Builder(context).data(shown).size(CoilSize(width, height)).precision(Precision.INEXACT)
                    .apply { if (shown == resumeFrame) transformations(homeCoverTrim()) }.build()
            }
            val painter = rememberAsyncImagePainter(
                model = request,
                onState = {
                    it.loadedAspect()?.let(onShape)
                    if (it is AsyncImagePainter.State.Success || it is AsyncImagePainter.State.Error) done()
                    if (it is AsyncImagePainter.State.Error && shown != resumeFrame) onFailed(shown)
                },
            )
            SwitcherCardPicture(painter, rect, corner, Modifier.fillMaxSize())
        }
        is CardFace.Art -> CardInside(rect) {
            when (val box = face.box) {
                is BoxShown.Cover -> BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    BoxCover(box.url, maxWidth.value, maxHeight.value, null) { onFailed(box.url) }
                }
                is BoxShown.Wheel -> FitPicture(box.url, Modifier.fillMaxSize(0.6f), onFailed)
                is BoxShown.Art3d -> FitPicture(box.url, Modifier.fillMaxSize(), onFailed)
                is BoxShown.Mix -> FitPicture(box.url, Modifier.fillMaxSize(), onFailed)
                BoxShown.Placeholder -> Unit
            }
        }
        CardFace.None -> CardInside(rect) {
            Text("No preview", color = colors.hint, fontFamily = LocalNxFont.current, fontSize = NxTextSizes.artPlaceholder)
        }
    }
}

/** [content] centred in the card at [rect] (px), clear of its edges. */
@Composable
private fun CardInside(rect: PxRect, content: @Composable () -> Unit) {
    val size = with(LocalDensity.current) { rect.width.coerceAtLeast(0f).toDp() to rect.height.coerceAtLeast(0f).toDp() }
    Box(
        Modifier.absoluteOffset { IntOffset(rect.x.roundToInt(), rect.y.roundToInt()) }.size(size.first, size.second).padding(ART_PAD),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** [url] fitted in [modifier]'s box; a failed load reports it to [onFailed]. */
@Composable
private fun FitPicture(url: String, modifier: Modifier, onFailed: (String) -> Unit) = AsyncImage(
    model = url, contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier,
    onState = { if (it is AsyncImagePainter.State.Error) onFailed(url) },
)

/**
 * The selected game's name with its console and place after it ([switcherSubtitle]) and its [state] at the row's end.
 * Where they do not all fit whole the console goes by its short tag, then the name is cut short.
 */
@Composable
private fun NameRow(entry: SwitcherEntry, index: Int, count: Int, state: String?, modifier: Modifier) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val inset = nxPageInset()
    val base = LocalTextStyle.current
    val nameStyle = base.merge(TextStyle(color = colors.accent, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = nxSelectionName()))
    val factStyle = base.merge(TextStyle(color = colors.hint, fontFamily = font, fontSize = NxTextSizes.selectionFacts()))
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(
        modifier.fillMaxWidth().heightIn(min = SWITCHER_CARD_ROWS_DP.dp - MENU_TAB_ROW_HEIGHT).padding(start = inset.start, end = inset.end),
        contentAlignment = Alignment.CenterStart,
    ) {
        val name = entry.game.shownName
        val whole = switcherSubtitle(entry.system.displayName, index, count)
        fun width(text: String, style: TextStyle) = measurer.measure(text, style, maxLines = 1).size.width
        val gaps = with(LocalDensity.current) { NAME_GAP.roundToPx() + if (state != null) SWITCHER_INFO_GAP.roundToPx() else 0 }
        val fits = width(name, nameStyle) + width(whole, factStyle) + (state?.let { width(it, factStyle) } ?: 0) + gaps <= constraints.maxWidth
        Row(Modifier.fillMaxWidth()) {
            Row(Modifier.weight(1f).alignByBaseline()) {
                Text(name, Modifier.weight(1f, fill = false).alignByBaseline(), style = nameStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (fits) whole else switcherSubtitle(entry.system.tag, index, count), Modifier.padding(start = NAME_GAP).alignByBaseline(),
                    style = factStyle, maxLines = 1, softWrap = false,
                )
            }
            if (state != null) Text(state, Modifier.padding(start = SWITCHER_INFO_GAP).alignByBaseline(), style = factStyle, maxLines = 1, softWrap = false)
        }
    }
}

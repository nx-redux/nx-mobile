package com.nxredux.mobile.ui

import com.nxredux.mobile.library.path
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.settings.BackdropArt
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.ui.components.KeepUntilLoaded
import com.nxredux.mobile.ui.components.LocalNxHintBarHidden
import com.nxredux.mobile.ui.components.NxEmptyState
import com.nxredux.mobile.ui.components.NxHintBar
import com.nxredux.mobile.ui.components.NxTopIcons
import com.nxredux.mobile.ui.components.TOP_ICON_INSET
import com.nxredux.mobile.ui.components.detectStepSwipe
import com.nxredux.mobile.ui.components.nxEdgeFades
import com.nxredux.mobile.ui.components.nxPageInset
import com.nxredux.mobile.ui.components.touchIcons
import com.nxredux.mobile.ui.components.touchOnly
import com.nxredux.mobile.ui.games.SWITCHER_CARD_CORNER_DP
import com.nxredux.mobile.ui.games.SwitcherCardPicture
import com.nxredux.mobile.ui.games.SwitcherRow
import com.nxredux.mobile.ui.games.SwitcherStateRow
import com.nxredux.mobile.ui.games.homeCoverTrim
import com.nxredux.mobile.ui.games.switcherCardState
import com.nxredux.mobile.ui.games.switcherGrownBox
import com.nxredux.mobile.ui.layouts.BoxCover
import com.nxredux.mobile.ui.layouts.LocalLauncherChrome
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxMotion
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.theme.nxSelectionName
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Precision
import coil3.size.Scale
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.roundToInt
import coil3.size.Size as CoilSize

/** How far a horizontal swipe travels before it moves to the next or previous game. */
private val SWIPE_THRESHOLD = 24.dp

/** Between a card's name and its console. */
private val NAME_GAP = 10.dp

/** Between art and the edges of the card it sits in. */
private val ART_PAD = 12.dp

/**
 * The row on its way to the card in focus, with no bounce: as a swipe's release settles ([detectStepSwipe]), so a press and a
 * swipe move it alike. A spring, as it carries on at the speed the row already has when the next press comes.
 * The threshold is in cards: under a pixel of the widest.
 */
private val ROW_SPRING = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.0005f)

/** What a card shows. */
private sealed interface CardFace {
    /** The running game's own frame, already decoded. */
    class Live(val frame: ImageBitmap) : CardFace
    /** A picture of the game's screen, filling the card as the live frame does. */
    class Shot(val url: String) : CardFace
    /** Box art or a wheel, whole inside the card, on its ground. */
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
internal class RowSlide(index: Int) {
    val at = Animatable(index.toFloat())
    val drag = Animatable(0f)
    /** Swipes that asked for a step: the row goes back where the step was not taken. */
    var steps by mutableIntStateOf(0)

    /** What [drag] is with the row on card [to] and nothing on screen moved, for cards [step] px apart. */
    fun dragOn(to: Int, step: Float): Float = drag.value + (to - at.value) * step

    /** Keeps the row moving to the card [index] says. */
    suspend fun follow(index: () -> Int): Unit = coroutineScope {
        snapshotFlow { index() to steps }.collect { (to, _) ->
            // Overtaken by the next move, never cancelled before it: that one takes over the speed, which a cancelled one loses.
            if (at.targetValue != to.toFloat()) launch(start = CoroutineStart.UNDISPATCHED) { at.animateTo(to.toFloat(), ROW_SPRING) }
        }
    }
}

/** The switcher's area in its window, in the pixels a game's picture has its place in ([switcherGrownBox]). */
private data class AreaInWindow(val area: PxRect, val windowW: Int, val windowH: Int)

/** The card in focus on its way to where its game's picture will be: [share] of it, and [box] for a card and its picture's shape. Both read as it draws. */
private class CardGrow(val share: () -> Float, val box: (PxRect, aspect: Float) -> PxRect)

/**
 * The Game Switcher: the recent games as 4:3 cards in a row, in the middle of the room over the rows
 * ([switcherCardSlot][com.nxredux.mobile.ui.games.switcherCardSlot]), each filled by its game's picture, the selected
 * one in focus and its neighbours, a little smaller, showing at its sides, fading out at the screen's edges. At the
 * screen's foot the game's name, console and place, and right under them its state ([switcherCardState]) beside the
 * hints ([SwitcherStateRow]). LEFT / RIGHT slide the row by a card; a swipe carries it with the finger (resisted past its
 * ends). A tap on the selected card is A, on another a step towards it. Y asks for confirmation first
 * ([Screen.Switcher.confirmRemove]).
 *
 * Opened from a running game, that game's card is there from the first frame, on the pixels the game shrank its own
 * picture to; the rest fades in round it. The way back, or to another game, is the reverse ([Screen.Switcher.grown]): the
 * card grows to where that game's picture will be, uncut and square at the end, as all else fades; then [onGrown], and
 * it stays so until the game covers the menu. [backdropArt]: Layouts → Art type, the kind a card's box shows first
 * ([boxShown]). [now]: the clock the save times are told by.
 */
@Composable
internal fun GameSwitcherCarousel(
    screen: Screen.Switcher, onButton: (NxButton) -> Unit, busy: () -> Boolean, onGrown: () -> Unit, now: Long, backdropArt: BackdropArt,
) = Box(Modifier.fillMaxSize().background(Color.Black)) {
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
    // A launch takes the live game away: its card stays as it was until the game covers the menu.
    val game = screen.live ?: screen.held
    val live = game?.gamePath == entry.game.path
    val hints = switcherHints(entry, live, gameBehind = game != null)
    val arriving = remember(game) { Animatable(if (game == null) 1f else 0f) }
    LaunchedEffect(arriving) { arriving.animateTo(1f, NxMotion.fade()) }

    // After a launch the row is back at once (a new one, at rest); a refused one's card shrinks back.
    val grow = remember(screen.launched) { Animatable(if (screen.grown) 1f else 0f) }
    val grown by rememberUpdatedState(onGrown)
    LaunchedEffect(grow, screen.grown) {
        grow.animateTo(if (screen.grown) 1f else 0f, NxMotion.settle())
        if (screen.grown) grown()
    }
    val rest = { 1f - grow.value }   // how much of what is round the growing card is still there

    val paths = screen.entries.map { it.game.path }
    // Other cards or another game's request: the row is on its card at once, with no slide.
    val slide = remember(paths, game) { RowSlide(screen.index) }
    val index by rememberUpdatedState(screen.index)
    LaunchedEffect(slide) { slide.follow { index } }

    var place by remember { mutableStateOf<AreaInWindow?>(null) }
    BoxWithConstraints(
        Modifier.fillMaxSize().onGloballyPositioned {
            val at = it.positionInWindow()
            val window = it.findRootCoordinates().size
            place = AreaInWindow(PxRect(at.x, at.y, it.size.width.toFloat(), it.size.height.toFloat()), window.width, window.height)
        },
    ) {
        val density = LocalDensity.current.density
        // This box is the content area the menu reports ([AppState.onContentArea]), which the game takes its card from.
        val area = PxRect(0f, 0f, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        var failed by remember { mutableStateOf(emptySet<String>()) }
        val faces = screen.entries.map { e -> cardFace(e, game?.takeIf { it.gamePath == e.game.path }?.frame, failed, backdropArt) }
        val row = remember(area, faces.size, density) { SwitcherRow(area, faces.size, density) }

        val picturePlace = (if (live) game.place else null) ?: entry.resume.place
        val toGame = CardGrow({ grow.value }) { box, aspect ->
            val here = place ?: AreaInWindow(area, 0, 0)
            switcherGrownBox(box, here.area, here.windowW, here.windowH, picturePlace, aspect, grow.value)
        }

        CardRow(screen, row, slide, rest, onButton, busy) { i, at ->
            val isGame = paths[i] == game?.gamePath
            val focused = i == screen.index
            SwitcherCard(
                faces[i], screen.entries[i].resume, row, i, at, toGame.takeIf { focused },
                Modifier.fillMaxSize().zIndex(if (focused) 1f else 0f)
                    .graphicsLayer { alpha = (if (isGame) 1f else arriving.value) * (if (focused) 1f else rest()) },
                onFailed = { failed = failed + it },
            )
        }
        // Touch only, Remove is a trash icon at the top right.
        if (touchOnly()) NxTopIcons(
            hints.touchIcons(onButton), Modifier.align(Alignment.TopEnd).padding(end = nxPageInset().end - TOP_ICON_INSET).graphicsLayer { alpha = rest() }, scrim = true,
        )
        Column(Modifier.align(Alignment.BottomStart).graphicsLayer { alpha = arriving.value * rest() }) {
            // Other cards cut, as the row does.
            key(slide) {
                NameRow(entry, screen.index, screen.entries.size)
                val state = switcherCardState(live, entry.resume.savedAt, now)
                // Equal hints stay as they are; for others the whole row fades, each with the state that fitted beside it.
                Crossfade(hints, animationSpec = NxMotion.fade(), label = "hints") { shown ->
                    val own = remember { arrayOf(state) }
                    if (shown == hints) own[0] = state
                    SwitcherStateRow(own[0], hintsSeen = hintsShown) {
                        // Hidden: the bar is laid out unseen, so the row keeps its room.
                        val seen = if (hintsShown) Modifier else Modifier.alpha(0f)   // role: laid out unseen, the shown bar's room exactly
                        NxHintBar(shown, seen, onHint = onButton.takeIf { hintsShown }, scrim = Color.Transparent)
                    }
                }
            }
        }
    }
    if (screen.confirmRemove) RemoveDialog(entry, onButton)
}

/**
 * The cards of [row] near the one in focus, each drawn by [card] for where the row is (read as it draws), with the swipe,
 * the taps and the edge fades, which are there as far as [rest] says: none over a grown card.
 */
@Composable
private fun CardRow(screen: Screen.Switcher, row: SwitcherRow, slide: RowSlide, rest: () -> Float, onButton: (NxButton) -> Unit, busy: () -> Boolean, card: @Composable (Int, at: () -> Float) -> Unit) {
    val scope = rememberCoroutineScope()
    // Read at the finger's release, which can come many moves after the gesture's handler was built.
    val shown by rememberUpdatedState(screen)
    val cards by rememberUpdatedState(row)
    val press by rememberUpdatedState(onButton)
    val frame = screenFrame()
    val inset = with(LocalDensity.current) { frame.toPx() }
    val at = { row.position(slide.at.value, slide.drag.value) }
    val startRoom = { row.startRoom(at(), inset) * rest() }
    val endRoom = { row.endRoom(at(), inset) * rest() }
    val near by remember(row, slide) { derivedStateOf(structuralEqualityPolicy()) { row.near(row.position(slide.at.value, slide.drag.value)) } }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(slide) {
                detectStepSwipe(
                    slide.drag, scope, SWIPE_THRESHOLD,
                    // No game to move to while Remove asks, a card has grown or a game is on its way: LEFT and RIGHT do nothing then.
                    hasPrevious = { !shown.confirmRemove && !shown.grown && !busy() && shown.index > 0 },
                    hasNext = { !shown.confirmRemove && !shown.grown && !busy() && shown.index < shown.entries.lastIndex },
                    arrive = { step -> slide.dragOn(shown.index + step, cards.step) },
                ) { step ->
                    // With the drag moved by as much, so nothing on screen jumps.
                    scope.launch(start = CoroutineStart.UNDISPATCHED) { slide.at.snapTo((shown.index + step).toFloat()) }
                    press(if (step > 0) NxButton.RIGHT else NxButton.LEFT)
                    slide.steps++
                }
            }
            .pointerInput(slide) {
                detectTapGestures { p ->
                    val tapped = cards.cardAt(p.x, p.y, cards.position(slide.at.value, slide.drag.value)) ?: return@detectTapGestures
                    press(if (tapped < shown.index) NxButton.LEFT else if (tapped > shown.index) NxButton.RIGHT else NxButton.A)
                }
            }
            .nxEdgeFades(
                vertical = false, start = { startRoom() > inset }, end = { endRoom() > inset }, inset = frame,
                room = { first -> if (first) startRoom() else endRoom() },
            ),
    ) {
        // B can pick the running game's card from far along the row: it is there from the start of its grow.
        for (i in if (screen.index in near) near else near + screen.index) key(screen.entries[i].game.path) {
            card(i, at)
        }
    }
}

/**
 * Card [i] of [row] with the row at [at]: [face], on a plain ground where the picture is not there yet or is art.
 * [resume]'s frame may be a copy of the whole game view, so it is trimmed of its letterbox first ([homeCoverTrim]); one
 * with a place is the picture alone, and shown whole there. [grow]: the card is the one in focus, which may be growing.
 */
@Composable
private fun SwitcherCard(
    face: CardFace, resume: ResumeInfo, row: SwitcherRow, i: Int, at: () -> Float, grow: CardGrow?, modifier: Modifier, onFailed: (String) -> Unit,
) = Box(modifier) {
    val resumeFrame = resume.previewPath
    val whole = resume.place != null
    val corner = { SWITCHER_CARD_CORNER_DP.dp * (1f - (grow?.share?.invoke() ?: 0f)) }
    val slot = row.slot
    var shotAspect by remember { mutableFloatStateOf(Float.NaN) }   // until it has loaded
    val box = {
        val card = row.box(i, at())
        grow?.box(card, if (face is CardFace.Live) face.frame.width.toFloat() / face.frame.height else shotAspect) ?: card
    }
    val colors = LocalNxColors.current
    if (face !is CardFace.Live) SwitcherCardPicture(remember(colors) { ColorPainter(colors.pictureGround) }, box, corner, Modifier.fillMaxSize())
    when (face) {
        is CardFace.Live -> SwitcherCardPicture(remember(face.frame) { BitmapPainter(face.frame) }, box, corner, Modifier.fillMaxSize())
        is CardFace.Shot -> KeepUntilLoaded(face.url) { shown, done ->
            val context = LocalPlatformContext.current
            // Decoded to cover the card; a resume frame whole, as the picture inside its letterbox may be much smaller.
            val request = remember(shown, context, slot, whole) {
                val request = ImageRequest.Builder(context).data(shown).precision(Precision.INEXACT)
                if (shown == resumeFrame) request.size(CoilSize.ORIGINAL).apply { if (!whole) transformations(homeCoverTrim()) }.build()
                else request.size(ceil(slot.width).toInt().coerceAtLeast(1), ceil(slot.height).toInt().coerceAtLeast(1)).scale(Scale.FILL).build()
            }
            val painter = rememberAsyncImagePainter(
                model = request,
                onState = {
                    if (it is AsyncImagePainter.State.Success) it.painter.intrinsicSize.let { size -> if (size.isSpecified) shotAspect = size.width / size.height }
                    if (it is AsyncImagePainter.State.Success || it is AsyncImagePainter.State.Error) done()
                    if (it is AsyncImagePainter.State.Error && shown != resumeFrame) onFailed(shown)
                },
            )
            SwitcherCardPicture(painter, box, corner, Modifier.fillMaxSize())
        }
        is CardFace.Art -> CardInside(row, i, at) {
            when (val art = face.box) {
                is BoxShown.Cover -> BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    BoxCover(art.url, maxWidth.value, maxHeight.value, null) { onFailed(art.url) }
                }
                is BoxShown.Wheel -> FitPicture(art.url, Modifier.fillMaxSize(0.6f), onFailed)
                is BoxShown.Art3d -> FitPicture(art.url, Modifier.fillMaxSize(), onFailed)
                is BoxShown.Mix -> FitPicture(art.url, Modifier.fillMaxSize(), onFailed)
                BoxShown.Placeholder -> Unit
            }
        }
        CardFace.None -> CardInside(row, i, at) {
            Text("No preview", color = colors.hint, fontFamily = LocalNxFont.current, fontSize = NxTextSizes.artPlaceholder)
        }
    }
}

/** [content] centred in card [i] of [row], clear of its edges: laid out in the card in focus, and moved and scaled to its own place. */
@Composable
private fun CardInside(row: SwitcherRow, i: Int, at: () -> Float, content: @Composable () -> Unit) {
    val slot = row.slot
    val size = with(LocalDensity.current) { slot.width.toDp() to slot.height.toDp() }
    Box(
        Modifier.absoluteOffset { IntOffset(slot.x.roundToInt(), slot.y.roundToInt()) }.size(size.first, size.second).graphicsLayer {
            val box = row.box(i, at())
            translationX = box.x + box.width / 2f - (slot.x + slot.width / 2f)
            scaleX = row.scale(i, at())
            scaleY = scaleX
        }.padding(ART_PAD),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** [url] fitted in [modifier]'s box; a failed load reports it to [onFailed]. */
@Composable
private fun FitPicture(url: String, modifier: Modifier, onFailed: (String) -> Unit) = AsyncImage(
    model = url, contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier,
    onState = { if (it is AsyncImagePainter.State.Error) onFailed(url) },
)

/** What [NameRow] says: the [name], then the console and place, [whole] or by the console's [short] tag. */
private data class NameLine(val name: String, val whole: String, val short: String)

/**
 * The selected game's name with its console and place after it ([switcherSubtitle]), fading over to the next one's. Where
 * they do not all fit whole the console goes by its short tag, then the name is cut short.
 */
@Composable
private fun NameRow(entry: SwitcherEntry, index: Int, count: Int) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val inset = nxPageInset()
    val base = LocalTextStyle.current
    val nameStyle = base.merge(TextStyle(color = colors.accent, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = nxSelectionName()))
    val factStyle = base.merge(TextStyle(color = colors.hint, fontFamily = font, fontSize = NxTextSizes.selectionFacts()))
    val measurer = rememberTextMeasurer()
    val line = NameLine(entry.game.shownName, switcherSubtitle(entry.system.displayName, index, count), switcherSubtitle(entry.system.tag, index, count))
    Crossfade(line, animationSpec = NxMotion.fade(), label = "name") { shown ->
        BoxWithConstraints(Modifier.fillMaxWidth().padding(start = inset.start, end = inset.end)) {
            fun width(text: String, style: TextStyle) = measurer.measure(text, style, maxLines = 1).size.width
            val fits = width(shown.name, nameStyle) + with(LocalDensity.current) { NAME_GAP.roundToPx() } + width(shown.whole, factStyle) <= constraints.maxWidth
            Row(Modifier.fillMaxWidth()) {
                Text(shown.name, Modifier.weight(1f, fill = false).alignByBaseline(), style = nameStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (fits) shown.whole else shown.short, Modifier.padding(start = NAME_GAP).alignByBaseline(),
                    style = factStyle, maxLines = 1, softWrap = false,
                )
            }
        }
    }
}

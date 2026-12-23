package com.nxredux.mobile.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.nx_mark
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxMenuEasing
import com.nxredux.mobile.ui.theme.NxMotion
import com.nxredux.mobile.ui.theme.NxTextSizes
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.graphics.Color

private const val EMPTY_STAGGER_MS = 40
private val EMPTY_RISE = 6.dp

/** Part [index] of an empty state as it arrives: fading in and rising into place, each part a beat after the last ([progress] runs 0 to 1 over the whole entrance). */
private fun Modifier.emptyPart(index: Int, parts: Int, progress: Animatable<Float, *>): Modifier = graphicsLayer {
    val total = NxMotion.TRAVEL + EMPTY_STAGGER_MS * (parts - 1)
    val t = ((progress.value * total - EMPTY_STAGGER_MS * index) / NxMotion.TRAVEL).coerceIn(0f, 1f)
    val eased = NxMenuEasing.transform(t)
    alpha = eased
    translationY = (1f - eased) * EMPTY_RISE.toPx()
}

/** An empty page's side room. */
internal val NX_EMPTY_SIDE = 32.dp

/** Between an empty page's description and its ways out. */
internal val NX_EMPTY_ACTIONS_GAP = 24.dp

/**
 * A centred empty state for a whole page with nothing in it (mark, title, explanation, ways out), like the handheld's
 * UI_renderEmptyState. Never with a spinner: a page still loading is a wait, not an empty one.
 */
@Composable
fun NxEmptyState(
    title: String,
    description: String,
    hints: List<Hint>,
    onHint: (NxButton) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    // One clock for the four parts, linear: each part eases over its own stretch of it.
    val enter = remember { Animatable(0f) }
    LaunchedEffect(enter) { enter.animateTo(1f, tween(NxMotion.TRAVEL + EMPTY_STAGGER_MS * 3, easing = LinearEasing)) }
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(horizontal = NX_EMPTY_SIDE), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(Res.drawable.nx_mark), contentDescription = null, modifier = Modifier.size(64.dp).emptyPart(0, 4, enter), colorFilter = ColorFilter.tint(colors.main))
            Spacer(Modifier.height(16.dp))
            Text(
                title,
                color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold,
                fontSize = NxTextSizes.emptyTitle(nxListLabelSize()), textAlign = TextAlign.Center,
                modifier = Modifier.emptyPart(1, 4, enter),
            )
            Spacer(Modifier.height(12.dp))
            NxEmptyDescription(description, Modifier.emptyPart(2, 4, enter))
            Spacer(Modifier.height(NX_EMPTY_ACTIONS_GAP))
            Box(Modifier.emptyPart(3, 4, enter)) { NxEmptyActions(hints, onHint) }
        }
    }
}

/** An empty page's explanation ([NxTextSizes.emptyBody]), centred in the hint grey: how to get what is missing. */
@Composable
internal fun NxEmptyDescription(text: String, modifier: Modifier = Modifier) {
    val size = NxTextSizes.emptyBody(nxListLabelSize())
    Text(
        text, modifier, color = LocalNxColors.current.hint, fontFamily = LocalNxFont.current, fontSize = size,
        textAlign = TextAlign.Center, lineHeight = NxTextSizes.line(size),
    )
}

/**
 * An empty state's ways out ([hints]), centred as wide as they are: touch only has no hint bar, so they are buttons
 * ([emptyStateButtons]); else the hint bar's pills on [scrim].
 */
@Composable
internal fun NxEmptyActions(hints: List<Hint>, onHint: (NxButton) -> Unit, scrim: Color = LocalNxColors.current.scrimHints) {
    if (touchOnly()) NxTouchButtons(emptyStateButtons(hints), onHint)
    // NxHintBar fills its width after our modifier; IntrinsicSize.Max pins that width to the pills themselves.
    else CompositionLocalProvider(LocalNxHintBarAlignEnd provides false, LocalNxHintBarHeight provides null, LocalNxHintBarReach provides 0.dp) {
        NxHintBar(hints, Modifier.width(IntrinsicSize.Max), onHint = onHint, scrim = scrim)
    }
}

/** Where a [CentredNote] sits, which alone gives its text role. */
internal enum class NxNotePlace {
    /** On a page ([NxTextSizes.emptyNote]). */
    PAGE,
    /** Inside a modal, a sheet or a slide panel ([NxTextSizes.emptyNotePanel]). */
    PANEL,
    /** Inside the in-game menu, on that menu's own scale ([NxTextSizes.menuInfo] and its line). */
    IN_GAME_MENU,
}

/** A [CentredNote]'s text size at [place]. */
internal fun nxNoteSize(place: NxNotePlace): TextUnit = when (place) {
    NxNotePlace.PAGE -> NxTextSizes.emptyNote(nxListLabelSize())
    NxNotePlace.PANEL -> NxTextSizes.emptyNotePanel
    NxNotePlace.IN_GAME_MENU -> NxTextSizes.menuInfo
}

/** A [CentredNote]'s line height at [place]: the in-game menu keeps its own line, every other place the shared one. */
internal fun nxNoteLine(place: NxNotePlace): TextUnit =
    if (place == NxNotePlace.IN_GAME_MENU) NxTextSizes.menuInfoLine else NxTextSizes.line(nxNoteSize(place))

/**
 * The one line in place of content, centred in [modifier]'s box in the hint grey: what a page, a tab or a panel says
 * where its rows would be. [wait]: the content is still coming, so the spinner sits over the line; a line saying
 * there is nothing never has it. [place] gives the size.
 */
@Composable
internal fun CentredNote(text: String, modifier: Modifier = Modifier, place: NxNotePlace = NxNotePlace.PAGE, wait: Boolean = false) {
    val size = nxNoteSize(place)
    val line = nxNoteLine(place)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (wait) NxSpinnerAbove(size)
        Text(text, color = LocalNxColors.current.hint, fontFamily = LocalNxFont.current, fontSize = size, lineHeight = line, textAlign = TextAlign.Center)
    }
}

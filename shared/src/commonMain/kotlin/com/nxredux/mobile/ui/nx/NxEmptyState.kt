package com.nxredux.mobile.ui.nx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.graphics.Color

private const val EMPTY_ENTER_MS = 220
private const val EMPTY_STAGGER_MS = 40
private val EMPTY_RISE = 6.dp

/** Part [index] of an empty state as it arrives: fading in and rising into place, each part a beat after the last ([progress] runs 0 to 1 over the whole entrance). */
private fun Modifier.emptyPart(index: Int, parts: Int, progress: Animatable<Float, *>): Modifier = graphicsLayer {
    val total = EMPTY_ENTER_MS + EMPTY_STAGGER_MS * (parts - 1)
    val t = ((progress.value * total - EMPTY_STAGGER_MS * index) / EMPTY_ENTER_MS).coerceIn(0f, 1f)
    val eased = NxMenuEasing.transform(t)
    alpha = eased
    translationY = (1f - eased) * EMPTY_RISE.toPx()
}

/** A centred empty state (mark, title, explanation, pills), like the handheld's UI_renderEmptyState. */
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
    LaunchedEffect(enter) { enter.animateTo(1f, tween(EMPTY_ENTER_MS + EMPTY_STAGGER_MS * 3, easing = LinearEasing)) }
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // Sized like a detail page: the headline and its secondary text, from the list label of this space.
        val label = nxListLabelSize()
        val body = NxTextSizes.secondary(label)
        Column(Modifier.padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(Res.drawable.nx_mark), contentDescription = null, modifier = Modifier.size(64.dp).emptyPart(0, 4, enter), colorFilter = ColorFilter.tint(colors.main))
            Spacer(Modifier.height(16.dp))
            Text(
                title,
                color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold,
                fontSize = NxTextSizes.headline(label), textAlign = TextAlign.Center,
                modifier = Modifier.emptyPart(1, 4, enter),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                description,
                color = colors.hint, fontFamily = font, fontSize = body,
                textAlign = TextAlign.Center, lineHeight = body * 1.35f,
                modifier = Modifier.emptyPart(2, 4, enter),
            )
            Spacer(Modifier.height(24.dp))
            Box(Modifier.emptyPart(3, 4, enter)) { NxEmptyActions(hints, onHint) }
        }
    }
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

/** A short note centred in [modifier]'s box, in the hint ink: what an empty page or tab says in place of its rows. */
@Composable
internal fun CentredNote(text: String, modifier: Modifier, fontSize: TextUnit, fontWeight: FontWeight? = null, lineHeight: TextUnit = TextUnit.Unspecified) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(text, color = LocalNxColors.current.hint, fontFamily = LocalNxFont.current, fontWeight = fontWeight, fontSize = fontSize, lineHeight = lineHeight, textAlign = TextAlign.Center)
    }
}

package com.nxredux.mobile.ui.nx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/** The bar's glide to each reported value. */
internal const val NX_PROGRESS_GLIDE_MS = 200

/** The bar's thickness. */
private val NX_PROGRESS_BAR = 6.dp

/** The room under a status line of [status] that holds the bar, or the spinner in its place: the gap, then the bar. */
internal fun nxProgressSlot(status: TextUnit): Dp = status.value.dp + NX_PROGRESS_BAR

/**
 * Where the spinner's top sits in that slot ([nxProgressSlot]): centred on the bar's line, so the two mark one place.
 * It may reach past the slot's foot; the slot alone is laid out, so the status line stays where the bar has it.
 */
internal fun nxProgressSpinnerTop(status: TextUnit, density: Density): Dp =
    nxProgressSlot(status) - NX_PROGRESS_BAR / 2 - nxSpinnerDiameter(status, density) / 2

/**
 * A title, one status line, a bar and an optional detail line (the current item), over the hint bar: the shape of a
 * long-running tool page. [fraction] null: a step with no measure (searching, signing in, checking), so the spinner
 * takes the bar's place under the status line. The one place the spinner sits under its words: the bar and the
 * spinner are one wait shown two ways, so they share a slot and the status line never moves as a job's steps swap them.
 */
@Composable
fun NxProgressBody(title: String, line: String, fraction: Float?, hints: List<Hint>, modifier: Modifier = Modifier, detail: String? = null, onHint: ((NxButton) -> Unit)? = null) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val label = nxListLabelSize()   // sizes follow the list row labels, as on NxDetailListBody
        val status = NxTextSizes.secondary(label)
        Column(Modifier.fillMaxSize()) {
            NxPageTitle(title, bottom = 8.dp)
            Spacer(Modifier.weight(1f))
            NxHintBar(hints, onHint = onHint)
        }
        // Centred on the whole page, not the space between the title and the hint bar, so it sits the same with or
        // without a hint bar (touch only has none). The title and the bar are drawn around it.
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
            // The secondary size: a status line, not a page headline; the detail line is the caption, one step below it.
            // The gaps follow the status size (1.0 x above the bar, 0.75 x above the detail line).
            Text(line, color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = status, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 20.dp))
            Box(Modifier.fillMaxWidth().height(nxProgressSlot(status))) {
                if (fraction != null) {
                    // Starts on the value it opens with, then eases to each report: a slow job reads as moving, not stuck then lurching.
                    val shown = remember { Animatable(fraction.coerceIn(0f, 1f)) }
                    LaunchedEffect(fraction) { shown.animateTo(fraction.coerceIn(0f, 1f), tween(NX_PROGRESS_GLIDE_MS, easing = LinearEasing)) }
                    val fill = colors.listText
                    Box(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth(0.7f).height(NX_PROGRESS_BAR).background(colors.hint.copy(alpha = 0.35f), RoundedCornerShape(3.dp))   // role: a progress bar's track
                            .drawBehind { drawRoundRect(fill, size = Size(size.width * shown.value, size.height), cornerRadius = CornerRadius(3.dp.toPx())) },
                    )
                } else {
                    // Unbounded: at a large font size the spinner is taller than the slot and must stay round.
                    NxSpinner(
                        status,
                        Modifier.align(Alignment.TopCenter).offset(y = nxProgressSpinnerTop(status, LocalDensity.current))
                            .wrapContentHeight(Alignment.Top, unbounded = true),
                    )
                }
            }
            if (detail != null) {
                Spacer(Modifier.height((status.value * 0.75f).dp))
                Text(detail, color = colors.hint, fontFamily = font, fontSize = NxTextSizes.caption(label), textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 20.dp))
            }
        }
    }
}

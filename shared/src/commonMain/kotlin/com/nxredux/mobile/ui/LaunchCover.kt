package com.nxredux.mobile.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.NX_FONT_LINE
import com.nxredux.mobile.ui.nx.NxTextSizes
import com.nxredux.mobile.ui.nx.nxListLabelSize
import com.nxredux.mobile.ui.nx.swallowTaps

/** The cover's name gives way to its wheel logo over this long ([LaunchCoverLayer]). */
private const val WHEEL_FADE_MS = 150

/**
 * The cover over the menu while a phone shortcut's game starts ([AppState.launchCover]): the shortcut's [name], or its
 * [wheel] logo when it has one; [launched] once the runner has the game, so the cover stays until it is back and gone;
 * [returned] once that game is back, where the cover only hides the menu on the way to the phone's home.
 */
data class LaunchCover(val name: String, val wheel: String?, val launched: Boolean = false, val returned: Boolean = false)

/**
 * Black over the whole window with the game's wheel (its name while the wheel loads, fading into it, or without one)
 * and a spinner under it; black alone once the game is back ([LaunchCover.returned]): nothing is starting then. It
 * takes every tap: the menu under it is not shown, so nothing there may open.
 */
@Composable
fun LaunchCoverLayer(cover: LaunchCover) {
    val colors = LocalNxColors.current
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color.Black).swallowTaps(),
        contentAlignment = Alignment.Center,
    ) {
        if (cover.returned) return@BoxWithConstraints
        val label = nxListLabelSize()
        val roomH = maxHeight * 0.3f
        val wheelRoom = Modifier.sizeIn(maxWidth = maxWidth * 0.6f, maxHeight = roomH)
        val nameSize = NxTextSizes.selectionNameLarge(short = smallScreen())
        // Whole lines only: a long name ends in an ellipsis rather than a line cut through by the room's edge.
        val nameLines = with(LocalDensity.current) { (roomH / (nameSize.toDp() * NX_FONT_LINE)).toInt().coerceAtLeast(1) }
        var wheelShown by remember(cover.wheel) { mutableStateOf(false) }
        // 0: the name; 1: the wheel. Read where each is drawn, so the fade recomposes nothing.
        val wheelIn = remember(cover.wheel) { Animatable(0f) }
        LaunchedEffect(wheelIn, wheelShown) {
            if (wheelShown) wheelIn.animateTo(1f, tween(WHEEL_FADE_MS, easing = LinearEasing)) else wheelIn.snapTo(0f)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(wheelRoom, contentAlignment = Alignment.Center) {
                cover.wheel?.let { url ->
                    AsyncImage(
                        model = url, contentDescription = cover.name, contentScale = ContentScale.Fit,
                        onState = { wheelShown = it is AsyncImagePainter.State.Success },
                        modifier = Modifier.graphicsLayer { alpha = wheelIn.value },
                    )
                }
                // Kept under the wheel at no opacity: taking it away would resize the box and move the spinner again.
                Text(
                    cover.name, color = colors.accent, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold,
                    fontSize = nameSize, textAlign = TextAlign.Center, maxLines = nameLines, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 24.dp).graphicsLayer { alpha = 1f - wheelIn.value }
                        .then(if (wheelShown) Modifier.clearAndSetSemantics { } else Modifier),
                )
            }
            Spacer(Modifier.height((label.value * 1.2f).dp))
            CircularProgressIndicator(
                Modifier.size((label.value * 1.2f).dp), color = colors.hint, trackColor = Color.Transparent,
                strokeWidth = (label.value * 0.14f).dp,
            )
        }
    }
}

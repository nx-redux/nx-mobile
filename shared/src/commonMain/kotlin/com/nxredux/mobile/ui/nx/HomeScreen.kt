package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nxredux.mobile.ui.abstractAccentArtUrl
import org.jetbrains.compose.resources.painterResource

private const val NOTHING_PLAYED = "Nothing played yet"
internal const val PICK_A_GAME = "Pick a game"
/**
 * Whether the Grid Home lays out as the portrait type: a portrait screen, or a pad skin's near-square glass (the folded
 * Fold upright), too narrow for the pinned games beside Continue: Continue across the page, the pins under it.
 */
@Composable
internal fun homeGridPortrait(): Boolean {
    if (LocalPortrait.current) return true
    if (!LocalInSkin.current) return false
    val glass = splitWindow()
    return glass.width.value < glass.height.value * GRID_SKIN_SIDEWAYS_ASPECT
}

/**
 * Home's [HomeFrame] for this box (null before it has a size): its size, the portrait type, the app area's aspect
 * (landscape only: the window inside the safe insets, not the body, decides the wide rule), the text scale (the system
 * font scale). No tab row stands at its top: the tabs are at the bottom.
 */
@Composable
internal fun BoxWithConstraintsScope.homeFrameHere(squareIsPortrait: Boolean = false): HomeFrame? {
    val w = maxWidth.value
    val h = maxHeight.value
    if (w <= 0f || h <= 0f) return null
    val portrait = if (squareIsPortrait) homeGridPortrait() else LocalPortrait.current
    val window = LocalWindowSize.current
    val menuRatio = if (!portrait && window.height.value > 0f) window.width.value / window.height.value else null
    val fontScale = LocalDensity.current.fontScale
    val inset = nxPageInset()
    // No tab row at the body's top (the tabs are at the bottom): its room is the stats header's.
    return HomeFrame(w, h, portrait, menuRatio, fontScale, titleHidden = true, stripScale = nxTextScale(), insetStart = inset.start.value, insetEnd = inset.end.value, inSkin = LocalInSkin.current)
}

/**
 * A main menu Grid's title in its header ([homeStatsHeader]'s places, the strip's type): the selected console's or
 * collection's [name] on the first line, its game [count] on the second as Home's "5 achievements" (the number bright,
 * the word grey), or the [label] standing in its place, grey; the count's line empty while unknown.
 */
@Composable
internal fun GridTitleLines(name: String, count: Int?, label: String?, gutter: Float, top: Float, width: Float, lh: Float, pitch: Float) {
    val colors = LocalNxColors.current
    val line = Modifier.fillMaxWidth().height(lh.dp)
    Box(Modifier.offset(gutter.dp, top.dp).width(width.coerceAtLeast(0f).dp)) {
        Row(line, Arrangement.Start, Alignment.CenterVertically) { StripText(name, colors.listText) }
        if (label != null) Row(line.offset(y = pitch.dp), Arrangement.Start, Alignment.CenterVertically) { StripText(label, colors.hint) }
        else if (count != null) Row(line.offset(y = pitch.dp), Arrangement.Start, Alignment.CenterVertically) {
            StripText("$count", colors.listText); StripText(gamesWord(count), colors.hint)
        }
    }
}

/**
 * A Home card's badge, top-left ("Continue", and a shelf game's reason, New or Not started; as the handheld's `drawContinueBadge`):
 * a solid round pill ([homeBadgeFill]), the word in the ink at 12 sp on a 16 sp line ([pinned]: never font-scaled),
 * padded 3 x 9 dp, its corner [inset] dp in from the card's. Not [lit] (an unselected Grid Home tile): its word dimmed
 * with its tile, the pill still solid so the art never shows through it.
 */
@Composable
internal fun HomeBadge(text: String, portrait: Boolean, modifier: Modifier = Modifier, lit: Boolean = true) {
    val inset = if (portrait) 8.dp else 10.dp   // three quarters of Continue's caption inset (10.2 / 13.6 dp)
    val litness = nxLitness(lit)   // Grid Home: an unselected tile's badge dims with it ([nxDimBadge])
    val colors = LocalNxColors.current
    val fill = homeBadgeFill(colors.background)
    Box(
        modifier.padding(start = inset, top = inset).background(fill, RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        val pin = LocalDensity.current.fontScale   // pinned: the sizes divided by the font scale draw at 12 and 16
        Box(Modifier.graphicsLayer { alpha = nxDimBadge(litness()) }) { HomeText(text, colors.listText, 12f / pin, 16f / pin, maxLines = 1) }
    }
}

/**
 * A Home badge's pill: the handheld's translucent black ([HOME_BADGE_ALPHA]) laid on [ground], opaque, so over a picture
 * it looks as it does on the plain ground and its word reads whatever the art.
 */
internal fun homeBadgeFill(ground: Color): Color = Color.Black.copy(alpha = HOME_BADGE_ALPHA).compositeOver(ground)   // role: a Home badge's pill, the handheld's black

/** Grid Home's hero name over the tiles' names, sp. */
internal const val HOME_HERO_NAME_PLUS = 4f

/** A [HomeBadge]'s black, as the handheld's (158 of 255). */
private const val HOME_BADGE_ALPHA = 0.62f

/** A Home card's frame: rounded as the tiles, on the background, with the subtle edge that keeps its shape off a dark picture. */
private fun Modifier.homeCardFrame(colors: NxColors): Modifier {
    val shape = RoundedCornerShape(NX_TILE_CORNER.dp)
    return clip(shape).background(colors.background).border(NX_DRAIN_EDGE, colors.inkEdge, shape)
}

/**
 * A fresh install's only card: an abstract picture in the accent's palette ([abstractAccentArtUrl]; Crop, through the one
 * image loader), the NX mark in front of it (centred, the drawn mark 60% of the card's [cardH], [HOME_MARK_ALPHA] of the
 * ink), then "Pick a game" over grey "Nothing played yet" with a soft shadow so they read on any palette. As Continue,
 * no ring: selected, the picture in colour; not, grey ([nxDrain]).
 */
@Composable
internal fun PickCard(lit: Boolean, portrait: Boolean, cardH: Float, modifier: Modifier) {
    val colors = LocalNxColors.current
    val url = remember(colors.accent) { abstractAccentArtUrl(colors.accent.toArgb() and 0xFFFFFF) }
    val litness = nxLitness(lit)
    Box(modifier) {
        Box(Modifier.fillMaxSize().homeCardFrame(colors), contentAlignment = Alignment.Center) {
            InView { AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().nxDrain(litness)) }
            Image(
                painterResource(homePickMark), contentDescription = null, contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(colors.listText.copy(alpha = HOME_MARK_ALPHA)),   // role: the Pick card's watermark mark
                // Wider than a narrow card is fine: the mark itself is 41% of the box, and the card clips the rest.
                modifier = Modifier.requiredSize(homeMarkBox(cardH).dp),
            )
            PickText(portrait)
        }
    }
}

@Composable
private fun PickText(portrait: Boolean) {
    val colors = LocalNxColors.current
    val shadow = Shadow(Color.Black.copy(alpha = PICK_TEXT_SHADOW_ALPHA), Offset(0f, 1f), 8f)   // role: a text shadow
    Column(
        Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HomeText(PICK_A_GAME, colors.listText, if (portrait) 20f else 24f, if (portrait) 24f else 29f, maxLines = 1, align = TextAlign.Center, shadow = shadow)
        HomeText(NOTHING_PLAYED, colors.hint, if (portrait) 12f else 14f, if (portrait) 16f else 18f, maxLines = 1, align = TextAlign.Center, shadow = shadow)
    }
}

/** The Pick card text's shadow: black at this alpha, 1 px down, 8 px blur; soft, just enough to lift it off a light palette. */
private const val PICK_TEXT_SHADOW_ALPHA = 0.6f

@Composable
private fun HomeText(
    text: String, color: Color, sizeSp: Float, lineSp: Float, maxLines: Int,
    modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start, balanced: Boolean = false, shadow: Shadow? = null,
) = HomeText(AnnotatedString(text), color, sizeSp, lineSp, maxLines, modifier, align, balanced, shadow = shadow)

/** Home's text: [sizeSp] on [lineSp] line boxes; text past [maxLines] ellipsizes. */
@Composable
private fun HomeText(
    text: AnnotatedString, color: Color, sizeSp: Float, lineSp: Float, maxLines: Int,
    modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start, balanced: Boolean = false,
    inlineContent: Map<String, InlineTextContent> = emptyMap(), shadow: Shadow? = null,
) {
    Text(
        text, modifier, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis, inlineContent = inlineContent,
        style = TextStyle(
            fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = sizeSp.sp, lineHeight = lineSp.sp,
            textAlign = align, lineBreak = if (balanced) LineBreak.Heading else LineBreak.Unspecified, shadow = shadow,
        ),
    )
}

@Composable
private fun StripText(text: String, color: Color, modifier: Modifier = Modifier) =
    nxTextScale().let { k -> HomeText(text, color, HOME_STRIP_TYPE.sp * k, HOME_STRIP_TYPE.lineH, maxLines = 1, modifier = modifier) }   // Appearance → Text size

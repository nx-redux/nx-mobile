package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.menu_icon_achievements
import com.nxredux.mobile.shared.res.menu_icon_lock
import com.nxredux.mobile.shared.res.nav_icon_info
import com.nxredux.mobile.shared.res.nav_icon_layout
import com.nxredux.mobile.shared.res.nav_icon_recent
import com.nxredux.mobile.shared.res.nav_icon_search
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/** The device has a touchscreen ([rememberHasTouchscreen]); App provides it. A game list's title icons follow it. */
val LocalHasTouchscreen = compositionLocalOf { false }

/** Each icon's tap target: the tab row's height, so the whole row height takes the tap. */
private val TOP_ICON_TARGET = MENU_TAB_ROW_HEIGHT

/** The drawn icon inside its target. */
private val TOP_ICON_SIZE = 22.dp

/** The Layout icon's width over the art icons' side. */
private const val LAYOUT_ICON_WIDEN = 1.3f

/** How far the drawn icon sits inside its target's edge: the gutter takes this back so the icon ends on it. */
internal val TOP_ICON_INSET = (TOP_ICON_TARGET - TOP_ICON_SIZE) / 2

/**
 * One icon at a title's right: [art], [description] (also its accessibility label), [lit] (a toggle that is on);
 * [glyph] drawn in [art]'s place (the Layout icon showing the layout in use).
 */
data class TopIconAction(val art: DrawableResource, val description: String, val lit: Boolean = false, val glyph: LayoutGlyphSpec? = null, val onClick: () -> Unit)

/**
 * The page's icons (Recent, Search and the like, [HintTouch.Icon]) at the top right: the main menu's icon row or a
 * game list's title. In the unselected tab words' [NxColors.inkDim]; a lit one in the full ink.
 */
@Composable
fun NxTopIcons(actions: List<TopIconAction>, modifier: Modifier = Modifier, scrim: Boolean = false) {
    if (actions.isEmpty()) return
    val ground = LocalNxColors.current.background
    Row(
        modifier.then(if (scrim) Modifier.topIconsScrim(ground) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) { actions.forEach { TopIcon(it) } }
}

/**
 * [scrim]: rows that scroll on up under the icons (an untitled List's or Minimal's) would cross them, so the icons sit on
 * the ground colour, solid behind them and fading out on every side but the right, which runs past the screen's edge:
 * in from their left over [TOP_ICONS_SCRIM_FADE] and down over [TOP_ICONS_SCRIM_FADE_DOWN], so a passing name dims
 * rather than stops and no edge shows.
 */
private fun Modifier.topIconsScrim(ground: Color): Modifier = drawBehind {
    val fade = TOP_ICONS_SCRIM_FADE.toPx()
    val left = -fade
    val right = size.width + TOP_ICONS_SCRIM_END.toPx()
    val top = -TOP_ICONS_SCRIM_UP.toPx()
    val bottom = size.height + TOP_ICONS_SCRIM_FADE_DOWN.toPx()
    val solid = ground.copy(alpha = TOP_ICONS_SCRIM_ALPHA)   // role: the top icons' scrim over names passing under them
    val box = Size(right - left, bottom - top)
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(left, top, right, bottom), Paint())
        drawRect(Brush.horizontalGradient(0f to Color.Transparent, fade / box.width to solid, 1f to solid, startX = left, endX = right), Offset(left, top), box)
        // The bottom edge fades out: kept whole down to the icons' row's end, clear at [bottom].
        drawRect(
            Brush.verticalGradient(0f to Color.Black, (size.height - top) / box.height to Color.Black, 1f to Color.Transparent, startY = top, endY = bottom),
            Offset(left, top), box, blendMode = BlendMode.DstIn,
        )
        canvas.restore()
    }
}

private val TOP_ICONS_SCRIM_FADE = 32.dp
/** How far the scrim reaches past the icons' row: to the screen's right edge, over its top, and its fade under it. */
private val TOP_ICONS_SCRIM_END = 64.dp
private val TOP_ICONS_SCRIM_UP = 16.dp
private val TOP_ICONS_SCRIM_FADE_DOWN = 24.dp
private const val TOP_ICONS_SCRIM_ALPHA = 0.85f

@Composable
private fun TopIcon(action: TopIconAction) {
    Box(Modifier.size(TOP_ICON_TARGET).clip(CircleShape).nxPress(action.onClick), contentAlignment = Alignment.Center) {
        val ink = LocalNxColors.current.let { if (action.lit) it.main else it.inkDim }
        if (action.glyph != null) {
            // wider than the art icons: the glyph is a landscape drawing, and at their square size it reads too small
            LayoutGlyph(action.glyph, ink, Modifier.size(TOP_ICON_SIZE * LAYOUT_ICON_WIDEN, TOP_ICON_SIZE).semantics { contentDescription = action.description })
        } else {
            Image(
                painterResource(action.art), contentDescription = action.description,
                modifier = Modifier.size(TOP_ICON_SIZE),
                colorFilter = ColorFilter.tint(ink),
            )
        }
    }
}

/**
 * The launcher's Recent, Search (only with games to search, [canSearch]) and optional Layout ([onLayout], lit while its
 * dropdown is open, [layoutOpen], drawn as [layoutGlyph] when given) icons; none without [onHint]. [recent] false: no Recent icon (inside Recent, the
 * switcher). They are always icons, never hints in a bar. [onKidsLock]: Kids Mode's lock last, the parent's way in
 * while games are open (the main menu's pages only).
 */
fun launcherTopActions(
    onHint: ((NxButton) -> Unit)?,
    canSearch: Boolean,
    recent: Boolean = true,
    onKidsLock: (() -> Unit)? = null,
    onLayout: (() -> Unit)? = null,
    layoutOpen: Boolean = false,
    layoutGlyph: LayoutGlyphSpec? = null,
    layoutOnly: Boolean = false,   // a small screen: no Recent or Search (the pad's SELECT and START), the title gets the width
    onPanel: (() -> Unit)? = null,
    panelOpen: Boolean = false,
    panelLabel: String = "Details",
    panelDual: Boolean = false,
    toggles: LayoutToggles = LayoutToggles.ALL,
): List<TopIconAction> {
    val hint = onHint ?: return emptyList()
    return buildList {
        if (recent && toggles.recentIcon && !layoutOnly) add(TopIconAction(Res.drawable.nav_icon_recent, "Recent") { hint(NxButton.SELECT) })
        if (canSearch && toggles.searchIcon && !layoutOnly) add(TopIconAction(Res.drawable.nav_icon_search, "Search") { hint(NxButton.START) })
        onLayout?.let { add(TopIconAction(Res.drawable.nav_icon_layout, "Layout", lit = layoutOpen, glyph = layoutGlyph, onClick = it)) }
        onPanel?.let {
            val art = if (panelDual) Res.drawable.menu_icon_achievements else Res.drawable.nav_icon_info
            add(TopIconAction(art, panelLabel, lit = panelOpen, onClick = it))
        }
        onKidsLock?.let { add(TopIconAction(Res.drawable.menu_icon_lock, "Parent", onClick = it)) }
    }
}


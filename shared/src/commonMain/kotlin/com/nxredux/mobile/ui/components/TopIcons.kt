package com.nxredux.mobile.ui.components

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
import com.nxredux.mobile.ui.layouts.LayoutGlyph
import com.nxredux.mobile.ui.layouts.LayoutGlyphSpec
import com.nxredux.mobile.ui.layouts.LayoutToggles
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.theme.LocalNxColors
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

val LocalHasTouchscreen = compositionLocalOf { false }

private val TOP_ICON_TARGET = MENU_TAB_ROW_HEIGHT
private val TOP_ICON_SIZE = 22.dp
private const val LAYOUT_ICON_WIDEN = 1.3f

/** Inset between the tap target edge and drawn icon so the icon aligns flush with the page gutter. */
internal val TOP_ICON_INSET = (TOP_ICON_TARGET - TOP_ICON_SIZE) / 2

data class TopIconAction(val art: DrawableResource, val description: String, val lit: Boolean = false, val glyph: LayoutGlyphSpec? = null, val onClick: () -> Unit)

@Composable
fun NxTopIcons(actions: List<TopIconAction>, modifier: Modifier = Modifier, scrim: Boolean = false) {
    if (actions.isEmpty()) return
    val ground = LocalNxColors.current.background
    Row(
        modifier.then(if (scrim) Modifier.topIconsScrim(ground) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) { actions.forEach { TopIcon(it) } }
}

/** Soft background scrim behind top icons so scrolling untitled List/Minimal rows fade cleanly behind them. */
private fun Modifier.topIconsScrim(ground: Color): Modifier = drawBehind {
    val fade = TOP_ICONS_SCRIM_FADE.toPx()
    val left = -fade
    val right = size.width + TOP_ICONS_SCRIM_END.toPx()
    val top = -TOP_ICONS_SCRIM_UP.toPx()
    val bottom = size.height + TOP_ICONS_SCRIM_FADE_DOWN.toPx()
    val solid = ground.copy(alpha = TOP_ICONS_SCRIM_ALPHA)   // role: top icons scrim over scrolling rows
    val box = Size(right - left, bottom - top)
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(left, top, right, bottom), Paint())
        drawRect(Brush.horizontalGradient(0f to Color.Transparent, fade / box.width to solid, 1f to solid, startX = left, endX = right), Offset(left, top), box)
        drawRect(
            Brush.verticalGradient(0f to Color.Black, (size.height - top) / box.height to Color.Black, 1f to Color.Transparent, startY = top, endY = bottom),
            Offset(left, top), box, blendMode = BlendMode.DstIn,
        )
        canvas.restore()
    }
}

private val TOP_ICONS_SCRIM_FADE = 32.dp
private val TOP_ICONS_SCRIM_END = 64.dp
private val TOP_ICONS_SCRIM_UP = 16.dp
private val TOP_ICONS_SCRIM_FADE_DOWN = 24.dp
private const val TOP_ICONS_SCRIM_ALPHA = 0.85f

@Composable
private fun TopIcon(action: TopIconAction) {
    Box(Modifier.size(TOP_ICON_TARGET).clip(CircleShape).nxPress(action.onClick), contentAlignment = Alignment.Center) {
        val ink = LocalNxColors.current.let { if (action.lit) it.main else it.inkDim }
        if (action.glyph != null) {
            // Landscape glyph needs extra width to visually match the square icons.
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

fun launcherTopActions(
    onHint: ((NxButton) -> Unit)?,
    canSearch: Boolean = false,
    recent: Boolean = true,
    onKidsLock: (() -> Unit)? = null,
    onLayout: (() -> Unit)? = null,
    layoutOpen: Boolean = false,
    layoutGlyph: LayoutGlyphSpec? = null,
    layoutOnly: Boolean = false,
    onPanel: (() -> Unit)? = null,
    panelOpen: Boolean = false,
    panelLabel: String = "Details",
    panelDual: Boolean = false,
    toggles: LayoutToggles = LayoutToggles.ALL,
    touchscreen: Boolean = true,
    onSearch: (() -> Unit)? = if (canSearch && onHint != null) ({ onHint(NxButton.START) }) else null,
    extraIcons: List<TopIconAction> = emptyList(),
): List<TopIconAction> {
    val hint = onHint ?: return emptyList()
    return buildList {
        if (touchscreen) {
            if (recent && toggles.recentIcon && !layoutOnly) add(TopIconAction(Res.drawable.nav_icon_recent, "Recent") { hint(NxButton.SELECT) })
            if (!layoutOnly && toggles.searchIcon) onSearch?.let { add(TopIconAction(Res.drawable.nav_icon_search, "Search", onClick = it)) }
            onLayout?.let { add(TopIconAction(Res.drawable.nav_icon_layout, "Layout", lit = layoutOpen, glyph = layoutGlyph, onClick = it)) }
            onPanel?.let {
                val art = if (panelDual) Res.drawable.menu_icon_achievements else Res.drawable.nav_icon_info
                add(TopIconAction(art, panelLabel, lit = panelOpen, onClick = it))
            }
        }
        onKidsLock?.let { add(TopIconAction(Res.drawable.menu_icon_lock, "Parent", onClick = it)) }
        addAll(extraIcons)
    }
}


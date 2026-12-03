package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import com.nxredux.mobile.launcher.AppIconLayers
import com.nxredux.mobile.launcher.AppIcons
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import com.nxredux.mobile.launcher.ADAPTIVE_ICON_SPAN
import com.nxredux.mobile.settings.AppIconStyle
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/** The session's Android app icons ([AppIcons]); null on a platform without a launcher (every app tile draws the glyph). */
val LocalAppIcons = staticCompositionLocalOf<AppIcons?> { null }

/**
 * App [id]'s icon, full colour or its [mono] silhouette: the cached one at once, else loaded in the background (only
 * on a page in view); null with no [id], no icons, or none loaded.
 */
@Composable
internal fun rememberAppIcon(id: String?, mono: Boolean = false): ImageBitmap? {
    val icons = LocalAppIcons.current
    if (id == null || icons == null) return null
    if (!pageInView()) return icons.cached(id, mono)   // a page out of view loads no icon; one already loaded costs nothing more
    val icon by produceState(icons.cached(id, mono), icons, id, mono) { value = icons.load(id, mono) }
    return icon
}

/** Appearance → App icons, for the Tools tab's Grid and the app drawer. */
val LocalAppIconStyle = staticCompositionLocalOf { AppIconStyle.DEFAULT }

/** Whether a tool's icon draws in its own colours: an Android app's ([appId]) with App icons [style] Original. */
internal fun appIconOriginal(style: AppIconStyle, appId: String?): Boolean = style == AppIconStyle.ORIGINAL && appId != null

/** An app in its own colours: its icon's [layers] when it is adaptive, else its full-colour [icon]; both null while loading. */
internal class AppColours(val layers: AppIconLayers?, val icon: ImageBitmap?)

/**
 * App [id] in its own colours ([AppColours]): its layers first, its icon only when it has none (a legacy icon). The
 * cached ones at once, else loaded in the background (only on a page in view).
 */
@Composable
internal fun rememberAppColours(id: String?): AppColours {
    val icons = LocalAppIcons.current
    if (id == null || icons == null) return AppColours(null, null)
    val now = icons.cachedLayers(id).let { l -> AppColours(l, if (l == null && icons.layersKnown(id)) icons.cached(id) else null) }
    if (!pageInView()) return now
    val shown by produceState(now, icons, id) {
        val layers = icons.loadLayers(id)
        value = AppColours(layers, if (layers == null) icons.load(id) else null)
    }
    return shown
}

/**
 * [colours]' mark in this box: an adaptive icon unmasked, its whole layers spilling past the box ([ADAPTIVE_ICON_SPAN])
 * into a tile filled with its ground ([appFill]), which clips them; a legacy icon whole; or, still loading or with none,
 * the tool's glyph [icon] tinted [tint] as [ToolIcon] draws it.
 */
@Composable
internal fun AppColourIcon(colours: AppColours, icon: DrawableResource, tint: Color, modifier: Modifier = Modifier) {
    val layers = colours.layers
    when {
        layers != null -> Image(
            layers.art, contentDescription = null, contentScale = ContentScale.Fit,
            modifier = modifier.graphicsLayer { scaleX = ADAPTIVE_ICON_SPAN; scaleY = ADAPTIVE_ICON_SPAN },
        )
        colours.icon != null -> Image(colours.icon, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit)
        else -> Image(painterResource(icon), contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit, colorFilter = ColorFilter.tint(tint))
    }
}

/** A tile filled with [layers]' ground, clipped to its shape at corner [radius] (its icon's spill too); none: as it is. */
internal fun Modifier.appFill(layers: AppIconLayers?, radius: Dp): Modifier =
    if (layers == null) this else clip(RoundedCornerShape(radius)).background(Color(layers.ground))

/** Text on [layers]' fill: black on a light one, else white. */
internal fun appFillInk(layers: AppIconLayers): Color = if (layers.light) Color.Black else Color.White

/**
 * A tool's icon tinted [tint]: an Android app ([appId]) draws its icon's silhouette, any other tool (or an app with no
 * silhouette, or one still loading) its white glyph [icon].
 */
@Composable
internal fun ToolIcon(icon: DrawableResource, appId: String?, tint: Color, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Fit) {
    val app = rememberAppIcon(appId, mono = true)
    if (app != null) Image(app, contentDescription = null, modifier = modifier, contentScale = contentScale, colorFilter = ColorFilter.tint(tint))
    else Image(painterResource(icon), contentDescription = null, modifier = modifier, contentScale = contentScale, colorFilter = ColorFilter.tint(tint))
}

/** [ToolIcon] tinted [tint] read while drawing, so a changing colour redraws the icon, never recomposes it. */
@Composable
internal fun ToolIcon(icon: DrawableResource, appId: String?, tint: () -> Color, modifier: Modifier = Modifier) {
    val app = rememberAppIcon(appId, mono = true)
    val glyph = painterResource(icon)
    val painter = remember(app, glyph) { app?.let { BitmapPainter(it) } ?: glyph }
    Box(modifier.drawFitTinted(painter, tint))
}

/** [painter] Fit in this box, centred, tinted [tint] (read while drawing). */
internal fun Modifier.drawFitTinted(painter: Painter, tint: () -> Color): Modifier = drawBehind {
    val src = painter.intrinsicSize
    if (src.width <= 0f || src.height <= 0f) return@drawBehind
    val fit = minOf(size.width / src.width, size.height / src.height)
    val drawn = Size(src.width * fit, src.height * fit)
    translate((size.width - drawn.width) / 2, (size.height - drawn.height) / 2) {
        with(painter) { draw(drawn, colorFilter = ColorFilter.tint(tint())) }
    }
}

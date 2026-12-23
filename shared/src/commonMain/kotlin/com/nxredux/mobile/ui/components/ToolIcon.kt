package com.nxredux.mobile.ui.components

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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import com.nxredux.mobile.launcher.AppIcons
import com.nxredux.mobile.settings.AppIconStyle
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import kotlin.math.roundToInt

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

/** Layouts → Apps → App icons, for the Tools tab's Grid and the app drawer. */
val LocalAppIconStyle = staticCompositionLocalOf { AppIconStyle.DEFAULT }

/** Whether a tool's icon draws in its own colours: an Android app's ([appId]) with App icons [style] Original. */
internal fun appIconOriginal(style: AppIconStyle, appId: String?): Boolean = style == AppIconStyle.ORIGINAL && appId != null

/**
 * An Android app's ([appId]) icon in its own colours, or, with none (or still loading), the tool's glyph [icon] tinted
 * [tint] as [ToolIcon] draws it.
 */
@Composable
internal fun ToolIconOriginal(icon: DrawableResource, appId: String?, tint: Color, modifier: Modifier = Modifier) {
    val app = rememberAppIcon(appId)
    if (app != null) Image(app, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit)
    else Image(painterResource(icon), contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit, colorFilter = ColorFilter.tint(tint))
}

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

/** [ToolIcon] tinted [tint] read while drawing, so a changing colour redraws the icon, never recomposes it. [whole]: as [drawFitTinted]'s. */
@Composable
internal fun ToolIcon(icon: DrawableResource, appId: String?, tint: () -> Color, modifier: Modifier = Modifier, whole: Boolean = false) {
    val app = rememberAppIcon(appId, mono = true)
    val glyph = painterResource(icon)
    val painter = remember(app, glyph) { app?.let { BitmapPainter(it) } ?: glyph }
    Box(modifier.drawFitTinted(painter, tint, whole))
}

/** [ToolIconOriginal] with its glyph's [tint] read while drawing, on whole pixels as the app's icon is. */
@Composable
internal fun ToolIconOriginal(icon: DrawableResource, appId: String?, tint: () -> Color, modifier: Modifier = Modifier) {
    val app = rememberAppIcon(appId)
    if (app != null) Image(app, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit)
    else Box(modifier.drawFitTinted(painterResource(icon), tint, whole = true))
}

/**
 * [painter] Fit in this box, centred, tinted [tint] (read while drawing). [whole]: centred on whole pixels and cut at
 * the box's edges, which is where an Image puts it, so a mark drawn either way lands on the same pixels.
 */
internal fun Modifier.drawFitTinted(painter: Painter, tint: () -> Color, whole: Boolean = false): Modifier = drawBehind {
    val src = painter.intrinsicSize
    if (src.width <= 0f || src.height <= 0f) return@drawBehind
    val fit = minOf(size.width / src.width, size.height / src.height)
    val drawn = Size(src.width * fit, src.height * fit)
    if (whole) {
        val dx = ((size.width.roundToInt() - drawn.width.roundToInt()) / 2f).roundToInt().toFloat()
        val dy = ((size.height.roundToInt() - drawn.height.roundToInt()) / 2f).roundToInt().toFloat()
        clipRect { translate(dx, dy) { with(painter) { draw(drawn, colorFilter = ColorFilter.tint(tint())) } } }
    } else translate((size.width - drawn.width) / 2, (size.height - drawn.height) / 2) {
        with(painter) { draw(drawn, colorFilter = ColorFilter.tint(tint())) }
    }
}

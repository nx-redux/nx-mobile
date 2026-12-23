package com.nxredux.mobile.ui.topscreen

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.compose.rememberConstraintsSizeResolver
import coil3.request.ImageRequest
import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.ui.Listed
import com.nxredux.mobile.ui.SETTINGS_MARK
import com.nxredux.mobile.ui.SettingsMark
import com.nxredux.mobile.ui.appId
import com.nxredux.mobile.ui.components.NxTagKind
import com.nxredux.mobile.ui.components.rememberAppIcon
import com.nxredux.mobile.ui.games.consoleLogo
import com.nxredux.mobile.ui.games.rememberBadgedTitle
import com.nxredux.mobile.ui.pad.blurDraws
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes
import org.jetbrains.compose.resources.painterResource

/** What a top screen picture draws: a picture filling its frame, a box art fitted over a blurred copy of itself, or a placeholder when the game has neither. */
sealed interface ShelfImage {
    data class Shot(val url: String) : ShelfImage
    data class Box(val url: String) : ShelfImage
    data object Placeholder : ShelfImage
}

/**
 * The memory cache key for [image]: its versioned ref, else null for Coil's own (path + modified time). A save state's
 * picture is rewritten in place by the game's process, and the menu's process can still see the old modified time
 * (Retroid Pocket Nova), so only the content stamp in the ref tells the new picture from the old one.
 */
internal fun topPictureCacheKey(image: ShelfImage): String? = when (image) {
    is ShelfImage.Shot -> image.url.takeIf(FileRefs::isVersioned)
    is ShelfImage.Box -> image.url.takeIf(FileRefs::isVersioned)
    ShelfImage.Placeholder -> null
}

/** The top screen pages' padding in a [width] x [height] screen: a share of the width every side, a wide, short screen's top and bottom capped by its height. */
internal fun topPagePadding(width: Dp, height: Dp): PaddingValues =
    PaddingValues(horizontal = width * TOP_PAD, vertical = minOf(width * TOP_PAD, height * TOP_PAD_MAX_H))

/** The top pages' small NX mark and the gap under it: the band it takes at the top of the padded page. */
internal val TOP_MARK_BAND: Dp = SETTINGS_MARK + 16.dp

/** The small NX mark, as on the Settings pages, at the top right inside a top page's padding. */
@Composable
internal fun BoxScope.TopMark() = SettingsMark(Modifier.align(Alignment.TopEnd))

/** Trimmed line spacing: a title and the line under it read as one block. */
private val TOP_TIGHT_LINES = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)

/**
 * A top page's title: big and bold, two lines at most. [selection]: the selected game's name, in the accent as on
 * every screen, its [badge] with it; a console's or a collection's stays in the ink.
 */
@Composable
internal fun TopTitle(text: String, maxLines: Int = 2, badge: String? = null, selection: Boolean = false) {
    val colors = LocalNxColors.current
    val ink = if (selection) colors.accent else colors.listText
    val style = TextStyle(
        fontFamily = LocalNxFont.current, fontSize = NxTextSizes.selectionNameDisplay, lineHeight = 42.sp,
        fontWeight = FontWeight.Bold, lineHeightStyle = TOP_TIGHT_LINES,
    )
    if (badge == null) {
        Text(text, color = ink, maxLines = maxLines, overflow = TextOverflow.Ellipsis, style = style)
    } else {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val badged = rememberBadgedTitle(text, badge, style, maxLines, constraints.maxWidth, if (selection) NxTagKind.NAME_BADGE else NxTagKind.LABEL)
            if (badged != null) Text(
                badged.text, color = ink, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
                style = style, inlineContent = badged.inlineContent,
            )
        }
    }
}

/** The one grey line under a [TopTitle]: the selection's facts. */
@Composable
internal fun TopLine(text: String, maxLines: Int = 1) = Text(
    text, color = LocalNxColors.current.hint, fontFamily = LocalNxFont.current, fontSize = NxTextSizes.selectionFacts(), maxLines = maxLines,
    overflow = TextOverflow.Ellipsis, style = TextStyle(lineHeightStyle = TOP_TIGHT_LINES), modifier = Modifier.padding(top = 2.dp),
)

/**
 * [image] for [entry]: a picture cropped to the frame, or the box fitted over a blurred, darkened copy of itself; an
 * app's icon, else the console's logo or the game's name on a quiet surface. [onShotSize]: a picture's intrinsic size
 * once it loads.
 */
@Composable
internal fun TopPicture(entry: Listed, image: ShelfImage, modifier: Modifier, onShotSize: ((Size) -> Unit)? = null) {
    val colors = LocalNxColors.current
    val context = LocalPlatformContext.current
    Box(modifier.background(colors.pictureGround), contentAlignment = Alignment.Center) {
        when (image) {
            is ShelfImage.Shot -> AsyncImage(
                model = rememberTopModel(image, image.url), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                onSuccess = onShotSize?.let { report -> { state -> report(state.painter.intrinsicSize) } },
            )
            is ShelfImage.Box -> if (blurDraws) {
                // One load drawn twice: the fitted box's decode, enlarged to cover under the blur (which hides the
                // enlargement), so the box is decoded once at its fitted size instead of twice at two sizes.
                val sizer = rememberConstraintsSizeResolver()
                val request = remember(image, context, sizer) {
                    ImageRequest.Builder(context).data(image.url).size(sizer)
                        .apply { topPictureCacheKey(image)?.let(::memoryCacheKey) }.build()
                }
                val painter = rememberAsyncImagePainter(request, contentScale = ContentScale.Fit)
                Image(painter, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().blur(TOP_BLUR))
                Box(Modifier.fillMaxSize().background(BOX_DIM))
                Image(painter, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().then(sizer))
            } else {
                // No blur to hide an enlargement: the cover layer is its own decode at the cover size, drawn sharp.
                val model = rememberTopModel(image, image.url)
                AsyncImage(model = model, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(BOX_DIM))
                AsyncImage(model = model, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            }
            ShelfImage.Placeholder -> {
                val icon = rememberAppIcon(entry.appId)
                Box(Modifier.fillMaxSize().background(colors.modalCard), contentAlignment = Alignment.Center) {
                    val logo = consoleLogo(entry.system.tag)
                    when {
                        icon != null -> Image(icon, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(0.6f))
                        logo != null -> Image(painterResource(logo), contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(0.6f), colorFilter = ColorFilter.tint(colors.hint))
                        else -> Text(
                            entry.shown, color = colors.hint, fontFamily = LocalNxFont.current, fontSize = NxTextSizes.artPlaceholder, maxLines = 3,
                            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Whether a lift ends a tap: quick (a finger or palm resting on the cover is not one), within the touch slop, and not
 * consumed (a parent took the gesture, or the system cancelled it).
 */
internal fun isCleanTap(heldMs: Long, movedPx: Float, consumed: Boolean, timeoutMs: Long, slopPx: Float): Boolean =
    !consumed && heldMs <= timeoutMs && movedPx <= slopPx

/**
 * A tap that only taps: one finger, lifted within the long-press time and the touch slop of where it went down. A drag
 * or a second finger is not one, and nothing is consumed, so a swipe over it still reaches what is under it.
 */
internal fun Modifier.cleanTap(onTap: () -> Unit): Modifier = composed {
    val action = rememberUpdatedState(onTap)
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var clean = true
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                if (event.changes.size > 1) clean = false
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (change.isConsumed) clean = false
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) clean = false
                if (change.changedToUp()) {
                    val moved = (change.position - down.position).getDistance()
                    if (clean && isCleanTap(change.uptimeMillis - down.uptimeMillis, moved, change.isConsumed, viewConfiguration.longPressTimeoutMillis, viewConfiguration.touchSlop)) action.value()
                    break
                }
                if (!change.pressed) break
            }
        }
    }
}

private const val TOP_PAD = 0.07f            // of the width, every side
private const val TOP_PAD_MAX_H = 0.08f      // a wide, short screen's top and bottom padding: at most this of its height
private val TOP_BLUR: Dp = 16.dp
/** [image]'s request for [url] under its memory key ([topPictureCacheKey]), else [url] itself. */
@Composable
private fun rememberTopModel(image: ShelfImage, url: String): Any {
    val context = LocalPlatformContext.current
    return remember(image, context) { topPictureCacheKey(image)?.let { ImageRequest.Builder(context).data(url).memoryCacheKey(it).build() } ?: url }
}

private val BOX_DIM = Color.Black.copy(alpha = 0.45f)   // role: darkens the blurred box copy so the fitted box stands out

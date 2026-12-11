package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.ui.listShotBackground
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.platform.LocalDensity
import com.nxredux.mobile.runner.SystemRows
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.achievements.RaAchievement
import com.nxredux.mobile.achievements.RaAchievementState
import com.nxredux.mobile.achievements.RaProgress
import com.nxredux.mobile.library.path
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.settings.BackdropArt
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.ui.GameInfo
import com.nxredux.mobile.ui.INFO_SEPARATOR
import com.nxredux.mobile.ui.Listed
import com.nxredux.mobile.ui.RaPanel
import com.nxredux.mobile.ui.RaPanelContent
import com.nxredux.mobile.ui.abstractArtFor
import com.nxredux.mobile.ui.nowMs
import com.nxredux.mobile.ui.panelArt
import com.nxredux.mobile.ui.shotArt
import com.nxredux.mobile.ui.whenText

/** What the top screen's details know of the game's achievements: nothing, the downloading state, or its [Rows]. */
sealed interface DetailsBody {
    data object None : DetailsBody
    data object Downloading : DetailsBody
    data class Rows(val achievements: List<RaAchievement>, val badges: Map<String, String>) : DetailsBody
}

/** [ra] when it is [entry]'s (its feed may lag the highlight by a moment, or still be another game's); else null. */
internal fun detailsRaFor(entry: Listed, ra: RaPanel?): RaPanel? = ra?.takeIf { it.path == entry.game.path }

/** [ra]'s body: the achievement rows of a game with any, the downloading state while they download, else nothing (signed out, no data). */
internal fun detailsBody(ra: RaPanel?): DetailsBody = when (val c = ra?.content) {
    is RaPanelContent.Game -> if (c.achievements.isEmpty()) DetailsBody.None else DetailsBody.Rows(c.achievements, c.badges)
    RaPanelContent.Downloading -> DetailsBody.Downloading
    else -> DetailsBody.None
}

/**
 * The top screen's page for the highlighted game: its play history ([info]), resume save, achievements and its
 * stored ScreenScraper info ([scraped], null until read or fetched).
 */
data class TopDetails(
    val entry: Listed,
    val info: GameInfo?,
    val resume: ResumeInfo,
    val achievements: DetailsBody,
    val scraped: StoredGameInfo? = null,
)

/** "RPG · 2004 · Nintendo · Game Boy Advance" with [info]'s facts (missing ones left out), else the console's name alone. */
internal fun genreLine(info: StoredGameInfo?, console: String): String =
    listOfNotNull(info?.genre?.nonBlank(), info?.year?.nonBlank(), info?.publisher?.nonBlank(), console).joinToString(INFO_SEPARATOR)

/** [info]'s synopsis, null when there is none (a blank one is none). */
internal fun synopsisOf(info: StoredGameInfo?): String? = info?.synopsis?.trim()?.ifEmpty { null }

/**
 * [text] with a break allowed after each hyphen between two letters (a zero-width space after it): the line breaker
 * does not break inside a hyphenated run, so "an ultra-high-tech-…" would leave "an" alone on its line.
 */
internal fun breakAfterHyphens(text: String): String = text.replace(Regex("(?<=\\p{L})-(?=\\p{L})"), "-\u200B")

/** [text]'s first paragraph: up to its first line break, the blank lines before it skipped; null without text. */
internal fun firstParagraph(text: String?): String? =
    text?.lineSequence()?.map { it.trim() }?.firstOrNull { it.isNotEmpty() }

private fun String.nonBlank(): String? = trim().ifEmpty { null }

/**
 * The play line at [now]: "41 m played · 25 sessions · last played today", each part left out without data (the first
 * capitalised), "Never played" with none.
 */
internal fun playLine(info: GameInfo?, now: Long, savedAt: Long? = null): String {
    val parts = listOfNotNull(
        info?.totalMs?.takeIf { it > 0 }?.let { "${hoursText(it)} played" },
        info?.plays?.takeIf { it > 0 }?.let { if (it == 1L) "1 session" else "$it sessions" },
        // No play record (played before play time was kept, or elsewhere): the resume save's time says when.
        (info?.lastPlayedAt ?: savedAt)?.let { "last played " + whenText(now, it).lowercase() },
    )
    return if (parts.isEmpty()) "Never played" else parts.joinToString(INFO_SEPARATOR).replaceFirstChar { it.uppercase() }
}

/** The achievements block: [unlocked] (pending counted) of [total], and the first locked one's title ([next], null when all are done). */
data class DetailsAchievements(val unlocked: Int, val total: Int, val next: String?)

/** From the game's [body] rows, else the menus' cached [progress] while they download; null for a game without a set. */
internal fun detailsAchievements(body: DetailsBody, progress: RaProgress?): DetailsAchievements? = when (body) {
    is DetailsBody.Rows -> DetailsAchievements(
        body.achievements.count { it.state != RaAchievementState.LOCKED }, body.achievements.size,
        body.achievements.firstOrNull { it.state == RaAchievementState.LOCKED }?.title,
    )
    else -> progress?.takeIf { it.total > 0 }?.let { DetailsAchievements(it.unlocked, it.total, it.next) }
}

/** The page's picture: the [resume] save's, else the scraped [screenshot], else the [box] art, else a placeholder. */
internal fun detailsImage(resume: String?, screenshot: String?, box: String?): ShelfImage =
    if (resume != null) ShelfImage.Shot(resume) else shelfImage(screenshot, null, box)

/** "Continue · yesterday" under [image] when it is the [resume] picture (saved at [savedAt], when known); else none. */
internal fun resumeCaption(image: ShelfImage, resume: String?, savedAt: Long?, now: Long): String? {
    if (resume == null || image != ShelfImage.Shot(resume)) return null
    return listOfNotNull("Continue", savedAt?.let { whenText(now, it).lowercase() }).joinToString(INFO_SEPARATOR)
}

/**
 * The details picture's width / height: a picture's own ([width] x [height], its intrinsic size once loaded), clamped
 * so a portrait or very wide one can't break the row; 16:9 until it is known, and for the box art and the placeholder.
 */
internal fun detailsPictureRatio(image: ShelfImage, width: Float?, height: Float?): Float {
    if (image !is ShelfImage.Shot || width == null || height == null) return TD_RATIO_DEFAULT
    val ratio = width / height
    return if (width > 0f && height > 0f && ratio.isFinite()) ratio.coerceIn(TD_RATIO_MIN, TD_RATIO_MAX) else TD_RATIO_DEFAULT
}

/** What a top screen [width] x [height] (inside its padding) keeps: a small one drops the picture, then the next goal. */
internal data class DetailsFit(val picture: Boolean, val next: Boolean)

internal fun detailsFit(width: Dp, height: Dp): DetailsFit =
    DetailsFit(picture = width >= TD_PICTURE_MIN_W && height >= TD_PICTURE_MIN_H, next = height >= TD_NEXT_MIN_H)

/**
 * The synopsis lines that fit in the [space] the rest of the details leave (its gap above included), up to
 * [TD_SYNOPSIS_LINES]: a game without achievements, or with a one-line title, has room a fixed rule would not give.
 */
internal fun synopsisLines(space: Dp, line: Dp): Int =
    if (line <= 0.dp) 0 else ((space - TD_SYNOPSIS_GAP) / line).toInt().coerceIn(0, TD_SYNOPSIS_LINES)

/**
 * The small mark fits above the details in a [width] x [height] page (inside its padding): only where they keep, in the
 * height its band leaves, all they would keep without it, and at least the next goal.
 */
internal fun detailsMark(width: Dp, height: Dp): Boolean {
    val left = detailsFit(width, height - TOP_MARK_BAND)
    return left == detailsFit(width, height) && left.next
}

/**
 * The top screen's game details, in the stats page's language: on the left, anchored to the bottom, the title, the
 * genre line, the achievements block (a count, a bar and the next goal) and the play line, as every place orders a
 * game's stats (the achievements first), the title across the whole width over them; on the right, for a game with a
 * resume save only, its picture at its own aspect ([detailsImage], [detailsPictureRatio]), uncaptioned (the play line
 * says when); without one the text takes the width.
 * The small NX mark sits at the top right where it costs nothing ([detailsMark]).
 * Nothing scrolls; the synopsis takes the lines the rest leaves ([synopsisLines]), and a small screen drops the picture, then
 * the next goal ([detailsFit]). [onAchievements]: the achievements block's clean tap, the only
 * touch here. [prefer]: Layouts → Art type, for a game whose only picture is its box.
 */
@Composable
fun TopDetailsPage(details: TopDetails, onAchievements: () -> Unit, prefer: BackdropArt = BackdropArt.BOX3D) {
    val colors = LocalNxColors.current
    val now = remember(details) { nowMs() }
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.background)) {
        TopBackground(listShotBackground(details.entry))
        val pad = topPagePadding(maxWidth, maxHeight)
        val gap = maxWidth * TD_COLUMN_GAP
        BoxWithConstraints(Modifier.fillMaxSize().padding(pad)) {
            val mark = detailsMark(maxWidth, maxHeight)
            val fit = detailsFit(maxWidth, if (mark) maxHeight - TOP_MARK_BAND else maxHeight)
            if (mark) TopMark()
            // The picture only for a game with a resume save to continue; else the text takes the width. The name across the
            // whole width over both, the mark's band kept clear above them.
            val picture = fit.picture && details.resume.previewPath != null
            Column(Modifier.fillMaxSize().padding(top = if (mark) TOP_MARK_BAND else 0.dp), verticalArrangement = Arrangement.Bottom) {
                TopTitle(details.entry.shown, maxLines = 3)   // a long name wraps, not cut
                Row(Modifier.fillMaxWidth().weight(1f, fill = false), verticalAlignment = Alignment.Bottom) {
                    DetailsText(details, now, fit, onAchievements, Modifier.weight(if (picture) TD_TEXT_SHARE else 1f))
                    if (picture) {
                        Spacer(Modifier.width(gap))
                        DetailsPicture(details, prefer, Modifier.weight(1f - TD_TEXT_SHARE))
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailsText(details: TopDetails, now: Long, fit: DetailsFit, onAchievements: () -> Unit, modifier: Modifier) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    Column(modifier, verticalArrangement = Arrangement.Bottom) {
        TopLine(genreLine(details.scraped, details.entry.system.displayName), maxLines = 2)   // wraps, not cut
        // Its first paragraph, as the captions' ([firstParagraph]): some synopses run to several.
        firstParagraph(synopsisOf(details.scraped))?.let(::breakAfterHyphens)?.let { synopsis ->
            // Weighted: measured after the other lines, in the height they leave.
            BoxWithConstraints(Modifier.weight(1f, fill = false)) {
                val lines = synopsisLines(maxHeight, with(LocalDensity.current) { TD_SYNOPSIS_LINE_HEIGHT.toDp() })
                if (lines > 0) Text(
                    synopsis, color = colors.hint, fontFamily = font, fontSize = 16.sp, lineHeight = TD_SYNOPSIS_LINE_HEIGHT,
                    maxLines = lines, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = TD_SYNOPSIS_GAP),
                )
            }
        }
        val achievements = detailsAchievements(details.achievements, details.info?.ra)
        achievements?.let { a ->
            Column(Modifier.padding(top = 16.dp).fillMaxWidth().cleanTap(onAchievements)) {
                Text(
                    "ACHIEVEMENTS$INFO_SEPARATOR${a.unlocked} OF ${a.total}", color = colors.hint, fontFamily = font, fontSize = 12.sp,
                    letterSpacing = 1.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(colors.inkFaint)) {
                    if (a.unlocked > 0) Box(Modifier.fillMaxWidth(a.unlocked.toFloat() / a.total).fillMaxHeight().background(colors.listText))
                }
                if (fit.next && a.next != null) {
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = colors.hint)) { append("Next: ") }
                            append(a.next)
                        },
                        color = colors.listText, fontFamily = font, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
        // A Download Play row is a different game each session: a play line for the row itself would mean nothing.
        if (!SystemRows.isRow(details.entry.game.ref.value)) Text(
            playLine(details.info, now, details.resume.savedAt), color = colors.listText, fontFamily = font, fontSize = 18.sp, maxLines = 2,   // wraps, not cut
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = if (achievements != null) 20.dp else 16.dp),
        )
    }
}

@Composable
private fun DetailsPicture(details: TopDetails, prefer: BackdropArt, modifier: Modifier) {
    val e = details.entry
    val resume = details.resume.previewPath
    val image = detailsImage(resume, e.game.shotArt.url, panelArt(prefer, e.game) ?: abstractArtFor(e))
    var size by remember(image) { mutableStateOf<Size?>(null) }
    val ratio = detailsPictureRatio(image, size?.width, size?.height)
    // No caption: the play line beside it says when it was last played. A tall picture on a short screen shrinks to the
    // height left, at its aspect.
    Column(modifier) {
        TopPicture(
            e, image, Modifier.weight(1f, fill = false).aspectRatio(ratio).clip(RoundedCornerShape(8.dp)),
            onShotSize = { if (it.isSpecified) size = it },
        )
    }
}

private const val TD_TEXT_SHARE = 0.55f          // the text column's share of the row, the picture's the rest
private const val TD_COLUMN_GAP = 0.05f          // between the columns, of the screen's width
private val TD_PICTURE_MIN_W: Dp = 400.dp        // narrower: the text takes the width
private val TD_PICTURE_MIN_H: Dp = 220.dp        // shorter: the picture goes first
private const val TD_SYNOPSIS_LINES = 5
private val TD_SYNOPSIS_GAP: Dp = 10.dp
private val TD_SYNOPSIS_LINE_HEIGHT = 21.sp
private val TD_NEXT_MIN_H: Dp = 176.dp           // then the next goal
private const val TD_RATIO_DEFAULT = 16f / 9f
private const val TD_RATIO_MIN = 1f              // the tallest picture: square
private const val TD_RATIO_MAX = 2f

/**
 * The top screen's picture behind the details: the game's hero, else its screenshot ([listShotBackground]), as tall as
 * the screen at its own aspect, against the right edge, at the Backdrop's opacity ([BACKDROP_OPACITY]); darker towards
 * the bottom left, where the details sit, so they read over it. None without a picture.
 */
@Composable
private fun TopBackground(url: String?) {
    url ?: return
    val ground = LocalNxColors.current.background
    AsyncImage(
        model = url, contentDescription = null, contentScale = ContentScale.FillHeight, alignment = Alignment.CenterEnd,
        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = BACKDROP_OPACITY },
    )
    Box(Modifier.fillMaxSize().drawBehind {
        drawRect(
            Brush.radialGradient(
                // role: the top screen picture's shade, deepest at the bottom left under the details
                0f to ground.copy(alpha = TOP_SHADE_ALPHA), 1f to ground.copy(alpha = 0f),
                center = Offset(0f, size.height), radius = size.maxDimension * TOP_SHADE_REACH,
            ),
        )
    })
}

/** The shade's darkness at the bottom left corner. */
private const val TOP_SHADE_ALPHA = 0.85f
/** How far the shade reaches from that corner, of the screen's longer side. */
private const val TOP_SHADE_REACH = 0.9f

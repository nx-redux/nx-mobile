package com.nxredux.mobile.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes

/** The least of a touch row's width its text keeps beside segments on its right, so its description still reads. */
internal const val SEGMENTS_TEXT_MIN_SHARE = 0.4f

/**
 * Whether a segmented control of choices fits on a line of its own [lineWidth] wide (under a touch row's text): its
 * natural width as [rememberSegmentsFitRight] measures it. A row that must be segmented falls back to a picker when not.
 */
@Composable
internal fun rememberSegmentsFitLine(lineWidth: Dp): (List<String>) -> Boolean {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val font = LocalNxFont.current
    return remember(lineWidth, measurer, density, font) {
        val style = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.settingValue)
        val cache = HashMap<List<String>, Boolean>()
        val fits: (List<String>) -> Boolean = { choices ->
            cache.getOrPut(choices) {
                val text = with(density) { choices.sumOf { measurer.measure(it, style).size.width }.toDp() }
                text + 20.dp * choices.size + 6.dp <= lineWidth
            }
        }
        fits
    }
}

/**
 * Whether a segmented control of choices fits on the right of a touch row [rowWidth] wide, beside its name: the control's
 * natural width (each word with its 10 dp sides, the track's 2 dp inset and 1 dp border) plus the
 * 12 dp gap, next to the name in full with room for its info icon, and never leaving the text under
 * [SEGMENTS_TEXT_MIN_SHARE] of the row.
 */
@Composable
internal fun rememberSegmentsFitRight(rowWidth: Dp): (String, List<String>) -> Boolean {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val font = LocalNxFont.current
    return remember(rowWidth, measurer, density, font) {
        val style = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.settingValue)
        val nameStyle = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.settingName)
        // The info icon beside the name: its disc ([NxInfoIcon]) and its padding.
        val iconRoom = with(density) { (NxTextSizes.settingDescription * 1.25f).toDp() } + 12.dp
        val cache = HashMap<Pair<String, List<String>>, Boolean>()
        val fits: (String, List<String>) -> Boolean = { name, choices ->
            cache.getOrPut(name to choices) {
                val text = with(density) { choices.sumOf { measurer.measure(it, style).size.width }.toDp() }
                val nameW = with(density) { measurer.measure(name, nameStyle).size.width.toDp() } + iconRoom
                text + 20.dp * choices.size + 6.dp + 12.dp <= rowWidth - maxOf(nameW, rowWidth * SEGMENTS_TEXT_MIN_SHARE)
            }
        }
        fits
    }
}

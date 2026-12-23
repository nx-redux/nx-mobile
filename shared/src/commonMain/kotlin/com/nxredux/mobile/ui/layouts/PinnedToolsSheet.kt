package com.nxredux.mobile.ui.layouts

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.ToolRow
import com.nxredux.mobile.ui.components.nxScrollFade
import com.nxredux.mobile.ui.components.overlayPanel
import com.nxredux.mobile.ui.components.overlayScrim
import com.nxredux.mobile.ui.components.rememberOverlayEnter
import com.nxredux.mobile.ui.components.swallowTaps
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.theme.nxModalSmall
import kotlin.math.max
import kotlin.math.min

/** The sheet's squares a row on a phone; fewer where they do not fit in [SHEET_SHARE] of the width. */
internal const val SHEET_COLS = 5
private const val SHEET_SHARE = 0.6f
private const val SHEET_PAD = 20f
private const val SHEET_SQUARE = 60f

/** How many squares a row the Pinned tools sheet takes on a body [w] dp wide. */
internal fun pinnedSheetCols(w: Float): Int =
    max(1, min(SHEET_COLS, ((w * SHEET_SHARE - 2 * SHEET_PAD + HOME_GAP) / (SHEET_SQUARE + HOME_GAP)).toInt()))

/**
 * Every pinned tool ([tools]) in a narrow panel centred over Home (Home shows at both sides): the Details panel's
 * colours (modalPanel over scrimModal), squares without fill, [selected] ringed. A row at a time it grows to the body
 * less the page margins, then scrolls inside under the header, with the standard fade. A tap outside closes it.
 */
@Composable
internal fun PinnedToolsSheet(tools: List<ToolRow>, selected: Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onClose: () -> Unit) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val enter = rememberOverlayEnter()
    BoxWithConstraints(Modifier.fillMaxSize().overlayScrim(colors.scrimModal, enter).pointerInput(Unit) { detectTapGestures { onClose() } }, contentAlignment = Alignment.Center) {
        val cols = pinnedSheetCols(maxWidth.value)
        val width = cols * SHEET_SQUARE + (cols - 1) * HOME_GAP + 2 * SHEET_PAD
        val scroll = rememberScrollState()
        val density = LocalDensity.current
        // Keeps the selected row in view as the d-pad moves through a long sheet.
        LaunchedEffect(selected, cols) {
            val rowPx = with(density) { (SHEET_SQUARE + HOME_GAP).dp.toPx() }
            val y = (selected / cols) * rowPx
            if (y < scroll.value) scroll.animateScrollTo(y.toInt())
            else if (y + rowPx > scroll.value + scroll.viewportSize) scroll.animateScrollTo((y + rowPx - scroll.viewportSize).toInt())
        }
        Column(
            Modifier.width(width.dp).heightIn(max = maxHeight - 76.dp).overlayPanel(enter).background(colors.modalPanel, RoundedCornerShape(16.dp))
                .swallowTaps().padding(vertical = SHEET_PAD.dp),
        ) {
            Text("Pinned apps", color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.panelTitle, modifier = Modifier.padding(horizontal = SHEET_PAD.dp))
            Column(
                Modifier.padding(top = 14.dp).weight(1f, fill = false).nxScrollFade(scroll).verticalScroll(scroll).padding(horizontal = SHEET_PAD.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(HOME_GAP.dp),
            ) {
                tools.chunked(cols).forEachIndexed { r, line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(HOME_GAP.dp)) {
                        line.forEachIndexed { c, tool ->
                            val i = r * cols + c
                            HomeStripSquare(
                                MainRow.PinnedTool(tool), i == selected, SHEET_SQUARE.dp,
                                Modifier.homeTaps(i, { selected }, onSelect, onOpen, null), ringGround = colors.modalPanel,
                            )
                        }
                    }
                }
            }
            Text("Pin more from Apps", color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = nxModalSmall(), modifier = Modifier.padding(start = SHEET_PAD.dp, top = 10.dp))
        }
    }
}

/** The Pinned tools sheet as Home shows it: its [tools], the [selected] one, and the sheet's taps. */
data class HomeSheetUi(val tools: List<ToolRow>, val selected: Int, val onSelect: (Int) -> Unit, val onOpen: (Int) -> Unit, val onClose: () -> Unit)

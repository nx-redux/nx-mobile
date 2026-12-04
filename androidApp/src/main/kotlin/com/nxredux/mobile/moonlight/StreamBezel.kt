package com.nxredux.mobile.moonlight

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.limelight.Game
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.runner.PadSkinPack
import com.nxredux.mobile.ui.nx.SkinArt
import kotlin.math.roundToInt

/** Where the stream goes in the bezel: the glass, in the Game window's px. */
internal class BezelGlass(val left: Int, val top: Int, val right: Int, val bottom: Int)

/**
 * The NX device's top half drawn round the stream: the pad skin's two-screen menu layout ([SkinChoice.placeMenu]) for a window
 * twice as tall as this one, hinge across its middle, of which this window (the upper half of a half-folded phone) shows
 * the top screen's frame. The glass's hole shows the stream; [onGlass] is told where it is, to size the stream to it. Null
 * when no skin can be read or none fits (the caller frames the picture itself).
 */
internal fun bezelView(game: Game, pack: PadSkinPack, wrap: @Composable (@Composable () -> Unit) -> Unit, onGlass: (BezelGlass?) -> Unit): ComposeView =
    ComposeView(game).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            wrap {
                BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
                    val density = LocalDensity.current
                    val w = constraints.maxWidth
                    val h = constraints.maxHeight
                    val split = MoonlightSplits.geometry   // read here: a fold or an unfold lays the device out again
                    val placed = remember(w, h, density.density, split) {
                        // the whole device's layout, as the menu below draws its lower part ([MoonlightSplits.layout])
                        val total = split?.totalHeight ?: (h * 2)
                        if (w <= 0 || h <= 0) null
                        else MoonlightSplits.layout(game, w, total)?.let { (p, _) ->
                            val glass = p.glasses.firstOrNull { it.id == TOP_GLASS }?.rect ?: return@let null
                            val picture = pack.picture(p.spec.image)?.asImageBitmap() ?: return@let null
                            val parts = p.spec.parts?.let { pack.picture(it)?.asImageBitmap() ?: return@let null }
                            Triple(p, picture to parts, glass)
                        }
                    }
                    LaunchedEffect(placed) {
                        onGlass(placed?.third?.let { rectOf(it) })
                    }
                    if (placed != null) {
                        val (placement, art) = placed
                        // the layout is twice this window's height: laid out whole, placed at the top, the rest cut off by the window
                        SkinArt(
                            placement, art.first, art.second,
                            Modifier.layout { m, c ->
                                val p = m.measure(Constraints.fixed(w, split?.totalHeight ?: (h * 2)))
                                layout(c.maxWidth, c.maxHeight) { p.place(0, 0) }
                            },
                        )
                    }
                }
            }
        }
    }

private fun rectOf(r: PxRect) = BezelGlass(r.x.roundToInt(), r.y.roundToInt(), (r.x + r.width).roundToInt(), (r.y + r.height).roundToInt())

private const val TOP_GLASS = "menutop"

package com.nxredux.mobile.ui.nx

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Scale
import coil3.toUri
import com.nxredux.mobile.shared.res.Res
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.request.ErrorResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A bundled pad picture's size in pixels. */
internal data class PadPixels(val w: Int, val h: Int)

/**
 * Each `menu_pad_<name>.webp`'s size in pixels, so a layout knows a pad's shape ([padAspect]) without decoding it.
 * Checked against the files' own headers by a test: a pad added or replaced must be entered here.
 */
internal val padPixels: Map<String, PadPixels> = mapOf(
    "3ds" to PadPixels(640, 593), "a2600" to PadPixels(627, 640), "a5200" to PadPixels(269, 640),
    "a7800" to PadPixels(279, 640), "android" to PadPixels(640, 439), "coleco" to PadPixels(294, 640),
    "dc" to PadPixels(618, 640), "fbn" to PadPixels(538, 640), "fc" to PadPixels(640, 290),
    "fds" to PadPixels(640, 298), "gb" to PadPixels(388, 640), "gba" to PadPixels(640, 374),
    "gbc" to PadPixels(394, 640), "gc" to PadPixels(640, 482), "gg" to PadPixels(640, 371),
    "lynx" to PadPixels(640, 328), "md" to PadPixels(640, 329), "n64" to PadPixels(640, 589),
    "nds" to PadPixels(640, 631), "ngpc" to PadPixels(640, 394), "pce" to PadPixels(640, 322),
    "pkm" to PadPixels(522, 640), "ps" to PadPixels(640, 414), "ps2" to PadPixels(640, 381),
    "psp" to PadPixels(640, 284), "sfc" to PadPixels(640, 294), "sg1000" to PadPixels(266, 640),
    "sms" to PadPixels(640, 284), "vb" to PadPixels(640, 575), "vic20" to PadPixels(640, 450),
    "wii" to PadPixels(155, 640), "wiiu" to PadPixels(640, 339), "wsc" to PadPixels(640, 397),
)

/** A pad picture's aspect (height over width), as [logoAspect] gives a logo's; constant, so no layout decodes it. */
internal fun padAspect(pad: ConsolePad): Float? = padPixels[pad.name]?.let { it.h.toFloat() / it.w }

/**
 * The share of its drawn size a Carousel pad is decoded at: greyed and dimmed at 0.6 behind the selected logo, where a
 * decode enlarged by a third reads the same as a sharp one, at a little over half the bytes.
 */
internal const val CAROUSEL_PAD_DECODE_SHARE = 0.75f

/**
 * The share of its drawn size the List's background pad is decoded at: at 0.35, dimmed and turned past the screen's
 * edge, a half-size decode enlarged reads the same as a sharp one, at a quarter of the bytes.
 */
internal const val LIST_PAD_DECODE_SHARE = 0.5f

/**
 * The size, in pixels, to decode [pad] at for a box [boxW] × [boxH] px it is drawn Fit in: [share] of its drawn size,
 * never larger than the file, never under a pixel.
 */
internal fun padDecodeSize(pad: PadPixels, boxW: Int, boxH: Int, share: Float): Pair<Int, Int> {
    val s = min(1f, share * min(boxW.toFloat() / pad.w, boxH.toFloat() / pad.h))
    return max(1, (pad.w * s).roundToInt()) to max(1, (pad.h * s).roundToInt())
}

/** How far either side of the selection pads are decoded ahead, so a step finds the next one ready. */
private const val PAD_PREFETCH_REACH = 3

/**
 * [pads]' pictures within [reach] steps of index [at] (no nulls, no repeats), the nearer first, ties forward first,
 * leaving out the selection's own: its painter is already loading it.
 */
internal fun <T : Any> padPrefetchOrder(pads: List<T?>, at: Int, reach: Int): List<T> {
    val own = pads.getOrNull(at)
    return (1..reach).flatMap { d -> listOf(at + d, at - d) }
        .mapNotNull { pads.getOrNull(it) }.filter { it != own }.distinct()
}

/** The start of every pad decode's memory-cache key, so the pads can be dropped together ([ReleasePads]). */
private const val PAD_KEY = "nx.pad:"

/** [pad] for a box [box] px at [share], keyed by its decode size so each box keeps the decode made for it. */
private fun padRequest(context: PlatformContext, pad: ConsolePad, box: Pair<Int, Int>, share: Float): ImageRequest? {
    val pixels = padPixels[pad.name] ?: return null
    val (w, h) = padDecodeSize(pixels, box.first, box.second, share)
    return ImageRequest.Builder(context)
        .data(Res.getUri("drawable/menu_pad_${pad.name}.webp").toUri())
        .size(w, h).scale(Scale.FIT).precision(Precision.EXACT)
        .memoryCacheKey("$PAD_KEY${pad.name}:${w}x$h")
        .build()
}

@Composable
private fun boxPx(w: Dp, h: Dp): Pair<Int, Int> = with(LocalDensity.current) { w.roundToPx() to h.roundToPx() }

/**
 * The prefetch decodes under way, by memory-cache key, so a painter asking for a pad already being
 * decoded waits for that decode instead of starting a second one. Jobs only; the pictures live in the image loader.
 * Read in composition and written only by [PrefetchPads]' worker, which runs on the composition's thread.
 */
private val padsLoading = HashMap<String, Job>()

/**
 * [pad]'s picture for a box [boxW] × [boxH] it is drawn Fit in, decoded at [share] through the image loader: off the
 * main thread, kept in its bounded memory cache and released with it. A painter of its own for each pad, empty until
 * its picture lands, so a pad appears in place and a box never shows the console it showed before. A pad the prefetch
 * is decoding is waited for, not decoded twice. Nothing loads on a page out of view.
 */
@Composable
internal fun padPainter(pad: ConsolePad, boxW: Dp, boxH: Dp, share: Float): Painter {
    val context = LocalPlatformContext.current
    val loader = SingletonImageLoader.get(context)
    val box = boxPx(boxW, boxH)
    val inView = LocalPageView.current != PageView.HIDDEN
    return key(pad, box, share, inView) {
        val request = remember { if (inView) padRequest(context, pad, box, share) else null }
        val pending = remember { request?.memoryCacheKey?.let { padsLoading[it] }?.takeIf { it.isActive } }
        var waited by remember { mutableStateOf(pending == null) }
        if (!waited) LaunchedEffect(Unit) { pending?.join(); waited = true }
        rememberAsyncImagePainter(if (waited) request else null, loader, contentScale = ContentScale.Fit)
    }
}

private fun ImageLoader.holds(r: ImageRequest): Boolean = r.memoryCacheKey?.let { memoryCache?.get(MemoryCache.Key(it)) } != null

/** How one prefetch decode ended. */
internal enum class PadFetch {
    /** In the memory cache. */
    KEPT,
    /** The picture could not be decoded: not asked for again. */
    FAILED,
    /** Decoded, but the cache kept nothing (it holds none while the menu is hidden): decoding more would be wasted. */
    UNKEPT,
    /** Cancelled: its pad left the window. */
    DROPPED,
}

/** A prefetch decode's end: only an error from the loader counts as failed. */
internal fun padFetchOutcome(cancelled: Boolean, error: Boolean, kept: Boolean): PadFetch = when {
    cancelled -> PadFetch.DROPPED
    error -> PadFetch.FAILED
    kept -> PadFetch.KEPT
    else -> PadFetch.UNKEPT
}

/**
 * The next pad of [window] (nearest first) to decode ahead: the first neither [held] nor [failed], or none while
 * [stalled] (the last decode was dropped by a cache that keeps nothing, until the window changes or the menu shows).
 */
internal fun <K> padPrefetchNext(window: List<K>, held: (K) -> Boolean, failed: Set<K>, stalled: Boolean): K? =
    if (stalled) null else window.firstOrNull { it !in failed && !held(it) }

/**
 * Decodes the pads within [PAD_PREFETCH_REACH] of the selection [around] into the image loader's memory cache, for a box
 * [boxW] × [boxH] at [share], one at a time, nearest first, so a step finds the next one ready. Follows the selection:
 * a decode under way finishes while its pad is still wanted (in reach, or the selection's own) and is dropped only once
 * its pad leaves. Every step and every return to the screen looks again (a pad evicted meanwhile is decoded again);
 * nothing starts while the app is out of sight, and a decode the cache did not keep ([PadFetch.UNKEPT]) stops the rest
 * until then. Only these pads are ever decoded ahead: a console the list does not hold never is, nor any for a page that
 * is not the one showing.
 */
@Composable
internal fun PrefetchPads(pads: List<ConsolePad?>, around: () -> Int, boxW: Dp, boxH: Dp, share: Float) {
    if (LocalPageView.current != PageView.SHOWING) return
    val context = LocalPlatformContext.current
    val loader = SingletonImageLoader.get(context)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val box = boxPx(boxW, boxH)
    val at by rememberUpdatedState(around)   // the page may hand another selection's reader (a neighbour taking over)
    // Everything here, the worker's bookkeeping of [padsLoading] included, runs in this effect's coroutines, on the
    // composition's (main) thread, as the painters reading it do.
    LaunchedEffect(pads, box, share, context, loader, lifecycle) {
        if (pads.all { it == null }) return@LaunchedEffect
        var window = emptyList<ImageRequest>()
        val wake = MutableStateFlow(0)   // bumped on every step and every return to the screen: the worker looks again
        var loading: Pair<String, Job>? = null
        launch {
            snapshotFlow { at() }.collect { sel ->
                window = padPrefetchOrder(pads, sel, PAD_PREFETCH_REACH).mapNotNull { padRequest(context, it, box, share) }
                val own = pads.getOrNull(sel)?.let { padRequest(context, it, box, share) }?.memoryCacheKey
                loading?.let { (k, job) -> if (k != own && window.none { it.memoryCacheKey == k }) job.cancel() }
                wake.value++
            }
        }
        launch { lifecycle.currentStateFlow.collect { if (it.isAtLeast(Lifecycle.State.STARTED)) wake.value++ } }
        val failed = HashSet<String>()
        var stalled = false
        var seen = -1
        while (true) {
            val now = wake.value
            if (now != seen) { seen = now; stalled = false }
            val byKey = window.mapNotNull { r -> r.memoryCacheKey?.let { it to r } }.toMap()
            val k = padPrefetchNext(byKey.keys.toList(), { loader.holds(byKey.getValue(it)) }, failed, stalled)
            if (k == null) { wake.first { it != now }; continue }
            lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.STARTED) }
            if (wake.value != now) continue   // the window may have moved while out of sight
            val r = byKey.getValue(k)
            val job = async { try { loader.execute(r) } catch (e: CancellationException) { throw e } catch (e: Throwable) { null } }
            loading = k to job
            padsLoading[k] = job
            val result = try {
                job.await()
            } catch (e: CancellationException) {
                if (!isActive) throw e
                null   // dropped: its pad left the window
            } finally {
                if (padsLoading[k] === job) padsLoading.remove(k)
                loading = null
            }
            when (padFetchOutcome(cancelled = job.isCancelled, error = result == null || result is ErrorResult, kept = loader.holds(r))) {
                PadFetch.FAILED -> failed += k
                PadFetch.UNKEPT -> stalled = true
                PadFetch.KEPT, PadFetch.DROPPED -> {}
            }
        }
    }
}

/**
 * Drops every pad decode from the image loader's memory cache once, when a Consoles tab shows a layout that draws no
 * controller, so pads decoded for the last layout are not kept for one that never shows them. A pad still on screen
 * keeps its picture.
 */
@Composable
internal fun ReleasePads() {
    val loader = SingletonImageLoader.get(LocalPlatformContext.current)
    LaunchedEffect(loader) {
        val cache = loader.memoryCache ?: return@LaunchedEffect
        cache.keys.filter { it.key.startsWith(PAD_KEY) }.forEach { cache.remove(it) }
    }
}

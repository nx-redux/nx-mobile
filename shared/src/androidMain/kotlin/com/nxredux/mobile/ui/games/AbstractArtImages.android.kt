package com.nxredux.mobile.ui.games

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemClock
import coil3.ImageLoader
import coil3.Uri
import coil3.asImage
import coil3.decode.DecodeUtils
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import coil3.request.bitmapConfig
import coil3.request.maxBitmapSize
import coil3.size.pxOrElse
import com.nxredux.mobile.ui.ABSTRACT_H
import com.nxredux.mobile.ui.ABSTRACT_SCHEME
import com.nxredux.mobile.ui.ABSTRACT_W
import com.nxredux.mobile.ui.AbstractPlan
import com.nxredux.mobile.ui.ArtKeepQueue
import com.nxredux.mobile.ui.Hsla
import com.nxredux.mobile.ui.ICON_SHADOW_ALPHA
import com.nxredux.mobile.ui.PICK_A_GAME_ART_KEY
import com.nxredux.mobile.ui.abstractAccentOf
import com.nxredux.mobile.ui.abstractAppArtOf
import com.nxredux.mobile.ui.abstractAppSeed
import com.nxredux.mobile.ui.abstractPlan
import com.nxredux.mobile.ui.abstractRenderSize
import com.nxredux.mobile.ui.abstractSeed
import com.nxredux.mobile.ui.abstractSeedOf
import com.nxredux.mobile.ui.accentArtPlan
import com.nxredux.mobile.ui.iconPalette
import com.nxredux.mobile.ui.iconPlacement
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import java.io.File

/**
 * The bitmap's scale over the plan's [ABSTRACT_W] × [ABSTRACT_H] (512 × 384): drawn at 1024 × 768, so a full-screen
 * background (the List's, Backdrop's) stays smooth; every slot crops it to fill.
 */
private const val RENDER_SCALE = 2

/**
 * Render locks, striped by file: two slots asking for the same picture at once draw it once, while different pictures
 * (a grid filling in) draw in parallel. A stripe shared by two files only serialises them.
 */
private val renderLocks = Array(16) { Mutex() }

private fun renderLockOf(file: File): Mutex = renderLocks[Math.floorMod(file.path.hashCode(), renderLocks.size)]

/**
 * Where a picture first asked for small is drawn at full size and kept, after the small one is shown: off the request,
 * so the tile is not held up, by one worker, so a grid of new pictures never holds more than one full-size bitmap at
 * once, and only while the menu is in front ([keepQueue]): the work never competes with a game.
 */
private val keepScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** About two screens of tiles: the ones on screen now are worth keeping, older ones draw small again if shown again. */
private const val KEEP_PENDING_CAP = 24

/** A picture waiting to be kept: [file] drawn by [draw]. */
private class Keep(val file: File, val draw: (w: Int, h: Int) -> Bitmap)

/** Guarded by itself. */
private val keepQueue = ArtKeepQueue<String, Keep>(KEEP_PENDING_CAP)
private val keepWake = Channel<Unit>(Channel.CONFLATED)

/** The image loader the requests come through: its memory cache tells whether the menu is in front. */
@Volatile private var keepLoader: ImageLoader? = null

/**
 * Whether one of the app's screens is in front: the loader empties its memory cache to nothing on the system's "UI
 * hidden" memory signal ([com.nxredux.mobile.ui.pictureMemory]) and gives it back when a screen starts.
 */
private fun ImageLoader.inFront(): Boolean = (memoryCache?.maxSize ?: 0L) > 0L

private val keepWorker: Job by lazy {
    keepScope.launch {
        for (wake in keepWake) while (true) {
            val keep = synchronized(keepQueue) { keepQueue.take(keepLoader?.inFront() == true) } ?: break
            val (w, h) = renderSize()
            // A file that cannot be kept now (out of memory included) is drawn again by the next request that misses it.
            // Only a real cancellation ends the worker: nothing restarts it, so a stray CancellationException from a
            // draw is skipped like any other failure.
            try { keepArt(keep.file, w, h, keep.draw) } catch (e: Throwable) { if (e is CancellationException) ensureActive() }
        }
    }
}

/** Queues [file] to be drawn by [draw] and kept, while [loader]'s menu is in front. */
private fun queueKeep(file: File, loader: ImageLoader, draw: (w: Int, h: Int) -> Bitmap) {
    keepLoader = loader
    val queued = synchronized(keepQueue) { keepQueue.offer(file.path, Keep(file, draw), loader.inFront()) }
    if (queued) { keepWorker; keepWake.trySend(Unit) }
}

/**
 * The cached pictures' encoding: JPEG at the scraper's default quality ([com.nxredux.mobile.scraper.ArtCap]), as they
 * are opaque gradients and shapes: far cheaper to write than a 1024 × 768 PNG, and any decoder reads it.
 */
private const val ART_JPEG_QUALITY = 90
private const val ART_EXT = "jpg"

/**
 * An installed app's version, per package, for [ART_VERSION_TTL_MS]: the keyer asks per tile per frame on the main
 * thread, and a package manager call is a binder round trip. An updated app shows its new icon within the TTL.
 */
private val versionMemo = ExpiringMemo<String, String?>(ART_VERSION_TTL_MS) { SystemClock.elapsedRealtime() }
private const val ART_VERSION_TTL_MS = 30_000L

/** The palette's render of the icon, px square: the full adaptive icon (its layers composited, masked). */
private const val PALETTE_PX = 192

private object AbstractArtFetcherFactory : Fetcher.Factory<Uri> {
    override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
        if (data.scheme != ABSTRACT_SCHEME) return null
        abstractAppArtOf(data.toString())?.let { return AppArtFetcher(options, imageLoader, it.appId, it.icon) }
        abstractAccentOf(data.toString())?.let { return AccentArtFetcher(options, imageLoader, it) }
        val seed = abstractSeedOf(data.toString()) ?: return null
        return AbstractArtFetcher(options, imageLoader, seed)
    }
}

/**
 * The memory cache's key for an app's picture: its URL (the package and activity, and the icon-less form's query, so
 * the two forms never share an entry) and the installed version ([appVersion]), so an updated app's new icon draws a
 * new picture; "none" once uninstalled (the plain picture). Any other model: the default key.
 */
private object AbstractArtKeyer : Keyer<Uri> {
    override fun key(data: Uri, options: Options): String? {
        if (data.scheme != ABSTRACT_SCHEME) return null
        val appId = abstractAppArtOf(data.toString())?.appId ?: return null
        return "$data#" + (cachedAppVersion(options.context, packageOf(appId)) ?: "none")
    }
}

private fun hex(v: Int) = (v.toLong() and 0xFFFFFFFFL).toString(16).padStart(8, '0')

private fun renderSize() = (ABSTRACT_W * RENDER_SCALE).toInt() to (ABSTRACT_H * RENDER_SCALE).toInt()

/**
 * [file]'s picture for the request: read from disk once drawn, so the loader decodes it at the size asked as a
 * hardware bitmap like any picture. Missing, a request that takes the full render ([abstractRenderSize] null) draws it
 * by [draw] at full size, keeps it and reads it back; a smaller request is drawn at its own size and shown at once
 * (never a full-size bitmap shrunk for a tile), and the full-size file is drawn and kept behind it ([queueKeep]), so
 * the drawing happens once per picture and later requests only decode. [draw] takes the size to draw at.
 */
private suspend fun cachedArt(file: File, options: Options, loader: ImageLoader, draw: (w: Int, h: Int) -> Bitmap): FetchResult {
    if (file.isFile) return fileResult(file)
    val (w, h) = renderSize()
    val m = DecodeUtils.computeSizeMultiplier(
        w, h, options.size.width.pxOrElse { w }, options.size.height.pxOrElse { h }, options.scale, options.maxBitmapSize,
    )
    val small = abstractRenderSize(w, h, m)
    if (small == null) { keepArt(file, w, h, draw); return fileResult(file) }
    val result = smallResult(draw(small.first, small.second), options)
    queueKeep(file, loader, draw)
    return result
}

/**
 * [file] drawn by [draw] at [w] × [h] and kept, once (one at a time per file, through a temp file); the drawn bitmap
 * goes as soon as it is encoded.
 */
private suspend fun keepArt(file: File, w: Int, h: Int, draw: (w: Int, h: Int) -> Bitmap) {
    renderLockOf(file).withLock {
        if (file.isFile) return   // another request drew it while this one waited
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        val bmp = draw(w, h)
        try {
            tmp.outputStream().use { out -> check(bmp.compress(Bitmap.CompressFormat.JPEG, ART_JPEG_QUALITY, out)) { "abstract art: encode failed" } }
            if (!tmp.renameTo(file)) error("abstract art: could not keep $file")
        } catch (e: Throwable) { tmp.delete(); throw e } finally { bmp.recycle() }
    }
}

/** A picture drawn at a request's own size, as a hardware bitmap when the request allows one (nothing reads its pixels). */
private fun smallResult(drawn: Bitmap, options: Options): FetchResult {
    val shown = if (options.bitmapConfig == Bitmap.Config.HARDWARE) drawn.copy(Bitmap.Config.HARDWARE, false)?.also { drawn.recycle() } ?: drawn else drawn
    return ImageFetchResult(shown.asImage(), isSampled = true, dataSource = DataSource.MEMORY)
}

private fun fileResult(file: File): FetchResult =
    SourceFetchResult(ImageSource(file.toOkioPath(), FileSystem.SYSTEM), "image/jpeg", DataSource.DISK)

private suspend fun plainArt(options: Options, loader: ImageLoader, seed: Int): FetchResult {
    val (w, h) = renderSize()
    return cachedArt(File(options.context.cacheDir, "abstract/${hex(seed)}-${w}x$h.$ART_EXT"), options, loader) { dw, dh -> renderAbstract(abstractPlan(seed, dw.toDouble(), dh.toDouble())) }
}

private class AbstractArtFetcher(private val options: Options, private val loader: ImageLoader, private val seed: Int) : Fetcher {
    override suspend fun fetch(): FetchResult = plainArt(options, loader, seed)
}

/**
 * Home's "Pick a game" picture ([com.nxredux.mobile.ui.abstractAccentArtUrl]): the fixed seed's plan in [rgb]'s palette
 * ([accentArtPlan]: dark, the accent in its shapes), kept per colour (`accent-dark2-<seed>-<rrggbb>`).
 */
private class AccentArtFetcher(private val options: Options, private val loader: ImageLoader, private val rgb: Int) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val seed = abstractSeed(PICK_A_GAME_ART_KEY)
        val (w, h) = renderSize()
        // "dark2": this darkness's files, so a cache drawn by an earlier, lighter one is never shown
        val file = File(options.context.cacheDir, "abstract/accent-dark2-${hex(seed)}-${hex(rgb).takeLast(6)}-${w}x$h.$ART_EXT")
        return cachedArt(file, options, loader) { dw, dh -> renderAbstract(accentArtPlan(seed, rgb, dw.toDouble(), dh.toDouble())) }
    }
}

/**
 * An Android game's picture ([com.nxredux.mobile.ui.abstractAppArtUrl]): its seed's plan in its launcher icon's
 * palette ([iconPalette]) with the icon in the middle ([iconPlacement]), kept per installed version
 * (`app-<seed>-<id hash>-<version>`; an older version's file is dropped). [icon] false (the icon-less form, a list's
 * background): the same palette and plan without the icon, kept apart as `appbg-<seed>-<id hash>-<version>`. The app
 * gone or its icon failing: the seed's plain picture, never an error.
 */
private class AppArtFetcher(private val options: Options, private val loader: ImageLoader, private val appId: String, private val icon: Boolean) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val context = options.context
        val seed = abstractAppSeed(appId)
        val version = cachedAppVersion(context, packageOf(appId)) ?: return plainArt(options, loader, seed)
        val drawable = runCatching { appIcon(context, appId) }.getOrNull() ?: return plainArt(options, loader, seed)
        val (w, h) = renderSize()
        val prefix = (if (icon) "app-" else "appbg-") + "${hex(seed)}-${hex(abstractSeed(appId))}-"
        val file = File(context.cacheDir, "abstract/$prefix$version-${w}x$h.$ART_EXT")
        return try {
            val palette by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { appPalette(drawable) }   // read once, for the shown and the kept picture
            cachedArt(file, options, loader) { dw, dh -> renderAppArt(seed, drawable, palette, dw, dh, withIcon = icon) }.also {
                // Older versions' pictures only: a temp file is a keep under way
                file.parentFile?.listFiles { f -> f.name.startsWith(prefix) && f.name.endsWith(".$ART_EXT") && f.name != file.name }?.forEach { it.delete() }
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            plainArt(options, loader, seed)
        }
    }
}

/** An app id's package: the part before "/" (the id is `package/activity`). */
private fun packageOf(appId: String): String = appId.substringBefore('/')

/** [appVersion] through [versionMemo]. */
private fun cachedAppVersion(context: Context, pkg: String): String? =
    synchronized(versionMemo) { versionMemo.get(pkg) { appVersion(context, it) } }

/** The installed version of [pkg]: its version code and last update time, or null when it is not installed. */
private fun appVersion(context: Context, pkg: String): String? = runCatching {
    val info = context.packageManager.getPackageInfo(pkg, 0)
    @Suppress("DEPRECATION")
    val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
    "$code-${info.lastUpdateTime}"
}.getOrNull()

/** The activity's launcher icon (its app's when it has none), as the launcher shows it. */
private fun appIcon(context: Context, appId: String): Drawable {
    val pm = context.packageManager
    val parts = appId.split('/', limit = 2)
    if (parts.size == 2 && parts.all(String::isNotBlank)) {
        try { return pm.getActivityIcon(ComponentName(parts[0], parts[1])) } catch (_: PackageManager.NameNotFoundException) {}
    }
    return pm.getApplicationIcon(parts[0])
}

/** [icon] drawn into a [w] × [h] bitmap. */
private fun drawableBitmap(icon: Drawable, w: Int, h: Int): Bitmap =
    Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { icon.setBounds(0, 0, w, h); icon.draw(Canvas(it)) }

/** [icon]'s palette ([iconPalette]) from its [PALETTE_PX] render; null when it has no opaque pixel. */
private fun appPalette(icon: Drawable): List<Hsla>? {
    val small = drawableBitmap(icon, PALETTE_PX, PALETTE_PX)
    val pixels = IntArray(PALETTE_PX * PALETTE_PX).also { small.getPixels(it, 0, PALETTE_PX, 0, 0, PALETTE_PX, PALETTE_PX) }
    small.recycle()
    return iconPalette(pixels)
}

/**
 * The seed's plan in [icon]'s [palette] (the plain one when null), the icon centred with a soft shadow; [withIcon]
 * false: the palette's plan alone.
 */
private fun renderAppArt(seed: Int, icon: Drawable, palette: List<Hsla>?, w: Int, h: Int, withIcon: Boolean = true): Bitmap {
    val bmp = renderAbstract(abstractPlan(seed, w.toDouble(), h.toDouble(), palette))
    if (!withIcon) return bmp
    val iw = icon.intrinsicWidth.takeIf { it > 0 } ?: 1
    val ih = icon.intrinsicHeight.takeIf { it > 0 } ?: 1
    val at = iconPlacement(w.toDouble(), h.toDouble(), iw.toDouble(), ih.toDouble())
    val art = drawableBitmap(icon, at.width.toInt().coerceAtLeast(1), at.height.toInt().coerceAtLeast(1))
    val canvas = Canvas(bmp)
    val offset = IntArray(2)
    val shadow = art.extractAlpha(Paint().apply { maskFilter = BlurMaskFilter(at.shadowBlur.toFloat(), BlurMaskFilter.Blur.NORMAL) }, offset)
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ((ICON_SHADOW_ALPHA * 255).toInt() shl 24) }
    canvas.drawBitmap(shadow, (at.left + offset[0]).toFloat(), (at.top + at.shadowDy + offset[1]).toFloat(), shadowPaint)
    canvas.drawBitmap(art, at.left.toFloat(), at.top.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    shadow.recycle(); art.recycle()
    return bmp
}

/** [plan] on an ARGB bitmap: the linear ground through its stops, then each shape turned about its origin, anti-aliased. */
private fun renderAbstract(plan: AbstractPlan): Bitmap {
    val bmp = Bitmap.createBitmap(plan.w.toInt(), plan.h.toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val (x0, y0, x1, y1) = plan.groundLine()
    val n = plan.stops.size
    val ground = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            x0.toFloat(), y0.toFloat(), x1.toFloat(), y1.toFloat(),
            IntArray(n) { plan.stops[it].argb() }, FloatArray(n) { it / (n - 1f) }, Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, plan.w.toFloat(), plan.h.toFloat(), ground)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    for (s in plan.shapes) {
        paint.color = s.color.argb()
        canvas.save()
        canvas.translate(s.x.toFloat(), s.y.toFloat())
        canvas.rotate(s.rotation.toFloat())
        val hl = (s.length / 2).toFloat()
        val ht = (s.thickness / 2).toFloat()
        when (s.kind) {
            0 -> canvas.drawCircle(0f, 0f, s.radius.toFloat(), paint)
            1 -> canvas.drawRoundRect(-hl, -ht, hl, ht, s.corner.toFloat(), s.corner.toFloat(), paint)
            else -> canvas.drawRect(-hl, -ht, hl, ht, paint)
        }
        canvas.restore()
    }
    return bmp
}

internal actual fun abstractArtFetcher(): Fetcher.Factory<Uri> = AbstractArtFetcherFactory

internal actual fun abstractArtKeyer(): Keyer<Uri>? = AbstractArtKeyer

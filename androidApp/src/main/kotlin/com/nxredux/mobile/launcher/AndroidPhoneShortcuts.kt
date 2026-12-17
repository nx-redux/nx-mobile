package com.nxredux.mobile.launcher

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.nxredux.mobile.LaunchActivity
import com.nxredux.mobile.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.io.InputStream

/** The game path a phone shortcut carries to [LaunchActivity]. */
const val EXTRA_SHORTCUT_GAME = "com.nxredux.mobile.SHORTCUT_GAME"

/** The game path of a shortcut's launch ([action] VIEW with [extra]); null for every other launch. */
fun shortcutGame(action: String?, extra: String?): String? = extra?.takeIf { action == Intent.ACTION_VIEW && it.isNotEmpty() }

fun shortcutGame(intent: Intent?): String? = shortcutGame(intent?.action, intent?.getStringExtra(EXTRA_SHORTCUT_GAME))

/** [PhoneShortcuts] on Android's launcher. Every manager call is guarded: launchers throw under their rate limits. */
class AndroidPhoneShortcuts(context: Context, private val isHome: () -> Boolean) : PhoneShortcuts {
    private val ctx = context.applicationContext

    override fun canPin(): Boolean = !isHome() && runCatching { ShortcutManagerCompat.isRequestPinShortcutSupported(ctx) }.getOrDefault(false)

    override suspend fun pin(game: PhoneShortcut): Boolean {
        val info = info(game)
        return runCatching {
            ShortcutManagerCompat.updateShortcuts(ctx, listOf(info))   // one pinned already: its name and art follow
            ShortcutManagerCompat.requestPinShortcut(ctx, info, null)
        }.getOrDefault(false)
    }

    override suspend fun setRecents(games: List<PhoneShortcut>) {
        val max = runCatching { ShortcutManagerCompat.getMaxShortcutCountPerActivity(ctx) }.getOrDefault(PhoneShortcutRules.MAX_RECENTS)
        val infos = games.take(max).mapIndexed { i, g -> info(g, rank = i) }
        runCatching { ShortcutManagerCompat.setDynamicShortcuts(ctx, infos) }
    }

    override fun pinnedPaths(): List<String> =
        runCatching { ShortcutManagerCompat.getShortcuts(ctx, ShortcutManagerCompat.FLAG_MATCH_PINNED) }.getOrDefault(emptyList())
            .mapNotNull { PhoneShortcutRules.pathOf(it.id) }

    override fun setMissing(missing: List<String>, present: List<String>) {
        if (missing.isNotEmpty()) runCatching { ShortcutManagerCompat.disableShortcuts(ctx, missing.map(PhoneShortcutRules::idFor), "Game not found") }
        // Enabling needs the full shortcut again; the pinned ones still hold theirs.
        if (present.isNotEmpty()) runCatching {
            val ids = present.map(PhoneShortcutRules::idFor).toSet()
            val back = ShortcutManagerCompat.getShortcuts(ctx, ShortcutManagerCompat.FLAG_MATCH_PINNED).filter { it.id in ids && !it.isEnabled }
            if (back.isNotEmpty()) ShortcutManagerCompat.enableShortcuts(ctx, back)
        }
    }

    private suspend fun info(game: PhoneShortcut, rank: Int = 0): ShortcutInfoCompat {
        val intent = Intent(ctx, LaunchActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra(EXTRA_SHORTCUT_GAME, game.path)
        return ShortcutInfoCompat.Builder(ctx, PhoneShortcutRules.idFor(game.path))
            .setShortLabel(game.name).setLongLabel(game.name).setIntent(intent).setRank(rank).setIcon(icon(game.art))
            .build()
    }

    /** The game's box art cut square into an adaptive icon's safe zone; the app's icon without art (or when it can't be read). */
    private suspend fun icon(art: String?): IconCompat = withContext(Dispatchers.IO) {
        art?.let { ref -> runCatching { decodeSquare(ref) }.getOrNull() }
            ?.let(IconCompat::createWithAdaptiveBitmap)
            ?: IconCompat.createWithResource(ctx, R.mipmap.ic_launcher)
    }

    /** [ref] opened for reading: a library file path, a versioned file:// ref, or a storage (SAF) content:// document. */
    private fun open(ref: String): InputStream? {
        val uri = Uri.parse(ref)
        return when (uri.scheme) {
            ContentResolver.SCHEME_CONTENT -> ctx.contentResolver.openInputStream(uri)
            ContentResolver.SCHEME_FILE -> uri.path?.let(::FileInputStream)
            else -> FileInputStream(ref)
        }
    }

    private fun decodeSquare(ref: String): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(ref)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= ICON_PX) sample *= 2
        val src = open(ref)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return null
        val side = minOf(src.width, src.height)
        val crop = Rect((src.width - side) / 2, (src.height - side) / 2, (src.width + side) / 2, (src.height + side) / 2)
        // Adaptive icons mask to their inner two thirds: the art is drawn there, so no launcher shape cuts it.
        val inset = (ICON_PX * (1 - SAFE_ZONE) / 2).toInt()
        return Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888).also { out ->
            Canvas(out).apply {
                drawColor(Color.BLACK)
                drawBitmap(src, crop, Rect(inset, inset, ICON_PX - inset, ICON_PX - inset), null)
            }
            src.recycle()
        }
    }

    private companion object {
        const val ICON_PX = 432
        const val SAFE_ZONE = 0.66f
    }
}

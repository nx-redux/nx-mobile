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

/** The shortcut's game name and wheel logo, for the cover the menu draws while the game starts. */
const val EXTRA_SHORTCUT_NAME = "com.nxredux.mobile.SHORTCUT_NAME"
const val EXTRA_SHORTCUT_WHEEL = "com.nxredux.mobile.SHORTCUT_WHEEL"

/**
 * The game path of a shortcut's launch ([action] VIEW with [extra]); null for every other launch, and for a relaunch
 * [fromHistory] (Recents, or the app icon bringing back an emptied task), which replays the task's first intent.
 */
fun shortcutGame(action: String?, extra: String?, fromHistory: Boolean = false): String? =
    extra?.takeIf { action == Intent.ACTION_VIEW && it.isNotEmpty() && !fromHistory }

fun shortcutGame(intent: Intent?): String? = shortcutGame(
    intent?.action, intent?.getStringExtra(EXTRA_SHORTCUT_GAME),
    fromHistory = intent != null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0,
)

/** When a shortcut's game goes to the menu, and when its end takes the player back to the phone's home screen. */
object ShortcutReturn {
    /**
     * The game is passed on to a menu brought forward only when the menu itself is on top: starting the singleTask
     * menu closes whatever is above it (the skin editor, a picker, a game still starting).
     */
    fun forwards(menuOnTop: Boolean, gameAlive: Boolean): Boolean = menuOnTop && !gameAlive

    /** Back from the game: home only while the menu is still in front (no newer game covers it) and nothing needs reading. */
    fun leaves(leave: Boolean, inFront: Boolean, noticeShown: Boolean): Boolean = leave && inFront && !noticeShown

    /** The return stays armed unless the launch ended before the game ever covered the menu ([stopped] false). */
    fun keeps(leave: Boolean, launching: Boolean, stopped: Boolean): Boolean = leave && (!launching || stopped)

    /**
     * The menu is started afresh, with this launch's intent: there is no menu task, or a [shortcut]'s game meets an
     * empty one (Back finished the menu), which brought forward would replay its first intent instead.
     */
    fun startsFresh(hasTask: Boolean, taskEmpty: Boolean, shortcut: Boolean): Boolean = !hasTask || (shortcut && taskEmpty)

    /** The launch cover comes down when the menu is [back] from its game, once the runner had it ([launched]). */
    fun coverEnds(back: Boolean, launched: Boolean): Boolean = back && launched
}

/** [PhoneShortcuts] on Android's launcher. Every manager call is guarded: launchers throw under their rate limits. */
class AndroidPhoneShortcuts(context: Context, private val isHome: () -> Boolean) : PhoneShortcuts {
    private val ctx = context.applicationContext

    override fun canPin(): Boolean = !isHome() && runCatching { ShortcutManagerCompat.isRequestPinShortcutSupported(ctx) }.getOrDefault(false)

    override suspend fun pin(game: PhoneShortcut): Boolean {
        val info = info(game)
        return withContext(Dispatchers.IO) { runCatching {
            ShortcutManagerCompat.updateShortcuts(ctx, listOf(info))   // one pinned already: its name and art follow
            ShortcutManagerCompat.requestPinShortcut(ctx, info, null)
        }.getOrDefault(false) }
    }

    override suspend fun setRecents(games: List<PhoneShortcut>) {
        val max = withContext(Dispatchers.IO) { runCatching { ShortcutManagerCompat.getMaxShortcutCountPerActivity(ctx) }.getOrDefault(PhoneShortcutRules.MAX_RECENTS) }
        val infos = games.take(max).mapIndexed { i, g -> info(g, rank = i) }
        withContext(Dispatchers.IO) { runCatching { ShortcutManagerCompat.setDynamicShortcuts(ctx, infos) } }
    }

    override suspend fun pinnedPaths(): List<String> = withContext(Dispatchers.IO) {
        runCatching { ShortcutManagerCompat.getShortcuts(ctx, ShortcutManagerCompat.FLAG_MATCH_PINNED) }.getOrDefault(emptyList())
            .mapNotNull { PhoneShortcutRules.pathOf(it.id) }
    }

    override suspend fun setMissing(missing: List<String>, present: List<String>) = withContext(Dispatchers.IO) {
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
            .putExtra(EXTRA_SHORTCUT_NAME, game.name).apply { game.wheel?.let { putExtra(EXTRA_SHORTCUT_WHEEL, it) } }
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
        // A launcher shows an adaptive icon's inner two thirds (72 of 108 dp): the art fills that square, so only a
        // round mask's corners take any of it.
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

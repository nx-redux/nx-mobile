package com.nxredux.mobile.launcher

import android.app.ActivityOptions
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.provider.Settings
import android.util.DisplayMetrics
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.nxredux.mobile.ui.TopScreenAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Home through the disabled `.HomeAlias` (manifest) and ROLE_HOME; other apps through their LAUNCHER activity.
 * [requestRole] starts the role dialog for a result.
 */
class AndroidAppLauncher(private val activity: ComponentActivity, private val requestRole: (Intent) -> Unit) : AppLauncher {
    private val pm get() = activity.packageManager
    private val alias get() = ComponentName(activity.packageName, "com.nxredux.mobile.HomeAlias")

    override suspend fun installedApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val ouya = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(OUYA_GAME), 0).mapTo(HashSet()) { it.activityInfo.packageName }
        pm.queryIntentActivities(launcherIntent(), 0)
            .filter { it.activityInfo.packageName != activity.packageName }
            .map { ri ->
                val pkg = ri.activityInfo.packageName
                InstalledApp("$pkg/${ri.activityInfo.name}", ri.loadLabel(pm).toString(), game = isGame(ri.activityInfo.applicationInfo) || pkg in ouya)
            }
            .sortedBy { it.label.lowercase() }
    }

    /** The app declares itself a game: its category (API 26+), or the older `android:isGame` flag. */
    private fun isGame(app: ApplicationInfo): Boolean {
        @Suppress("DEPRECATION")
        val flagged = (app.flags and ApplicationInfo.FLAG_IS_GAME) != 0
        return app.category == ApplicationInfo.CATEGORY_GAME || flagged
    }

    override fun label(id: String): String? {
        val c = component(id) ?: return null
        val info = runCatching { pm.getActivityInfo(c, 0) }.getOrNull() ?: return null
        return info.takeIf { it.enabled && it.exported }?.loadLabel(pm)?.toString()
    }

    /** The activity's icon (its app's when it has none of its own), drawn at [ICON_PX] square: an adaptive icon comes with its mask. */
    override suspend fun icon(id: String): ImageBitmap? = withContext(Dispatchers.IO) {
        val c = component(id) ?: return@withContext null
        runCatching {
            val drawable = launcherIcon(c)
            val bitmap = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, ICON_PX, ICON_PX)
            drawable.draw(Canvas(bitmap))
            bitmap.asImageBitmap()
        }.getOrNull()
    }

    /**
     * The shape in [id]'s icon as its package ships it ([packagedIcon]), as [ICON_PX] of alpha (drawn tinted) framed by
     * [IconSilhouette]: its themed-icon layer (API 33+), else its foreground's own outline (white inside a coloured logo
     * cut out, [IconSilhouette.layerAlpha]), else what stands out from
     * the plate the icon is painted on. Null for a legacy icon, or one with no shape any of these finds.
     */
    override suspend fun silhouette(id: String): ImageBitmap? = withContext(Dispatchers.IO) {
        val c = component(id) ?: return@withContext null
        runCatching {
            val icon = (packagedIcon(c) ?: launcherIcon(c)) as? AdaptiveIconDrawable ?: return@runCatching null
            // Each tried only when the one before has no shape: drawing a layer is the cost here.
            val shapes = sequence {
                if (Build.VERSION.SDK_INT >= 33) icon.monochrome?.let { yield(alphaOf(layerPixels(it))) }
                icon.foreground?.let { yield(IconSilhouette.layerAlpha(layerPixels(it))) }
                IconSilhouette.contrastAlpha(layerPixels(icon.background, icon.foreground), SHAPE_PX)?.let { yield(it) }
            }
            val (alpha, frame) = shapes.firstNotNullOfOrNull { a -> IconSilhouette.frame(a, SHAPE_PX)?.let { a to it } } ?: return@runCatching null
            val shape = Bitmap.createBitmap(IntArray(alpha.size) { (alpha[it] shl 24) or 0xFFFFFF }, SHAPE_PX, SHAPE_PX, Bitmap.Config.ARGB_8888)
            // Alpha alone (a quarter of ARGB's memory): the tile tints it, and the drawer's icons stay cached for the session.
            val out = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ALPHA_8)
            val k = ICON_PX / frame.side
            val fit = Matrix().apply { setTranslate(-frame.x, -frame.y); postScale(k, k) }
            Canvas(out).drawBitmap(shape, fit, Paint(Paint.FILTER_BITMAP_FLAG))
            shape.recycle()
            out.asImageBitmap()
        }.getOrNull()
    }

    /**
     * [id]'s adaptive icon as its package ships it ([packagedIcon]), unmasked: both layers drawn whole at [ICON_PX], and
     * the colour along its background layer's edges (its [RIM_PX] outer pixels at [BACK_PX]), with whether that is
     * light ([appIconFillLight]). A background is often more than a colour (a clock's dial), so only its rim fills a tile.
     * Null for a legacy icon.
     */
    override suspend fun layers(id: String): AppIconLayers? = withContext(Dispatchers.IO) {
        val c = component(id) ?: return@withContext null
        runCatching {
            val icon = (packagedIcon(c) ?: launcherIcon(c)) as? AdaptiveIconDrawable ?: return@runCatching null
            val back = icon.background ?: return@runCatching null
            val art = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(art)
            for (layer in listOfNotNull(back, icon.foreground)) layer.run { setBounds(0, 0, ICON_PX, ICON_PX); draw(canvas) }
            val rim = Bitmap.createBitmap(BACK_PX, BACK_PX, Bitmap.Config.ARGB_8888)
            back.setBounds(0, 0, BACK_PX, BACK_PX)
            back.draw(Canvas(rim))
            val ground = rimColour(rim).also { rim.recycle() }
            AppIconLayers(art.asImageBitmap(), ground, appIconFillLight(ground))
        }.getOrNull()
    }

    /** [bitmap]'s average colour along its edges ([RIM_PX] deep), opaque: each pixel weighted by its alpha over black. */
    private fun rimColour(bitmap: Bitmap): Int {
        val w = bitmap.width; val h = bitmap.height
        val px = IntArray(w * h).also { bitmap.getPixels(it, 0, w, 0, 0, w, h) }
        var r = 0L; var g = 0L; var b = 0L; var n = 0L
        for (y in 0 until h) for (x in 0 until w) {
            if (x in RIM_PX until w - RIM_PX && y in RIM_PX until h - RIM_PX) continue
            val p = px[y * w + x]
            val a = p ushr 24
            r += (p shr 16 and 0xFF) * a; g += (p shr 8 and 0xFF) * a; b += (p and 0xFF) * a; n += 255
        }
        if (n == 0L) return 0xFF000000.toInt()
        return (0xFF shl 24) or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
    }

    private fun alphaOf(pixels: IntArray) = IntArray(pixels.size) { IconSilhouette.shapeAlpha(pixels[it] ushr 24) }

    /**
     * [layers] drawn in turn as an adaptive icon draws them, half as large again as the visible square, which shows
     * their middle: that square's [SHAPE_PX] pixels.
     */
    private fun layerPixels(vararg layers: Drawable?): IntArray {
        val bitmap = Bitmap.createBitmap(SHAPE_PX, SHAPE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        for (layer in layers) layer?.run { setBounds(-SHAPE_PX / 4, -SHAPE_PX / 4, SHAPE_PX + SHAPE_PX / 4, SHAPE_PX + SHAPE_PX / 4); draw(canvas) }
        return IntArray(SHAPE_PX * SHAPE_PX).also { bitmap.getPixels(it, 0, SHAPE_PX, 0, 0, SHAPE_PX, SHAPE_PX); bitmap.recycle() }
    }

    /**
     * [c]'s icon as its own package ships it, read from its resources: PackageManager's may be one the system or an
     * icon pack drew over it (One UI hands every icon back as a flat bitmap), with no layers left to find a shape in.
     * Null when it cannot be read.
     */
    private fun packagedIcon(c: ComponentName): Drawable? = runCatching {
        val info = pm.getActivityInfo(c, 0)
        val res = info.iconResource.takeIf { it != 0 } ?: info.applicationInfo.icon.takeIf { it != 0 } ?: return@runCatching null
        pm.getResourcesForApplication(info.applicationInfo).getDrawableForDensity(res, DisplayMetrics.DENSITY_XXXHIGH, null)
    }.getOrNull()

    private fun launcherIcon(c: ComponentName) = runCatching { pm.getActivityIcon(c) }.getOrElse { pm.getApplicationIcon(c.packageName) }

    /**
     * Dual mode's top screen, where an app opens ([topScreenDisplay], set by MainActivity): another display's id, this
     * activity's own, or null outside dual mode (launch as usual).
     */
    var topDisplay: () -> Int? = { null }

    /**
     * In dual mode on the top screen ([launchRoute]): on this activity's display with the launch display named (an app
     * still on the other display moves here); on another display through a [TopScreenHost], falling back to the normal
     * launch when that display takes no activity. With another app already on the top screen, on this activity's display
     * the same way, and remembered as the bottom app.
     */
    override fun launch(id: String): Boolean {
        val c = component(id) ?: return false
        val app = appIntent(c)
        val top = topDisplay()
        val own = activity.currentDisplayId()
        val route = launchRoute(top, own, held = TopScreenHost.active, isTopApp = id == TopScreenHost.topApp)
        if (route == LaunchRoute.HOST && pm.resolveActivity(app, 0) != null && TopScreenHost.start(activity, app, id, top!!, own)) return true
        if (!startOnOwn(app, usual = route == LaunchRoute.USUAL)) return false
        if (route == LaunchRoute.BOTTOM) TopScreenHost.noteBottomApp(id)
        return true
    }

    /** [app] on this activity's display (or wherever it opens, when [usual]); false when it cannot be started. */
    private fun startOnOwn(app: Intent, usual: Boolean = false): Boolean = try {
        activity.startActivity(app, if (usual) null else ActivityOptions.makeBasic().setLaunchDisplayId(activity.currentDisplayId()).toBundle())
        true
    } catch (e: ActivityNotFoundException) { false } catch (e: SecurityException) { false }

    private fun appIntent(c: ComponentName) =
        launcherIntent().setComponent(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)

    /**
     * Carries out a main-menu [action] on the apps held on the two screens, in the order close, top, bottom. Returns the
     * label of the app that could not be opened (the rest of the action is dropped), else null; nothing happens when the
     * apps it needs are not held. With the top free the bottom app opens on [topDisplay] ([actionDisplay]); with no
     * such display it could not be opened. An app moved down or swapped down is remembered as the bottom app; only a
     * closed top app has its sound stopped ([ActionPlan.quiets]).
     */
    fun topScreenAction(action: TopScreenAction): String? {
        val plan = actionPlan(action, TopScreenHost.topApp, TopScreenHost.bottomApp) ?: return null
        val own = activity.currentDisplayId()
        // Read before the close, which ends [TopScreenHost.active].
        val display = actionDisplay(TopScreenHost.active, TopScreenHost.heldDisplay, topDisplay(), own)
            ?: return plan.toTop?.let { label(it) ?: "the app" }
        if (plan.close) TopScreenHost.reclaim(activity, quiet = plan.quiets)
        plan.toTop?.let { id ->
            val app = component(id)?.let(::appIntent)
            if (app == null || pm.resolveActivity(app, 0) == null || !TopScreenHost.start(activity, app, id, display, own)) return label(id) ?: "the app"
        }
        plan.toBottom?.let { id ->
            val app = component(id)?.let(::appIntent)
            if (app == null || !startOnOwn(app)) return label(id) ?: "the app"
            TopScreenHost.noteBottomApp(id)
        }
        return null
    }

    override fun isHome(): Boolean =
        if (Build.VERSION.SDK_INT >= 29) activity.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)
        else pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == activity.packageName

    override fun setHome(on: Boolean) {
        val state = if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        pm.setComponentEnabledSetting(alias, state, PackageManager.DONT_KILL_APP)
        if (on && Build.VERSION.SDK_INT >= 29) {
            val roles = activity.getSystemService(RoleManager::class.java)
            if (roles.isRoleAvailable(RoleManager.ROLE_HOME) && !roles.isRoleHeld(RoleManager.ROLE_HOME)) { requestRole(roles.createRequestRoleIntent(RoleManager.ROLE_HOME)); return }
        }
        // Below API 29 (or no role service): Android's own home chooser. Off while still home: let the user pick the old launcher.
        if (on != isHome()) openHomeSettings()
    }

    /**
     * API 26-28 only (29+ answers through the role dialog): [setHome] on left the alias enabled and opened Android's
     * home settings; back without this app picked, the alias goes off again. True when it was turned off.
     */
    fun dropAliasIfNotHome(): Boolean {
        if (Build.VERSION.SDK_INT >= 29) return false
        if (pm.getComponentEnabledSetting(alias) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED || isHome()) return false
        pm.setComponentEnabledSetting(alias, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        return true
    }

    private fun openHomeSettings() {
        try { activity.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
        catch (e: ActivityNotFoundException) { runCatching { activity.startActivity(Intent(Settings.ACTION_SETTINGS)) } }   // no home page: the main Settings, else nothing
    }

    private fun launcherIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

    private fun component(id: String): ComponentName? =
        id.split('/', limit = 2).takeIf { it.size == 2 && it.all(String::isNotBlank) }?.let { ComponentName(it[0], it[1]) }

    private companion object {
        const val OUYA_GAME = "tv.ouya.intent.category.GAME"   // an OUYA-era game activity: a game even without the category or flag
        const val ICON_PX = 192   // sharp at the menu tiles' 48-60 dp tool icons on a 3x screen; Home's large faint one scales it up
        const val BACK_PX = 64    // a background layer drawn to read its rim's colour
        const val RIM_PX = 4      // its rim, a sixteenth of it: the part of the layer a launcher's mask always cuts off
        const val SHAPE_PX = 288  // the visible square a silhouette is cut from: its logo, about two thirds of it, still fills ICON_PX
    }
}

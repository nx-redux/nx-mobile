package com.nxredux.mobile.widgets

import android.app.ActivityOptions
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import androidx.core.os.bundleOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.util.Collections
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Fixed: the system keys this app's widgets on it. */
internal const val WIDGET_HOST_ID = 0x4E58

/** The request code of a setup screen started through the host; below the result registry's own codes. */
const val WIDGET_SETUP_REQUEST = 0x4E58

/**
 * The Widgets page's widgets through Android's widget service. The host and the manager are made on first use, so a
 * Widgets page left off makes neither. [bind] shows Android's allow prompt for an intent and answers whether it was
 * allowed; [setup] starts a widget's setup screen for its result and answers whether it was OK (each throws when its
 * screen cannot be started that way); [stored] tells whether an id is on the page's stored list; launchable apps are
 * found as [com.nxredux.mobile.launcher.AndroidAppLauncher] lists them (`package/activity`).
 */
class AndroidWidgetHost(
    private val activity: ComponentActivity,
    private val bind: (Intent, (Boolean) -> Unit) -> Unit,
    private val setup: (Intent, (Boolean) -> Unit) -> Unit,
    private val stored: (Int) -> Boolean,
) : WidgetHost {
    private val hostLazy = lazy { AppWidgetHost(activity.applicationContext, WIDGET_HOST_ID) }
    private val host by hostLazy
    private val manager by lazy { AppWidgetManager.getInstance(activity.applicationContext) }
    private var listening = false
    private val adding = PendingWidgetAdd { id -> runCatching { host.deleteAppWidgetId(id) } }
    /** The providers [providers] last listed, by [WidgetProvider.provider], for [preview]. */
    @Volatile private var listed: Map<String, AppWidgetProviderInfo> = emptyMap()
    private val apps = Collections.synchronizedMap(HashMap<String, String?>())   // package to its launchable app, [appOf]

    init {
        // The process died during an add (the allow prompt or setup up): its id is freed, nobody waits for it any more.
        // One the page holds was kept after all (a stale saved state): never freed.
        activity.savedStateRegistry.consumeRestoredStateForKey(PENDING_KEY)?.getInt(PENDING_KEY, 0)?.takeIf { it != 0 && !stored(it) }
            ?.let { id -> runCatching { host.deleteAppWidgetId(id) } }
    }

    override suspend fun providers(): List<WidgetProvider> = withContext(Dispatchers.IO) {
        apps.clear()
        val pm = activity.packageManager
        val density = activity.resources.displayMetrics.density
        val infos = manager.installedProviders.associateBy { it.provider.flattenToString() }
        listed = infos
        val appLabels = HashMap<String, String>()
        infos.map { (provider, info) ->
            val app = info.provider.packageName
            WidgetProvider(
                provider, app,
                appLabel = appLabels.getOrPut(app) { runCatching { pm.getApplicationLabel(pm.getApplicationInfo(app, 0)).toString() }.getOrDefault(app) },
                label = runCatching { info.loadLabel(pm) }.getOrNull() ?: info.provider.className,
                minWidthDp = info.minWidth / density, minHeightDp = info.minHeight / density,
                cellsWide = if (Build.VERSION.SDK_INT >= 31) info.targetCellWidth else 0,
                cellsHigh = if (Build.VERSION.SDK_INT >= 31) info.targetCellHeight else 0,
            )
        }.sortedWith(compareBy({ it.appLabel.lowercase() }, { it.label.lowercase() }))
    }

    /** The widget's preview picture, or its icon (its app's when it has none) for a widget with none. */
    override suspend fun preview(provider: String): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val info = listed[provider] ?: manager.installedProviders.firstOrNull { it.provider.flattenToString() == provider } ?: return@runCatching null
            (info.loadPreviewImage(activity, 0) ?: info.loadIcon(activity, 0))?.toImage()
        }.getOrNull()
    }

    /**
     * Allocate, bind (Android's allow prompt when it is not yet allowed), then the widget's setup screen when it has
     * one. [onDone] is answered once, on the main thread; every way but kept frees the id first.
     */
    override fun add(provider: String, onDone: (Int?) -> Unit) {
        val component = ComponentName.unflattenFromString(provider)
        if (adding.busy || component == null) { onDone(null); return }
        val id = runCatching { host.allocateAppWidgetId() }.getOrElse { onDone(null); return }
        adding.begin(id, onDone)
        // Each try holds only platform calls: a throw from [onDone] is never taken for a failed add.
        val allowed = try {
            watchAdd(id)
            manager.bindAppWidgetIdIfAllowed(id, component)
        } catch (e: RuntimeException) {
            return end(id) { adding.failed(id) }
        }
        if (allowed) return bound(id)
        val ask = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, component)
        try {
            bind(ask) { ok -> if (ok) bound(id) else end(id) { adding.failed(id) } }
        } catch (e: RuntimeException) {
            end(id) { adding.failed(id) }
        }
    }

    /**
     * Widget [id] is bound: kept at once (no setup screen, or one it marks optional), or when its setup screen answers
     * OK; any other answer frees it.
     */
    private fun bound(id: Int) {
        if (adding.id != id) return
        val info = try { manager.getAppWidgetInfo(id) } catch (e: RuntimeException) { null } ?: return end(id) { adding.failed(id) }
        val configure = info.configure
        if (configure == null || setupOptional(info)) return end(id) { adding.kept(id) }
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).setComponent(configure).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        try {
            setup(intent) { ok -> end(id) { if (ok) adding.kept(id) else adding.failed(id) } }
        } catch (e: SecurityException) {
            setupThroughHost(id)
        } catch (e: ActivityNotFoundException) {
            setupThroughHost(id)
        } catch (e: RuntimeException) {
            end(id) { adding.failed(id) }
        }
    }

    private fun setupOptional(info: AppWidgetProviderInfo): Boolean =
        Build.VERSION.SDK_INT >= 31 && (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0

    /**
     * A setup screen only the system may start (not exported): through the host, its answer reaching [onSetupResult].
     * When the menu comes back with none (the screen never answered), the widget is kept if the system still has it
     * bound, freed if not.
     */
    private fun setupThroughHost(id: Int) {
        try {
            val wait = HostSetupWait { ok ->
                end(id) { if (ok ?: runCatching { manager.getAppWidgetInfo(id) != null }.getOrDefault(false)) adding.kept(id) else adding.failed(id) }
            }
            val back = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> wait.left()
                    Lifecycle.Event.ON_RESUME -> if (wait.resumed()) activity.window.decorView.post { wait.noResult() }
                    else -> Unit
                }
            }
            hostSetup = wait
            setupWatch = back
            activity.lifecycle.addObserver(back)
            host.startAppWidgetConfigureActivityForResult(activity, id, 0, WIDGET_SETUP_REQUEST, setupStartOptions())
        } catch (e: RuntimeException) {
            end(id) { adding.failed(id) }
        }
    }

    /** From Android 14 the system starts the setup screen for this app only when it opts in. */
    private fun setupStartOptions(): Bundle? = when {
        Build.VERSION.SDK_INT >= 36 -> ActivityOptions.makeBasic()
            .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE).toBundle()
        // The only opt-in Android 14 and 15 know.
        Build.VERSION.SDK_INT >= 34 -> ActivityOptions.makeBasic()
            .setPendingIntentBackgroundActivityStartMode(@Suppress("DEPRECATION") ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle()
        else -> null
    }

    /** The answer of a setup screen started through the host ([WIDGET_SETUP_REQUEST]); one no add waits for does nothing. */
    fun onSetupResult(ok: Boolean) { hostSetup?.result(ok) }

    /** While an add is under way: its id is kept in the activity's saved state, and freed if the activity goes. */
    private fun watchAdd(id: Int) {
        activity.savedStateRegistry.registerSavedStateProvider(PENDING_KEY) { bundleOf(PENDING_KEY to id) }
        activity.lifecycle.addObserver(gone)
    }

    private val gone = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_DESTROY) adding.id?.let { id -> end(id) { adding.abandon() } } }
    private var setupWatch: LifecycleEventObserver? = null
    private var hostSetup: HostSetupWait? = null

    /** The add of [id] has its watchers let go of, then [finish] ends it (answering may start the next); a late word for an add already over does nothing. */
    private inline fun end(id: Int, finish: () -> Unit) {
        if (adding.id != id) return
        setupWatch?.let { activity.lifecycle.removeObserver(it) }
        setupWatch = null
        hostSetup = null
        activity.lifecycle.removeObserver(gone)
        activity.savedStateRegistry.unregisterSavedStateProvider(PENDING_KEY)
        finish()
    }

    override fun remove(id: Int) { runCatching { host.deleteAppWidgetId(id) } }

    override fun boundIds(): List<Int> = runCatching { host.appWidgetIds.toList() }.getOrDefault(emptyList())

    override fun known(id: Int): Boolean = runCatching { manager.getAppWidgetInfo(id) != null }.getOrDefault(true)

    override fun appOf(provider: String): String? {
        val pkg = ComponentName.unflattenFromString(provider)?.packageName ?: return null
        if (apps.containsKey(pkg)) return apps[pkg]
        val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg)
        val app = runCatching { activity.packageManager.queryIntentActivities(launch, 0).firstOrNull() }.getOrNull()
            ?.activityInfo?.takeIf { it.packageName != activity.packageName }?.let { "${it.packageName}/${it.name}" }
        apps[pkg] = app
        return app
    }

    /**
     * Never makes the host to stop it; both ways only act on a change. A start the system refuses (its pending updates
     * too large to send) leaves it not listening, so the next start tries again; a refused stop (in onStop) is let go.
     */
    override fun setListening(on: Boolean) {
        if (on == listening || (!on && !hostLazy.isInitialized())) return
        if (on) {
            apps.clear()
            listening = runCatching { host.startListening() }.isSuccess
        } else {
            listening = false
            runCatching { host.stopListening() }
        }
    }

    /** The widget's own view (its loading or error view while its app has none to give), told its size when that changes. */
    @Composable
    override fun Widget(id: Int, widthDp: Float, heightDp: Float, modifier: Modifier) {
        key(id) {
            val info = remember { runCatching { manager.getAppWidgetInfo(id) }.getOrNull() }
            val sent = remember { floatArrayOf(-1f, -1f) }
            val pad = remember { IntArray(2) }   // Android's own padding, top and bottom
            AndroidView(
                factory = { host.createView(activity, id, info).also { pad[0] = it.paddingTop; pad[1] = it.paddingBottom } },
                modifier = modifier,
                update = { view -> if (sent[0] != widthDp || sent[1] != heightDp) { sent[0] = widthDp; sent[1] = heightDp; view.sendSize(widthDp, heightDp, pad) } },
            )
        }
    }

    /**
     * The room inside the view's padding is what the widget gets to fill. One row goes without [pad] (top, bottom): what
     * it leaves of a cell cuts a search bar.
     */
    private fun AppWidgetHostView.sendSize(widthDp: Float, heightDp: Float, pad: IntArray) {
        val oneRow = heightDp <= WIDGET_CELL
        setPadding(paddingLeft, if (oneRow) 0 else pad[0], paddingRight, if (oneRow) 0 else pad[1])
        val options = Bundle()
        val density = resources.displayMetrics.density
        widgetSizeOptions(widthDp - (paddingLeft + paddingRight) / density, heightDp - (paddingTop + paddingBottom) / density).forEach { (key, value) -> options.putInt(key, value) }
        runCatching { updateAppWidgetOptions(options) }
    }

    /** Drawn no larger than [PREVIEW_PX] on its long side: the picker shows dozens. */
    private fun Drawable.toImage(): ImageBitmap {
        val w = intrinsicWidth.coerceAtLeast(1)
        val h = intrinsicHeight.coerceAtLeast(1)
        val k = minOf(1f, PREVIEW_PX.toFloat() / maxOf(w, h))
        return toBitmap((w * k).roundToInt().coerceAtLeast(1), (h * k).roundToInt().coerceAtLeast(1)).asImageBitmap()
    }

    private companion object {
        const val PENDING_KEY = "nx_widget_add"
        const val PREVIEW_PX = 512
    }
}

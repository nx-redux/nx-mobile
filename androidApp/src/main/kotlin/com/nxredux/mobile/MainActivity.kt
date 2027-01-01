package com.nxredux.mobile

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.database.ContentObserver
import android.hardware.input.InputManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.Settings
import android.view.Display
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.window.layout.WindowMetricsCalculator
import com.nxredux.mobile.achievements.AchievementsService
import com.nxredux.mobile.bios.AndroidBiosIntake
import com.nxredux.mobile.gametime.GameTimeService
import com.nxredux.mobile.gametime.LazyGameTimeData
import com.nxredux.mobile.gpudriver.AndroidGpuDriverStore
import com.nxredux.mobile.gpudriver.GpuDriverCrashSettle
import com.nxredux.mobile.kids.AndroidKids
import com.nxredux.mobile.kids.KidsController
import com.nxredux.mobile.launcher.AndroidAppLauncher
import com.nxredux.mobile.launcher.AndroidPhoneShortcuts
import com.nxredux.mobile.launcher.EXTRA_KEEP_PLACE
import com.nxredux.mobile.launcher.EXTRA_SHORTCUT_GAME
import com.nxredux.mobile.launcher.EXTRA_SHORTCUT_NAME
import com.nxredux.mobile.launcher.EXTRA_SHORTCUT_WHEEL
import com.nxredux.mobile.launcher.LastLabel
import com.nxredux.mobile.launcher.ShortcutReturn
import com.nxredux.mobile.launcher.TopScreenCover
import com.nxredux.mobile.launcher.TopScreenHost
import com.nxredux.mobile.launcher.TopScreenTaken
import com.nxredux.mobile.launcher.currentDisplayId
import com.nxredux.mobile.launcher.hideTaskFromRecents
import com.nxredux.mobile.launcher.homeClearsTop
import com.nxredux.mobile.launcher.releasesTop
import com.nxredux.mobile.launcher.secondScreenKnown
import com.nxredux.mobile.launcher.shortcutGame
import com.nxredux.mobile.launcher.topScreenDisplay
import com.nxredux.mobile.layout.ScreenClass
import com.nxredux.mobile.netplay.AndroidNetplay
import com.nxredux.mobile.netplay.NetplaySessionDir
import com.nxredux.mobile.netplay.usb.UsbCables
import com.nxredux.mobile.runner.AndroidEmulatorConfigStore
import com.nxredux.mobile.runner.AndroidMicAccess
import com.nxredux.mobile.runner.AndroidUserDataStore
import com.nxredux.mobile.runner.ArcadeSetsAsset
import com.nxredux.mobile.runner.Archives
import com.nxredux.mobile.runner.AssetCoreOptionSource
import com.nxredux.mobile.runner.BiosImport
import com.nxredux.mobile.runner.BottomScreen
import com.nxredux.mobile.runner.CARE_TICK_MS
import com.nxredux.mobile.runner.CareLayer
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.CoreHangNotice
import com.nxredux.mobile.runner.DualScreen
import com.nxredux.mobile.runner.DualScreenConsole
import com.nxredux.mobile.runner.GameExitCheck
import com.nxredux.mobile.runner.LaunchRecords
import com.nxredux.mobile.runner.LibretroRunner
import com.nxredux.mobile.runner.LiveGameStore
import com.nxredux.mobile.runner.NaomiSetsAsset
import com.nxredux.mobile.runner.NdsRenderer
import com.nxredux.mobile.runner.NxStorage
import com.nxredux.mobile.runner.Overlays
import com.nxredux.mobile.runner.PadKeymap
import com.nxredux.mobile.runner.PadSkinPack
import com.nxredux.mobile.runner.Posture
import com.nxredux.mobile.runner.PostureTracker
import com.nxredux.mobile.runner.RomCache
import com.nxredux.mobile.runner.ScreenCare
import com.nxredux.mobile.runner.SecondScreenPresentation
import com.nxredux.mobile.runner.SecondScreens
import com.nxredux.mobile.runner.Shaders
import com.nxredux.mobile.runner.SwitcherFirstFrame
import com.nxredux.mobile.runner.SwitcherHandOverHub
import com.nxredux.mobile.runner.SystemButtonKeys
import com.nxredux.mobile.runner.SystemFiles
import com.nxredux.mobile.runner.goImmersive
import com.nxredux.mobile.runner.playRumblePreview
import com.nxredux.mobile.runner.windowShape
import com.nxredux.mobile.scraper.AndroidArtStores
import com.nxredux.mobile.scraper.ArtworkHost
import com.nxredux.mobile.scraper.ArtworkService
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.settings.AndroidDeviceInfo
import com.nxredux.mobile.settings.FolderPicker
import com.nxredux.mobile.shortcuts.HatKeys
import com.nxredux.mobile.skinlayout.SkinLayoutActivity
import com.nxredux.mobile.storage.AndroidAllFilesAccess
import com.nxredux.mobile.storage.AndroidGameDataRenamer
import com.nxredux.mobile.storage.AndroidHomeLocator
import com.nxredux.mobile.storage.AndroidLibraryIndexStore
import com.nxredux.mobile.storage.AndroidLocalFiles
import com.nxredux.mobile.storage.AndroidPrivateFiles
import com.nxredux.mobile.storage.AndroidRomsSources
import com.nxredux.mobile.storage.AndroidSaveTransfer
import com.nxredux.mobile.storage.AndroidSidecarStore
import com.nxredux.mobile.storage.AutoSlotGate
import com.nxredux.mobile.storage.DataRoot
import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.storage.LibchdrSectors
import com.nxredux.mobile.storage.LinkRomCaches
import com.nxredux.mobile.storage.NotificationAccess
import com.nxredux.mobile.storage.RecentsRecorder
import com.nxredux.mobile.storage.SafTree
import com.nxredux.mobile.storage.uri
import com.nxredux.mobile.sync.DeviceSyncs
import com.nxredux.mobile.test.NxTestApp
import com.nxredux.mobile.tools.CheatDbService
import com.nxredux.mobile.ui.App
import com.nxredux.mobile.ui.AppDeps
import com.nxredux.mobile.ui.AppState
import com.nxredux.mobile.ui.FilePickMode
import com.nxredux.mobile.ui.GAME_STALL_MS
import com.nxredux.mobile.ui.HOME_NOT_WRITABLE
import com.nxredux.mobile.ui.LaunchCover
import com.nxredux.mobile.ui.LaunchCoverLayer
import com.nxredux.mobile.ui.MenuTopScreen
import com.nxredux.mobile.ui.OnboardingStep
import com.nxredux.mobile.ui.PictureHolders
import com.nxredux.mobile.ui.Screen
import com.nxredux.mobile.ui.SkinEditRequest
import com.nxredux.mobile.ui.SkinEditorLauncher
import com.nxredux.mobile.ui.components.LocalRestingBars
import com.nxredux.mobile.ui.games.DecodeUrgency
import com.nxredux.mobile.ui.ingame.BottomScreenButton
import com.nxredux.mobile.ui.isMainMenu
import com.nxredux.mobile.ui.pad.AxisDirections
import com.nxredux.mobile.ui.pad.InputRouter
import com.nxredux.mobile.ui.pad.LocalFoldInWindow
import com.nxredux.mobile.ui.pad.LocalPosture
import com.nxredux.mobile.ui.pad.LocalSkinPacks
import com.nxredux.mobile.ui.pad.PadEvent
import com.nxredux.mobile.ui.pad.SkinPackSlot
import com.nxredux.mobile.ui.pad.SkinPackSource
import com.nxredux.mobile.ui.promptOnSecondWindow
import com.nxredux.mobile.ui.theme.NxTheme
import com.nxredux.mobile.ui.theme.nxColorsFor
import com.nxredux.mobile.update.AppUpdates
import com.nxredux.mobile.widgets.AndroidWidgetHost
import com.nxredux.mobile.widgets.WIDGET_SETUP_REQUEST
import com.nxredux.mobile.widgets.WidgetList
import com.swordfish.libretrodroid.NxLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.concurrent.thread
import java.lang.ref.WeakReference
import java.util.concurrent.Executors

class MainActivity : ComponentActivity(), FolderPicker {

    private lateinit var settings: AndroidAppSettings
    private lateinit var state: AppState
    private lateinit var kids: KidsController
    /** While resumed: Parent mode's 5 minutes without menu input are counted ([KidsController.tick]). */
    private var kidsTick: Job? = null
    /** This instance's menu notice for Kids Mode's warning ([AndroidKids.menuWarning]), set while resumed. */
    private val kidsWarning: () -> Unit = { if (::state.isInitialized) state.kidsShowWarning() }
    private lateinit var router: InputRouter
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // The hardware hat and left stick as held directions, with matching Down/Up pairs for the router.
    private val axes = AxisDirections { pad(it) }
    private val captureHat = HatKeys()   // the hat as d-pad keys for press to bind ([captureKey])

    // The top refresh rate while buttons (or, on Android 11-14, a finger) drive the menu; FrameRateBoost has the why.
    private val frameRateBoost by lazy { FrameRateBoost(this) }

    /**
     * The pad skin's boards decoded ahead of a rotation or a fold: one thread at background priority, so the menu's
     * frames come first and one board decodes at a time.
     */
    private val skinDecoderLazy = lazy {
        Executors.newSingleThreadExecutor { r ->
            Thread({ skinDecoderTid = Process.myTid(); Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND); r.run() }, "menu-skin").apply { isDaemon = true }
        }
    }
    private val skinDecoder by skinDecoderLazy
    @Volatile private var skinDecoderTid = 0

    /** A frame waiting on the decoder's board: the decoder runs at the display's priority until it is done. */
    private val skinDecodeUrgency = object : DecodeUrgency {
        override fun raise() = skinDecoderPriority(Process.THREAD_PRIORITY_DISPLAY)
        override fun lower() = skinDecoderPriority(Process.THREAD_PRIORITY_BACKGROUND)
    }

    private fun skinDecoderPriority(priority: Int) {
        val tid = skinDecoderTid
        if (tid != 0) runCatching { Process.setThreadPriority(tid, priority) }
    }

    /** The pad skin pack the menu draws (Appearance → Pad skin), read from the assets; another pack replaces it and its queue stops. */
    private val menuSkinPacks = SkinPackSlot<SkinPackSource>(onDrop = { it.pictures.prefetch(emptySet()) }) { id ->
        PadSkinPack.builtIn(this, id)?.toSource(skinDecoder, skinDecodeUrgency)
    }
    private fun menuSkinPack(id: String): SkinPackSource? = menuSkinPacks[id]
    // The boards decoded ahead and never drawn go with the other pictures once the menu is hidden; onStart's resume decodes them again.
    private val releaseSkinBoards: () -> Unit = { menuSkinPacks.kept?.pictures?.release() }
    // One name per activity: Home and the drawer can both be alive, each with boards of its own.
    private val menuSkinHolder = "menu-skin-${System.identityHashCode(this)}"

    /** Whether the window has a fold in it, from the window manager (null until it reports): a flip's or a book's boards. */
    private val foldInWindow = mutableStateOf<Boolean?>(null)

    /** Every pad event (keys, the hat and stick, the on-screen pad) on its way to the router. */
    private fun pad(event: PadEvent) {
        frameRateBoost.onPad(event)
        router.onEvent(event)
    }

    private val inputManager: InputManager? by lazy { getSystemService(InputManager::class.java) }
    /** Auto-rotate switched (the quick settings tile leaves the menu in front): Button layout's rows follow at once. */
    private val rotationObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) { if (::state.isInitialized) state.onRotationChanged() }
    }
    private val inputDeviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) {}
        override fun onInputDeviceChanged(deviceId: Int) {}
        // A controller unplugged mid-hold can never send its own Up, so release the hat: Ups for whatever the hat or
        // stick holds, its direction forgotten.
        override fun onInputDeviceRemoved(deviceId: Int) { axes.release() }
    }

    private val pickHomeTree = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            takeHomeGrant(uri)?.let { problem -> state.showError(problem); return@registerForActivityResult }
            state.setHome(ContentRef(uri.toString()))   // AppState checks overlap, saves, releases the old grant and rescans the library
        }
    }

    // Settings → Library → Saves → Export / Import ([AndroidSaveTransfer]).
    private var zipCreated: ((Uri?) -> Unit)? = null
    private val createZip = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        zipCreated?.invoke(uri); zipCreated = null
    }
    private var zipOpened: ((Uri?) -> Unit)? = null
    // Any file type, opening in the home folder: Samsung's picker listed nothing (search too) under a zip MIME filter;
    // AndroidSaveTransfer checks the picked file is a zip.
    private val openZip = registerForActivityResult(object : ActivityResultContracts.OpenDocument() {
        override fun createIntent(context: Context, input: Array<String>): Intent = super.createIntent(context, input).apply {
            homeDocument()?.let { putExtra(DocumentsContract.EXTRA_INITIAL_URI, it) }
        }
    }) { uri -> zipOpened?.invoke(uri); zipOpened = null }

    /** The home folder's own document, for a picker's starting place; null without a home (or for a file home). */
    private fun homeDocument(): Uri? = settings.treeRef?.takeIf { !FileRefs.isFile(it) }?.let { ref ->
        runCatching { ref.uri.let { DocumentsContract.buildDocumentUriUsingTree(it, DocumentsContract.getTreeDocumentId(it)) } }.getOrNull()
    }
    private var folderOpened: ((Uri?) -> Unit)? = null
    private val openFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> folderOpened?.invoke(uri); folderOpened = null }

    private var filesOpened: ((List<Uri>) -> Unit)? = null
    private val openFiles = registerForActivityResult(object : ActivityResultContracts.OpenMultipleDocuments() {
        override fun createIntent(context: Context, input: Array<String>): Intent = super.createIntent(context, input).apply {
            homeDocument()?.let { putExtra(DocumentsContract.EXTRA_INITIAL_URI, it) }
        }
    }) { uris -> filesOpened?.invoke(uris); filesOpened = null }

    /** With All files access the app's list-style picker answers (a file ref); else Android's (a content ref). */
    private val savePickers = object : AndroidSaveTransfer.Pickers {
        private fun asRef(onRef: (ContentRef?) -> Unit): (Uri?) -> Unit = { uri -> onRef(uri?.let { ContentRef(it.toString()) }) }
        override fun createZip(suggestedName: String, onRef: (ContentRef?) -> Unit) {
            if (allFiles.granted()) return state.pickFile(FilePickMode.Export(suggestedName), onRef)
            zipCreated = asRef(onRef); createZip.launch(suggestedName)
        }
        override fun openZip(onRef: (ContentRef?) -> Unit) {
            if (allFiles.granted()) return state.pickFile(FilePickMode.ImportZip, onRef)
            zipOpened = asRef(onRef); openZip.launch(arrayOf("*/*"))
        }
        override fun openFolder(onRef: (ContentRef?) -> Unit) {
            if (allFiles.granted()) return state.pickFile(FilePickMode.ImportFolder, onRef)
            folderOpened = asRef(onRef); openFolder.launch(initialUri)
        }
        // Android's picker in every build: the app's own picker picks one file at a time.
        override fun openFiles(onRefs: (List<ContentRef>) -> Unit) {
            filesOpened = { uris -> onRefs(uris.map { ContentRef(it.toString()) }) }; openFiles.launch(arrayOf("*/*"))
        }
    }

    private val pickExtraTree = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            takeGrant(uri)?.let { e -> state.showError("Could not keep access to that folder: ${e.message ?: e::class.simpleName}"); return@registerForActivityResult }
            state.addExtra(ContentRef(uri.toString()))   // AppState checks overlap, assigns the id, saves and rescans the library
        }
    }

    /**
     * The home must take writes (saves, badges, fingerprints and the handheld's own files live there): a folder that
     * says it takes no new files is refused before any grant is kept, and only a read+write grant will do. The message
     * to show, or null on success.
     */
    private fun takeHomeGrant(uri: Uri): String? {
        if (SafTree(contentResolver).takesNewFiles(uri) == false) return HOME_NOT_WRITABLE
        return runCatching { contentResolver.takePersistableUriPermission(uri, SafTree.RW) }.exceptionOrNull()?.let { HOME_NOT_WRITABLE }
    }

    /**
     * An extra folder only lends ROMs: read+write when the provider offers it (external storage does); read-only
     * otherwise. Returns the failure when neither grant could be taken (the caller then saves nothing), null on success.
     */
    private fun takeGrant(uri: Uri): Throwable? =
        runCatching { contentResolver.takePersistableUriPermission(uri, SafTree.RW) }
            .recoverCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            .exceptionOrNull()

    private val allFiles by lazy { AndroidAllFilesAccess(this) }   // the setup step, the Settings row and the pickers ask it
    private val secondScreens by lazy { SecondScreens(this) }   // onboarding's Bottom screen step asks it
    /** The Bottom screen step's button on the built-in second screen ([syncBottomScreenPrompt]); null while not shown. */
    private var bottomScreenPrompt: SecondScreenPresentation? = null
    /** The main menu's window on the second display ([syncMenuScreen]): the top screen, or the menu itself; null while not shown. */
    private var menuScreen: SecondScreenPresentation? = null

    // Settings → System → Screen care: the menu's tabs, titles and hints move by a dp now and then on both screens. No
    // dim: the menu never holds the screen on, so Android's timeout already turns an idle menu off.
    private var mainCare: CareLayer? = null
    private val care = ScreenCare(android.os.SystemClock::uptimeMillis, { listOfNotNull(mainCare, menuScreen?.careLayer) }, {})
    private var careTicker: Job? = null
    /** The open prompt is drawn on the second display ([syncMenuScreen]): NX's keyboard always types it. */
    private var promptOnSecond = false
    /** A failed [showMenuScreen] looks again shortly ([retryMenuScreen]): the game's own window may still be on the display. */
    private val menuRetry = Runnable { menuRetryPending = false; syncMenuScreen() }
    private var menuRetryPending = false
    private var menuRetries = 0
    /** [menuScreen] has the menu ([App]) and this window the top screen ([MenuTopScreen]); read by both contents. */
    private val menuOnSecond = mutableStateOf(false)
    /** A game is starting ([LibretroRunner.beforeLaunch]): the second display stays clear for it until the menu resumes. */
    private var launching = false
    /**
     * This window's screen class, for Emulator Settings' DS and 3DS layout rows: read on the main thread (here and on
     * every configuration change), since the pages are built off it.
     */
    @Volatile private var windowScreenClass: ScreenClass? = null
    /** This window's size in px (width to height), for Emulator Settings' DS 3D scales: read with [windowScreenClass]. */
    @Volatile private var windowPx: Pair<Int, Int>? = null
    private var inFront = false
    private lateinit var launcher: AndroidAppLauncher
    /**
     * The ROLE_HOME dialog: whatever the answer, the Launcher page re-reads the state. Without the role (declined, or
     * "Don't ask again" answering at once with no dialog shown) a notice says where to set the home app instead.
     */
    private val requestHomeRole = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (isFinishing) return@registerForActivityResult   // already handed over to the home instance, which reads the state itself
        if (launcher.isHome()) { if (!handOverToHome()) state.onLauncherChanged(); return@registerForActivityResult }
        launcher.setHome(false)   // not home, so no settings open
        launcher.offerHomeAgain()   // still listed in Android's Default home app
        state.onHomeRoleRefused()
    }

    /**
     * The Widgets page's allow prompt for binding a widget ([AndroidWidgetHost]); [widgetBound] answers it. A prompt
     * answered after this instance was re-created finds no one waiting: the host freed its widget when the old one went.
     */
    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        widgetBound?.also { widgetBound = null }?.invoke(r.resultCode == RESULT_OK)
    }
    private var widgetBound: ((Boolean) -> Unit)? = null
    /** Throws as the launch does: the host then frees the widget. */
    private fun askWidgetBind(intent: Intent, onResult: (Boolean) -> Unit) {
        widgetBound = onResult
        try { bindWidget.launch(intent) } catch (e: RuntimeException) { widgetBound = null; throw e }
    }
    /**
     * A widget's setup screen for its result ([AndroidWidgetHost]); [widgetSetUp] answers it (after a re-creation no one
     * is waiting, as for [bindWidget]).
     */
    private val setUpWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        widgetSetUp?.also { widgetSetUp = null }?.invoke(r.resultCode == RESULT_OK)
    }
    private var widgetSetUp: ((Boolean) -> Unit)? = null
    /** Throws as the launch does: the host then starts the screen its own way. */
    private fun askWidgetSetup(intent: Intent, onResult: (Boolean) -> Unit) {
        widgetSetUp = onResult
        try { setUpWidget.launch(intent) } catch (e: RuntimeException) { widgetSetUp = null; throw e }
    }
    /** Null on a device without app widgets: no Widgets page there. */
    private var widgets: AndroidWidgetHost? = null

    /** A widget setup screen started through the widget host answers only here: the platform has no other way to report it. */
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == WIDGET_SETUP_REQUEST) widgets?.onSetupResult(resultCode == RESULT_OK)
    }

    /** This instance was started or re-delivered as the home screen (a HOME intent); a drawer launch can make a second instance that is not. */
    private var asHome = false

    /**
     * While this app is the home app only the home task's instance lives: Android keeps home and standard tasks apart, so
     * singleTask cannot merge a drawer (or notification) launch into it, and two AppStates would compete for the
     * process's services. A non-home instance starts the home one and finishes. True when it did; never as home.
     * The role can outlive the HOME alias (launcher mode just turned off, no other home picked yet): then the intent
     * resolves to nothing, and this instance carries on as a normal one.
     */
    private fun handOverToHome(): Boolean {
        if (asHome || isFinishing || !launcher.isHome()) return false
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { startActivity(home) }.isFailure) return false
        finishAndRemoveTask()   // its task held only this instance: no empty NX Redux card stays in Recents
        return true
    }

    /**
     * The other half of [handOverToHome], for a drawer instance that never comes back to run it: when the role dialog
     * is accepted, Android starts the home instance itself and the drawer one only stops, its result held until a start
     * that never comes. A home instance closes every non-home one.
     */
    private fun closeOtherInstances() {
        live.mapNotNull { it.get() }.filter { it !== this && !it.asHome && !it.isFinishing }.forEach { it.finish() }
    }

    /** USB Cable netplay: Android's one-time VPN consent (the cable's IP runs over a VPN that owns 10.99.0.0/30 only). */
    private val vpnConsent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        UsbCables.get(this).onConsent(r.resultCode == RESULT_OK)
    }

    /** Appearance → Button layout's editor; the menu re-reads the tweaks when it returns, saved or not. */
    private val skinLayoutEditor = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { state.onSkinLayoutEdited() }

    /** Artwork fetch and achievement download progress are notifications; the permission is asked when the first starts (the job runs either way). */
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (::state.isInitialized) state.onAllFilesAccessChanged()   // setup's Permissions page shows the answer
    }
    private val needNotificationPermission: () -> Unit = {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) runCatching { askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
    }

    /** Settings → Library → Microphone access: Android's prompt; the row follows on resume (and now). */
    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (::state.isInitialized) state.onAllFilesAccessChanged()
    }
    private val micAccess = AndroidMicAccess(this, askedInGame = { settings.micAsked }) { runCatching { askMic.launch(android.Manifest.permission.RECORD_AUDIO) } }

    /** Setup's Permissions page: the notification permission on Android 13+, asked through [askNotifications]. */
    private val notificationAccess: NotificationAccess? = if (android.os.Build.VERSION.SDK_INT < 33) null else object : NotificationAccess {
        override fun granted() = checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        override fun request() { runCatching { askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS) } }
    }

    /** This instance's VPN consent launcher on the cable, let go of in [onDestroy] while still the cable's. */
    private var usbConsent: ((Intent) -> Unit)? = null

    /** This instance's AppState as the artwork host, let go of in [onDestroy] (the service outlives this activity). */
    private var artworkHost: ArtworkHost? = null

    /**
     * This instance's Device Sync permission hook, let go of in [onDestroy] while still [DeviceSyncs]' (the controller
     * outlives this activity). The platform may call it from an IO thread, so it hops to the UI thread. (Screen-on is
     * the companion's [syncScreenOn], for every live instance.)
     */
    private val syncNotifications: () -> Unit = { runOnUiThread { needNotificationPermission() } }

    /** Start the picker at the primary volume so the user lands somewhere pickable. */
    private val initialUri: Uri = DocumentsContract.buildDocumentUri(SafTree.EXTERNAL_STORAGE, "primary:")

    override fun onCreate(savedInstanceState: Bundle?) {
        val firstFrame = SwitcherFirstFrame(SystemClock.uptimeMillis())
        installSplashScreen()   // before super.onCreate: swaps Theme.NxMobile.Starting for Theme.NxMobile
            .setKeepOnScreenCondition { firstFrame.waits(SwitcherHandOverHub.requests.value != null, SystemClock.uptimeMillis()) }
        super.onCreate(savedInstanceState)
        live += WeakReference(this)
        asHome = intent.hasCategory(Intent.CATEGORY_HOME)
        launcher = AndroidAppLauncher(this) { requestHomeRole.launch(it) }
        if (handOverToHome()) return   // nothing built: onStart/onStop never run for an activity finished in onCreate
        PictureHolders.register(menuSkinHolder, releaseSkinBoards)
        ContextCompat.registerReceiver(this, launchStarted, IntentFilter(LaunchRecords.action(this)), ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(this, packagesChanged, IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REMOVED); addDataScheme("package")
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(this, storageMounted, IntentFilter(Intent.ACTION_MEDIA_MOUNTED).apply { addDataScheme("file") },
            ContextCompat.RECEIVER_NOT_EXPORTED)
        readWindow()
        if (asHome) { closeOtherInstances(); hideTaskFromRecents() }
        thread(name = "nx-temp-sweep") {
            NxStorage.sweepTemps(this)
            // A netplay session copy left by a killed game (a process's first start only; never under a live game process).
            NetplaySessionDir.sweepOnce(filesDir) { LiveGameStore.alive(this) }
        }
        if (savedInstanceState == null) {   // once per launch, not per rotation; archive extractions and real-path copies
            val app = applicationContext
            thread(name = "nx-rom-cache-sweep") { RomCache.sweep(app) }
            thread(name = "nx-art-option-trim") { com.nxredux.mobile.scraper.AndroidArtOptionCache(app).trim() }
        }
        thread(name = "nx-overlays") { Overlays.extractBundled(this) }
        thread(name = "nx-shaders") { Shaders.extractBundled(this) }
        // The bundled system files (BIOS, PPSSPP's flash0 ...) after an update, here rather than inside the first game's
        // start; a game started meanwhile waits on SystemFiles' lock for this copy to finish.
        applicationContext.let { app -> thread(name = "nx-system-files") { SystemFiles.ensure(app) } }
        settings = AndroidAppSettings(this)
        kids = AndroidKids.get(this)   // the process's one: the alarms and the screen on/off hook share its Parent mode
        // Launcher mode (this instance is the home task's): games get their own task; otherwise they share this one.
        val runner = LibretroRunner(this) { asHome }
        // GameActivity takes the display; nothing stays behind the game. An app on the top screen stays there for a
        // one-screen game (watch while playing); a DS/3DS/Wii U game needs both screens, so the menu takes it back for good.
        runner.beforeLaunch = { session ->
            launching = true
            leaveAfterGame = session.fromShortcut && !(asHome && launcher.isHome())   // asHome outlives the home role
            TopScreenTaken.consume(this)
            val tag = session.systemTag
            val leave = TopScreenHost.heldDisplay.takeIf { TopScreenHost.active && !DualScreenConsole.appliesTo(tag) }
            if (leave != null || !TopScreenHost.reclaim(this)) syncMenuScreen()
            leave
        }
        runner.launchFailed = { launching = false; leaveAfterGame = false; state.endLaunchCover(); state.onGameNotShown(); syncMenuScreen() }   // no game after all: the menu's second screen comes back
        val indexStore = AndroidLibraryIndexStore(this)
        val glesVersion = getSystemService(ActivityManager::class.java).deviceConfigurationInfo.reqGlEsVersion
        // An import refuses while a sync runs; a sync refuses while an import runs (both write saves).
        val saveTransfer = AndroidSaveTransfer(this, savePickers, { runner.gameScreenAlive }, syncing = { DeviceSyncs.current()?.running == true })
        val biosIntake = AndroidBiosIntake(this, savePickers, syncing = { DeviceSyncs.current()?.running == true })
        DeviceSyncs.screenOn = syncScreenOn
        DeviceSyncs.onNeedNotificationPermission = syncNotifications
        if (packageManager.hasSystemFeature(PackageManager.FEATURE_APP_WIDGETS)) widgets = AndroidWidgetHost(this, ::askWidgetBind, ::askWidgetSetup, stored = { id -> WidgetList.decode(settings.widgetList).any { it.id == id } })
        state = AppState(
            AppDeps(
                settings,
                AndroidRomsSources.of(this),
                runner,
                this,
                AutoSlotGate(AndroidUserDataStore(this)) { settings.saveOnQuit },
                cheatDb = CheatDbService.controller(this),
                achievements = AchievementsService.controller(this, settings, indexStore),
                sidecarStore = AndroidSidecarStore(this),
                indexStore = indexStore,
                appInfo = AndroidDeviceInfo.appInfo(this),
                deviceName = { AndroidDeviceInfo.deviceName(applicationContext) },
                deviceGpu = AndroidDeviceInfo::gpu,
                copyText = { AndroidDeviceInfo.copyText(applicationContext, it) },
                openUrl = ::openLink,
                recents = processRecents(),
                arcadeSets = { ArcadeSetsAsset.get(applicationContext) },
                naomiSets = { NaomiSetsAsset.get(applicationContext) },
                coreOptions = AssetCoreOptionSource(assets),
                emulatorConfigs = AndroidEmulatorConfigStore { DataRoot.of(this) },
                coreDefaults = { id -> if (id == NdsRenderer.CORE_ID_MELONDSDS) NdsRenderer.defaults(glesVersion) else emptyMap() },
                gameTime = LazyGameTimeData { withContext(Dispatchers.IO) { GameTimeService.data(this@MainActivity) } },
                gameDataRenamer = AndroidGameDataRenamer(this),
                topFacts = AndroidTopFacts(this, AndroidRomsSources.of(this)),
                now = System::currentTimeMillis,
                // The process's one controller; each AppState becomes its host (index writes stay in AppState).
                artwork = { host -> artworkHost = host; ArtworkService.controller(this, host) },
                privateFiles = AndroidPrivateFiles(this),
                launcher = launcher,
                phoneShortcuts = AndroidPhoneShortcuts(this) { launcher.isHome() },
                androidArtStore = AndroidArtStores.of(this),
                rumblePreview = { playRumblePreview(applicationContext, it) },
                netplay = AndroidNetplay(this) { DataRoot.of(this) }.also { np ->
                    np.screenOn = { on -> runOnUiThread { keepScreenOn(on) } }
                },
                skinEditor = object : SkinEditorLauncher {
                    override fun open(request: SkinEditRequest, title: String) = skinLayoutEditor.launch(SkinLayoutActivity.intent(this@MainActivity, request, title))
                },
                screenClass = { windowScreenClass },
                windowPx = { windowPx },
                screenRotates = { Settings.System.getInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) != 0 },
                ps2BiosFiles = { BiosImport.binFiles(applicationContext, AndroidHomeLocator(applicationContext).current(), "PS2") },
                n3dsDownloadPlay = true,
                ndsDownloadPlay = true,
                saveTransfer = saveTransfer,
                biosIntake = biosIntake,
                deviceSync = DeviceSyncs.get(this),
                updater = AppUpdates.get(this),
                chdSectors = LibchdrSectors(contentResolver),
                allFilesAccess = allFiles,
                notificationAccess = notificationAccess,
                micAccess = micAccess,
                linkRomCache = LinkRomCaches.get(this),
                downloadPlayData = com.nxredux.mobile.storage.AndroidDownloadPlayData(this),
                localFiles = AndroidLocalFiles(AndroidLocalFiles.deviceVolumes(applicationContext)),
                homeFolderName = if (packageName.endsWith(".dev")) "NXReduxDev" else "NXRedux",
                archiveHead = { ref, name, exts, max -> withContext(Dispatchers.IO) { Archives.head(applicationContext, ref, name, exts, max) } },
                builtInSecondScreen = { secondScreens.builtInNow() != null },
                connectedPads = { SystemButtonKeys.connected(this) },
                homes = AndroidHomeLocator(this),
                switcherReturns = LaunchRecords.of(this),
                switcherHandOver = SwitcherHandOverHub,
                ownKeyboard = true,
                pasteText = { AndroidDeviceInfo.clipboardText(applicationContext) },
                promptOnSecondDisplay = { promptOnSecond },
                log = { NxLog.i("NXAPP", it) },
                // Settings → Emulation → GPU driver: its zip comes through Save import's picker.
                gpuDrivers = AndroidGpuDriverStore(this) { onRef -> savePickers.openZip(onRef) },
                widgets = widgets,
            ),
            scope,
            kids,
        )
        if (BuildConfig.TEST_HOOKS) NxTestApp.state = state
        if (savedInstanceState == null) takeShortcutGame(intent)   // a phone shortcut's cold start
        scope.launch {
            state.launchCover.collectLatest { cover ->
                if (cover?.launched != true) return@collectLatest
                val then = stops
                delay(GAME_STALL_MS)
                if (stops == then) state.endLaunchCover()
            }
        }
        // Settings shows the dual-screen rows only with a second screen. Only while started: stop() clears `current`, which is not a removal.
        scope.launch {
            secondScreens.current.collect {
                if (inFront) state.onSecondScreenChanged(it != null)
                syncMenuScreen()
            }
        }
        usbConsent = { consent: Intent ->
            runOnUiThread { runCatching { vpnConsent.launch(consent) }.onFailure { UsbCables.get(this).onConsent(false) } }
        }.also { UsbCables.get(this).askConsent = it }
        ArtworkService.onNeedNotificationPermission = needNotificationPermission
        AchievementsService.onNeedNotificationPermission = needNotificationPermission
        // A held direction's repeats are flagged: LEFT / RIGHT switch main menu tabs on a fresh press only. A held
        // shoulder repeats too, for the lists' jumps by letter (AppState drops its repeats anywhere else). Text prompts
        // (context menu, RetroAchievements) take their buttons in AppState too: A confirms the draft, B cancels.
        // SELECT + START is MENU here (the context menu on a pad with no MENU button); alone each acts on its release.
        router = InputRouter(
            scope, onPress = { state.onButton(it) }, onRepeat = { state.onButton(it, repeat = true) }, menuChord = true,
            onLayoutStep = { state.stepLayout(it) }, repeatShoulders = true,
        )
        // Same inset behaviour on every API level; App pads for the bars, only the modal pads for the IME.
        // Dark bar style: the app is always dark, so the bar icons stay light even when the system is in light mode.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        window.goImmersive()   // full screen like a game: the bars hidden, a swipe from the edge shows them for a moment
        setContent {
            // As the home screen, Back on the main menu stays: there is nothing under a launcher. Another instance (the
            // drawer's, in its own task) still closes.
            BackHandler(enabled = true) { if (!state.back() && !(asHome && launcher.isHome())) finish() }
            // One App at a time: with the menu on the second display ([syncMenuScreen]) this window has the top screen.
            // This window's root gets the insets unconsumed: the pages may pad for the bars at rest ([LocalRestingBars]).
            CompositionLocalProvider(LocalPosture provides posture.value, LocalFoldInWindow provides foldInWindow.value, LocalRestingBars provides true, LocalSkinPacks provides ::menuSkinPack) {
                Box {
                    if (menuOnSecond.value) MenuTopScreen(state) else KeyboardWithoutPage { App(state, ::pad, keyboard = true) }
                    // A phone shortcut's game on its way: the menu stays hidden behind it ([AppState.launchCover]).
                    state.launchCover.collectAsState().value?.let { cover ->
                        NxTheme(remember { nxColorsFor(settings.accent, settings.secondaryAccent) }) { LaunchCoverLayer(cover) }
                    }
                }
            }
        }
        keepKeyFocus()
        mainCare = CareLayer(findViewById(android.R.id.content))
        collectPosture()
        // Dual mode: apps open on the top screen; one there takes our window on that display down until it leaves.
        launcher.topDisplay = ::appTopDisplay
        TopScreenHost.onChange = topScreenChanged
        state.topScreenAction = launcher::topScreenAction
        // Every screen change, Settings → Second screen and Bottom screen included (their rows change with them).
        scope.launch { state.screen.collect { syncSecondScreen() } }
    }

    /**
     * Where an app opens ([AndroidAppLauncher.topDisplay]): in dual mode the display without the menu; else null. An app
     * on the top screen counts as dual mode (a game list turns it off meanwhile, [syncMenuScreen]).
     */
    private fun appTopDisplay(): Int? {
        val second = secondScreens.current.value
        val dual = state.displayDualMenu.value || TopScreenHost.active   // the skin's two screens: an app opens here
        return topScreenDisplay(dual, second != null && menuOnSecondFor(second), currentDisplayId(), second?.displayId)
    }

    /** The second display's one owner: onboarding's prompt while its step shows, else the main menu's screen. */
    private fun syncSecondScreen() {
        syncBottomScreenPrompt()
        syncMenuScreen()
    }

    /**
     * Onboarding's Bottom screen step: its "This is the bottom screen" button on the built-in second screen too, while the
     * step shows and the app is in front; a tap there picks that screen. Gone with the step, or when the app stops.
     */
    private fun syncBottomScreenPrompt() {
        val onStep = ::state.isInitialized && (state.screen.value as? Screen.Onboarding)?.step == OnboardingStep.BOTTOM_SCREEN
        val display = if (onStep && inFront) secondScreens.builtInNow() else null
        if (bottomScreenPrompt?.display?.displayId == display?.displayId) return
        bottomScreenPrompt?.dismiss()
        bottomScreenPrompt = null
        if (display == null) return
        hideMenuScreen()   // the prompt owns the display while it shows
        val prompt = SecondScreenPresentation(this, display)
        val colors = nxColorsFor(settings.accent, settings.secondaryAccent)
        prompt.theme = { content -> NxTheme(colors) { content() } }
        prompt.showPanel { BottomScreenButton { state.onboardingBottomScreenOnSecond() } }
        // The system dismisses it itself when the display's metrics change: forget it, and show it again if still wanted.
        prompt.setOnDismissListener {
            if (bottomScreenPrompt !== prompt) return@setOnDismissListener   // syncBottomScreenPrompt's own dismiss
            bottomScreenPrompt = null
            window.decorView.post { syncSecondScreen() }
        }
        // The display may have gone meanwhile: the step still works from the main screen.
        runCatching { prompt.show() }.onSuccess { bottomScreenPrompt = prompt }
            .onFailure { NxLog.w("NXAPP", "bottom screen prompt: ${it.message}") }
    }

    /** The held apps' labels for [syncMenuScreen]'s menu actions. */
    private val topLabel by lazy { LastLabel(launcher::label) }
    private val bottomLabel by lazy { LastLabel(launcher::label) }

    /**
     * The main menu on both screens while the app is in front with Settings → Second screen on, a second display there and
     * no onboarding prompt on it ([AppState.onDualMenu]). The bottom screen (Settings → Bottom screen, else the shapes, as
     * a game's [DualScreen.pictureOn]) has the menu, the other the top screen: usually this window keeps [App] and the
     * presentation shows [MenuTopScreen]; with the menu on the second display the two swap ([menuOnSecond]). Gone while an
     * app opened on the top screen runs there ([TopScreenHost.active]: the presentation would cover it) or the app stops
     * (a game starting keeps it until then). Dual mode follows the window: on only once it is shown (a failed show leaves the menu
     * whole on this screen), kept through [launching] so the game's fade in stays, and through an app on top so the main menu
     * keeps its shape; any other screen then has dual mode off, so a game list keeps its achievements panel here (the
     * top screen's details would sit behind the app).
     * That display gone or Second screen off lets go of the app on top and of the remembered bottom app
     * ([TopScreenHost.release], [releasesTop]) and of every cover there ([TopScreenCover.letGo]), held app or not; only
     * as read while [secondScreens] watches ([secondScreenKnown]).
     */
    private fun syncMenuScreen() {
        if (!::state.isInitialized) return
        val display = secondScreens.current.value
        val active = inFront && settings.secondScreen && display != null && bottomScreenPrompt == null
        val known = secondScreenKnown(inFront, secondScreens.watching)
        if (releasesTop(known, settings.secondScreen, display?.displayId, TopScreenHost.active, TopScreenHost.heldDisplay)) TopScreenHost.release(this)
        if (known) TopScreenCover.letGo(this, settings.secondScreen, display?.displayId)
        val appOnTop = TopScreenHost.active
        state.onScreenApps(
            top = (TopScreenHost.topApp?.let(topLabel::of) ?: "the app").takeIf { appOnTop },
            bottom = TopScreenHost.bottomApp?.let { bottomLabel.of(it) ?: "the app" },
        )
        if (::kids.isInitialized) AndroidKids.topScreenChanged(this)   // the menu stays shown under an app on top: the guard watches it
        // Kept through [launching] until the menu stops: with no window of ours there, Android mirrors the bottom screen on
        // the top one until the game's own window shows.
        val wanted = display.takeIf { active && !appOnTop }
        if (wanted == null) cancelMenuRetry()
        if (menuScreen?.display?.displayId != wanted?.displayId) {
            hideMenuScreen()
            // One try per pending retry: the several syncs of a resume (start, resume, display change) must not each add a window.
            if (wanted != null && !menuRetryPending) {
                if (showMenuScreen(wanted)) menuRetries = 0 else retryMenuScreen()
            }
        }
        // Under an app on top only the main menu (the Games tab too) keeps its two-screen shape: the top screen's details
        // are behind the app, so a game list goes dual-off and keeps its achievements panel on this screen.
        state.onDualMenu(active && (launching || (appOnTop && state.screen.value.isMainMenu) || menuScreen != null))
        // No window on the second display: no prompt is there, so the keyboard setting rules again.
        if (menuScreen == null && promptOnSecond) { promptOnSecond = false; state.refreshKeyboard() }
        val shown = menuScreen ?: return
        val onSecond = menuOnSecondFor(shown.display)
        if (onSecond != menuOnSecond.value) {
            // The activity drops its App before the presentation composes one (and back): one App at a time.
            menuOnSecond.value = onSecond
            state.onMenuOnSecondChanged(onSecond)
            shown.showPanel(if (onSecond) ({ CompositionLocalProvider(LocalSkinPacks provides ::menuSkinPack) { App(state, ::pad, keyboard = true) } }) else ({ MenuTopScreen(state) }))
        }
        // The menu has the focus on every screen, so a prompt is on the second display only when the menu is there.
        // A prompt drawn there: Android's keyboard won't open on that display, so NX's types it, from this window.
        val promptThere = promptOnSecondWindow(onSecond, state.textEntryOpen)
        if (promptThere != promptOnSecond) { promptOnSecond = promptThere; state.refreshKeyboard() }
    }

    /** Whether the menu goes on [display] (the second): the main window as landscape against its real size. */
    private fun menuOnSecondFor(display: Display): Boolean {
        val main = WindowMetricsCalculator.getOrCreate().computeCurrentWindowMetrics(this).bounds
        val real = android.graphics.Point().also { @Suppress("DEPRECATION") display.getRealSize(it) }
        return DualScreen.menuOnSecond(
            maxOf(main.width(), main.height()), minOf(main.width(), main.height()), real.x, real.y,
            BottomScreen.resolve(null, settings.bottomScreen),
        )
    }

    /** Back from a game, its presentation stays on the display for a moment and the system refuses a second one: try again, for about 3 s. */
    private fun retryMenuScreen() {
        if (menuRetries >= 12) return
        menuRetries++
        menuRetryPending = true
        window.decorView.removeCallbacks(menuRetry)
        window.decorView.postDelayed(menuRetry, 250)
    }

    private fun cancelMenuRetry() {
        window.decorView.removeCallbacks(menuRetry)
        menuRetryPending = false
        menuRetries = 0
    }

    /** Whether the window is up; a failure is logged and [retryMenuScreen] looks again. */
    private fun showMenuScreen(display: Display): Boolean {
        val p = SecondScreenPresentation(this, display)
        p.showPanel { MenuTopScreen(state) }   // the usual layout; [syncMenuScreen] swaps it when the menu goes here
        // The system dismisses it itself when the display's metrics change (or the display goes): forget it, leave dual
        // mode at once (no list on any screen meanwhile), and look again (shape, placement).
        p.setOnDismissListener {
            if (menuScreen !== p) return@setOnDismissListener   // hideMenuScreen's own dismiss
            forgetMenuScreen()
            if (!launching) state.onDualMenu(false)
            window.decorView.post { syncMenuScreen() }
        }
        return runCatching { p.show() }.onSuccess { menuScreen = p; p.careLayer?.let(care::adopt) }
            .onFailure { NxLog.w("NXAPP", "menu second screen: ${it.message}") }.isSuccess
    }

    private fun hideMenuScreen() {
        val p = menuScreen ?: return
        forgetMenuScreen()
        p.dismiss()
    }

    /** No window on the second display: this one has [App] again. */
    private fun forgetMenuScreen() {
        menuScreen = null
        menuOnSecond.value = false
        state.onMenuOnSecondChanged(false)
    }

    /** The fold's posture from launch (a pad skin's hinge): the folding feature (and the hinge angle where it hides half-open), in window px. */
    private val posture = mutableStateOf<Posture>(Posture.Flat)

    private fun collectPosture() {
        val tracker = PostureTracker(this, area = {
            WindowMetricsCalculator.getOrCreate().computeCurrentWindowMetrics(this).bounds.height().takeIf { it > 0 }?.let { 0 to it }
        }, onFold = { foldInWindow.value = it }) { next, angle ->
            NxLog.i("NXAPP", "main posture: $next angle=$angle")
            posture.value = next
        }
        tracker.start()
    }

    /**
     * Stopped since it was last resumed: the menu was fully covered. An activity that is stopped is started again before
     * it gets the Home intent, so [inFront] cannot tell; this is read in [onNewIntent] and cleared by [onResume].
     */
    private var stoppedSinceShown = false

    /** onStop calls so far: a launch cover whose game never stopped the menu (it opened on another display) ends by itself. */
    private var stops = 0

    /**
     * singleTask: Home (the HOME alias) while running brings the menu back to its first tab; a quitting game's doesn't.
     * The top screen's app is cleared by it only when the menu was not covered (see [homeClearsTop]).
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        takeShortcutGame(intent)
        if (!intent.hasCategory(Intent.CATEGORY_HOME)) return
        asHome = true
        closeOtherInstances()
        hideTaskFromRecents()
        if (intent.getBooleanExtra(EXTRA_KEEP_PLACE, false)) return
        if (homeClearsTop(menuWasStopped = stoppedSinceShown)) TopScreenHost.reclaim(this)
        if (::state.isInitialized) state.goHome()
    }

    /** The menu's window has focus again: [TopScreenHost.recheck], as on resume (no resume when only the focus moved). */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            window.goImmersive()   // the bars hidden again after a dialog, a swipe or another app showed them
            TopScreenHost.recheck(this)
        }
    }

    /** [windowScreenClass] and [windowPx] from one window reading. */
    private fun readWindow() {
        val shape = windowShape()
        windowScreenClass = shape.screenClass
        windowPx = shape.widthPx to shape.heightPx
    }

    /** The window's own size changed (a Fold folded or unfolded): the menu may belong on the other screen now. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        readWindow()
        syncMenuScreen()
        if (::state.isInitialized) state.onRotationChanged()
    }

    override fun onStart() {
        super.onStart()
        menuSkinPacks.kept?.pictures?.resume()   // the boards still to decode ahead, now the menu is in front again
        if (::kids.isInitialized) AndroidKids.menuShown(this, this, shown = true)   // the tiles are in front: the guard stops
        AppUpdates.onAppOpened(this)   // the "updated" notice, if a self-update left one
        if (handOverToHome()) return   // made home (role dialog, Android's settings) while this drawer instance ran
        inputManager?.registerInputDeviceListener(inputDeviceListener, null)
        contentResolver.registerContentObserver(Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION), false, rotationObserver)
        // API 26-28: back from Android's home settings without picking this app, the HOME alias goes off again.
        if (::launcher.isInitialized && launcher.dropAliasIfNotHome() && ::state.isInitialized) state.onLauncherChanged()
        if (::launcher.isInitialized) launcher.offerHomeAgain()
        if (::state.isInitialized) {
            val hang = CoreHangNotice.take(this)   // a game whose core hung was closed with its process
            hang?.let(state::showError)
            gpuDriverNoticeShown = false
            // Taken now, not when the checks below end: a game launched meanwhile arms its own return.
            // A game that left for the Game Switcher leaves the player here, whatever started it.
            val leave = leaveAfterGame.also { leaveAfterGame = false } && !switcherAsked()
            // Read now: a cover a shortcut tap puts up meanwhile (onNewIntent comes after onStart) is for its own game.
            val cover = state.launchCover.value?.takeIf { ShortcutReturn.coverEnds(back = stoppedSinceShown, launched = it.launched) }
                ?.let { state.launchCoverReturned() }   // its game is back: nothing is starting under it now
            scope.launch {   // the game process ending on its own (a crash); a hang already said it, so it wins
                val exit = withContext(Dispatchers.IO) { GameExitCheck.check(applicationContext, hangShown = hang != null) }
                // A game killed mid-play (swiped away, the system) leaves its session open until it reads as stale: with no
                // game process alive it closes now, so Home and Game Time agree at once.
                val closed = withContext(Dispatchers.IO) {
                    val app = applicationContext
                    !LiveGameStore.alive(app) && runCatching { GameTimeService.closeDead(app, System.currentTimeMillis() - DEAD_SESSION_GRACE_MS) }.getOrDefault(false)
                }
                if (closed) state.playTimeChanged()
                // A custom GPU driver's crash (onResume) names the cause: the generic notice never replaces it.
                val notice = GameExitCheck.notice(exit, settings)?.takeIf { !gpuDriverNoticeShown }
                notice?.let(state::showError)
                // Back from a game a phone shortcut started: the phone's home again, unless something here needs reading.
                val left = ShortcutReturn.leaves(leave, inFront, noticeShown = hang != null || notice != null || gpuDriverNoticeShown) && toPhoneHome()
                // On the way home the cover stays until the window is gone ([onStop]): its closing animation would show the menu.
                if (left && inFront) leavingCover = cover else endLaunchCover(cover)
            }
            state.refreshResume()
            state.onForeground()   // a card inserted while in the background: its games come back
        }
        inFront = true
        widgets?.takeIf { settings.showWidgetsPage }?.setListening(true)
        syncBottomScreenPrompt()
        secondScreens.start()
        if (::state.isInitialized) state.onSecondScreenChanged(secondScreens.current.value != null)   // what is there now, once, after the pause
        // After start(): its sync reads the top screen's display, so the new cover there stays.
        if (TopScreenTaken.consume(this)) TopScreenHost.reclaim(this)   // the game took the app's top screen: it stays ours
        syncMenuScreen()
        careTicker = scope.launch {
            while (isActive) { if (::settings.isInitialized) care.enabled = settings.screenCare; care.tick(running = false); delay(CARE_TICK_MS) }
        }
    }

    /** Back in front: the screen-on rule ([applyKeepScreenOn]) is set again, the netplay pages or a sync may have changed meanwhile. */
    override fun onResume() {
        super.onResume()
        leaveAfterGame = ShortcutReturn.keeps(leaveAfterGame, launching, stopped = stoppedSinceShown)
        stoppedSinceShown = false   // before the hand-over return: the menu is shown from here on
        if (handOverToHome()) return
        val app = applicationContext
        restoredConfigs.execute { com.nxredux.mobile.backup.RestoredConfigs.putBackIfDue(app) }
        recordStartedLaunches()   // games that started while the menu was gone (or its process was)
        applyKeepScreenOn()
        if (launching) {   // back from the game (or a launch that never left)
            launching = false
            syncMenuScreen()
            state.onGameNotShown()
        }
        settleGpuDriverCrash()
        TopScreenHost.recheck(this)   // an app on the top screen whose host is gone without a word
        // Back from Android's All files access page (or a revoke meanwhile): setup moves on, the row and the refs follow.
        if (::state.isInitialized) state.onAllFilesAccessChanged()
        if (::kids.isInitialized) {
            AndroidKids.menuWarning = kidsWarning
            kids.refresh()   // the clock may have passed a boundary while away
            AndroidKids.armParentIdle(this)   // resumed: the menu's own tick counts Parent mode's idle time, no alarm
            kidsTick?.cancel()
            kidsTick = scope.launch {
                while (isActive) {
                    kids.tick(kids.now().epochMs)
                    delay(KIDS_TICK_MS)
                }
            }
        }
    }

    /** The game running was started by a phone shortcut: its end sends the menu to the back ([onStart]). */
    private var leaveAfterGame = false
    private var leavingCover: LaunchCover? = null   // over the menu until it has left for the phone's home ([onStop])

    /** A running game asked for the Game Switcher: the menu has it up, or is still to open it. */
    private fun switcherAsked(): Boolean = SwitcherHandOverHub.requests.value != null || (state.screen.value as? Screen.Switcher)?.live != null

    /**
     * The menu gives way to the phone's home. A menu that was the home screen still sits in Android's home task: moved
     * back, that task takes the phone's home with it and uncovers the game, still closing in a task of its own.
     */
    private fun toPhoneHome(): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return (asHome && runCatching { startActivity(home) }.isSuccess) || moveTaskToBack(true)
    }

    /** A phone shortcut's game in [intent] is handed to the menu (once: a recreated activity must not start it again). */
    private fun takeShortcutGame(intent: Intent) {
        val game = shortcutGame(intent) ?: return
        val name = intent.getStringExtra(EXTRA_SHORTCUT_NAME)
        val wheel = intent.getStringExtra(EXTRA_SHORTCUT_WHEEL)
        listOf(EXTRA_SHORTCUT_GAME, EXTRA_SHORTCUT_NAME, EXTRA_SHORTCUT_WHEEL).forEach(intent::removeExtra)
        if (::state.isInitialized) state.launchFromShortcut(game, name, wheel)
    }

    /** Set once a custom GPU driver's crash notice is up, until the next onStart: GameExitCheck's notice then stays out. */
    private var gpuDriverNoticeShown = false

    /**
     * A custom-driver launch whose process is gone before its marker was cleared died on its driver
     * ([GpuDriverCrashSettle]): recorded, and the menu says so. A game process still running (its first seconds, the menu
     * shown beside it on another display) is in the live pids, so it is left alone.
     */
    private fun settleGpuDriverCrash() {
        if (!::settings.isInitialized || !::state.isInitialized) return
        if (settings.gpuDriverMarker == null) return   // the usual case: no binder call
        val uid = Process.myUid()
        val alive = runCatching { getSystemService(ActivityManager::class.java).runningAppProcesses }.getOrNull()
            ?.filter { it.uid == uid }?.mapTo(HashSet()) { it.pid } ?: return   // unknown: never blame the driver on a guess
        alive += Process.myPid()
        GpuDriverCrashSettle.settle(settings, alive)?.let { notice ->
            gpuDriverNoticeShown = true
            state.showError(notice)
        }
    }

    /**
     * The menu lets the screen sleep, as an app or the home screen: a pad press resets Android's timeout as a touch does,
     * so browsing never needs it held. Only waits nobody presses through hold it on: netplay's host/join pages
     * ([netplayAwake], set through [AndroidNetplay.screenOn]) and a running Device Sync ([syncAwake], set for every live
     * instance through [DeviceSyncs.screenOn]). [syncAwake] null: no report since this instance was created (the server role reports keepAlive once, maybe
     * before), so the controller's `running` decides. A report wins over `running`, which still reads true while the
     * sync's final keepAlive(false) runs.
     */
    private var netplayAwake = false
    private var syncAwake: Boolean? = null

    private fun keepScreenOn(on: Boolean) {
        netplayAwake = on
        applyKeepScreenOn()
    }

    private fun applyKeepScreenOn() {
        val syncing = syncAwake ?: (DeviceSyncs.current()?.running == true)
        if (netplayAwake || syncing) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onPause() {
        kidsTick?.cancel(); kidsTick = null
        if (AndroidKids.menuWarning === kidsWarning) AndroidKids.menuWarning = null
        // Parent mode away from the menu: its idle end comes by alarm (time elsewhere counts as idle).
        if (::kids.isInitialized) AndroidKids.armParentIdle(this)
        super.onPause()
    }

    /** Takes [cover] down, unless a newer shortcut's has replaced it. */
    private fun endLaunchCover(cover: LaunchCover?) {
        if (cover != null && state.launchCover.value === cover) state.endLaunchCover()
    }

    override fun onStop() {
        leavingCover?.let(::endLaunchCover)
        leavingCover = null
        stoppedSinceShown = true
        stops++
        careTicker?.cancel(); careTicker = null
        if (::kids.isInitialized) AndroidKids.menuShown(this, this, shown = false)   // Locked with Usage access: the guard starts
        inFront = false
        widgets?.setListening(false)
        cancelMenuRetry()
        launching = false   // the game has the screen, or never came: onStart shows the menu's second screen again
        syncSecondScreen()   // takes the second screen's button and the menu's screen away
        secondScreens.stop()
        inputManager?.unregisterInputDeviceListener(inputDeviceListener)   // a no-op when onStart handed over before registering
        contentResolver.unregisterContentObserver(rotationObserver)
        if (::router.isInitialized) { axes.release(); router.releaseAll() }
        frameRateBoost.reset()
        menuSkinPacks.kept?.pictures?.pause()   // no board decodes ahead while a game or another app has the screen
        if (::state.isInitialized) state.onBackground()   // fetched art still waiting to be written goes out now
        super.onStop()
    }

    override fun onDestroy() {
        PictureHolders.unregister(menuSkinHolder, releaseSkinBoards)
        if (skinDecoderLazy.isInitialized()) skinDecoder.shutdownNow()
        live.removeAll { it.get().let { a -> a == null || a === this } }
        if (ArtworkService.onNeedNotificationPermission === needNotificationPermission) ArtworkService.onNeedNotificationPermission = null
        if (AchievementsService.onNeedNotificationPermission === needNotificationPermission) AchievementsService.onNeedNotificationPermission = null
        artworkHost?.let { ArtworkService.detach(it) }; artworkHost = null
        if (DeviceSyncs.onNeedNotificationPermission === syncNotifications) DeviceSyncs.onNeedNotificationPermission = null
        UsbCables.get(this).let { c -> if (c.askConsent === usbConsent) c.askConsent = {} }
        if (::state.isInitialized && NxTestApp.state === state) NxTestApp.state = null
        if (::state.isInitialized) state.releaseUpdater()   // the updater outlives this activity; a newer instance's hook stays
        runCatching { unregisterReceiver(launchStarted) }   // never registered when finished in onCreate
        runCatching { unregisterReceiver(packagesChanged) }
        runCatching { unregisterReceiver(storageMounted) }
        scope.cancel(); super.onDestroy()
    }

    /** The game screen's "started" broadcast (no extras): the launch records say which games. */
    private val launchStarted = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = recordStartedLaunches()
    }

    /**
     * An app installed or uninstalled while the menu is up: Android's uninstall confirm is a dialog over it, so the
     * menu is never stopped and [onStart] does not list the apps again.
     */
    private val packagesChanged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return   // an update: the app stays
            if (::state.isInitialized) state.onPackagesChanged()
        }
    }

    /** A card mounted after the menu started: as the phone's home app NX Redux can be up before the card is. */
    private val storageMounted = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (::state.isInitialized) state.onStorageMounted()
        }
    }

    /** Started launch records become Recents; the recorder serialises the write and its flow refreshes the Recently Played row. */
    private fun recordStartedLaunches() {
        val recorder = processRecents()
        LaunchRecords.of(this).drainStarted().forEach { recorder.record(it) }
    }

    /** The process's one recorder (created on the main thread, the only thread that asks). */
    private fun processRecents(): RecentsRecorder =
        recents ?: RecentsRecorder(AndroidUserDataStore(applicationContext), processScope).also { recents = it }

    companion object {
        /** How often Parent mode's idle time is looked at while the menu is resumed. */
        private const val KIDS_TICK_MS = 5_000L
        /** A session touched this recently may belong to a game still starting up (its live record not written yet): left open. */
        private const val DEAD_SESSION_GRACE_MS = 10_000L
        // Process-lifetime, unlike [scope]: a game reports its start from GameActivity, maybe after this activity was
        // destroyed ("Don't keep activities", OEM reaping during a long unpack), and its recent must still be written.
        private val processScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private var recents: RecentsRecorder? = null
        // One idle thread for the process: resumes come often, and back-to-back checks run in turn.
        private val restoredConfigs = Executors.newSingleThreadExecutor { Thread(it, "restored-configs") }
        /** Every created instance, for [closeOtherInstances] and Device Sync's screen-on; main thread only. */
        private val live = mutableListOf<WeakReference<MainActivity>>()
        /** [TopScreenHost.onChange]: an app took the top screen or left it; every live instance takes its window down or back. */
        private val topScreenChanged: () -> Unit = { live.mapNotNull { it.get() }.forEach { it.syncMenuScreen() } }
        /**
         * [DeviceSyncs.screenOn]: a sync's keep-screen-on reaches every live instance (an older one resumed mid-sync must
         * hear the end too). Any thread; always posted (never run inline, even on the main thread), so reports apply in
         * the order they were made: a step's last keepAlive(true) from IO can't land after the end's false. Captures
         * no activity, so it is installed once and never let go of.
         */
        private val syncScreenOn: (Boolean) -> Unit = { on ->
            Handler(Looper.getMainLooper()).post {
                live.mapNotNull { it.get() }.forEach { a -> a.syncAwake = on; a.applyKeepScreenOn() }
            }
        }
    }

    override fun pickHome() = pickHomeTree.launch(initialUri)
    override fun pickExtra() = pickExtraTree.launch(initialUri)
    override fun forget(ref: ContentRef) {
        if (FileRefs.isFile(ref)) return   // a path holds no grant to release
        val uri = ref.uri
        runCatching { contentResolver.releasePersistableUriPermission(uri, SafTree.RW) }
        runCatching { contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    /**
     * [url] in a Custom Tab over the app, dark as the app is; without a browser that offers one (or if it fails to
     * open) the browser's own page; no browser at all: nothing happens.
     */
    private fun openLink(url: String) {
        val uri = url.toUri()
        val tab = CustomTabsClient.getPackageName(this, emptyList())?.let {
            val black = CustomTabColorSchemeParams.Builder().setToolbarColor(android.graphics.Color.BLACK)
                .setNavigationBarColor(android.graphics.Color.BLACK).build()
            CustomTabsIntent.Builder().setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
                .setColorSchemeParams(CustomTabsIntent.COLOR_SCHEME_DARK, black).setDefaultColorSchemeParams(black)
                .setShowTitle(true).build()
        }
        if (tab != null && runCatching { tab.launchUrl(this, uri) }.isSuccess) return
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
    }

    /**
     * Keys are this activity's ([dispatchKeyEvent]), but Android hands a window's first d-pad press after a touch to
     * whatever view it can focus as it leaves touch mode, and drops that press. The content view keeps the focus through
     * touches (and gets it back when a closed text field leaves none), so that first press reaches the menu.
     */
    private fun keepKeyFocus() {
        val root = findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0) ?: return
        root.isFocusableInTouchMode = true
        root.requestFocus()
        root.viewTreeObserver.addOnGlobalFocusChangeListener { _, now ->
            if (now == null) root.post { if (window.decorView.findFocus() == null) root.requestFocus() }
        }
    }

    /**
     * Mapped pad keys reach the router before the view hierarchy: Compose's focus navigation would otherwise take a
     * keyboard-source DPAD (a BT keyboard, a pad in keyboard mode) and move its own focus instead of the NX selection.
     * While a text field is up the hierarchy sees them first, so LEFT/RIGHT move its cursor. Press to bind
     * ([captureKey]) sees every key before either. Before all of them, Controls → System buttons' wait sees the raw
     * key ([AppState.systemButtonKey]), then a bound button becomes its role's code ([SystemButtonKeys]).
     */
    @Suppress("PARAMETER_NAME_CHANGED_ON_OVERRIDE")   // raw: the key as it came, before SystemButtonKeys.translate
    override fun dispatchKeyEvent(raw: KeyEvent): Boolean {
        if (::state.isInitialized && systemButtonKey(raw)) return true
        val event = SystemButtonKeys.translate(this, raw)
        if (::state.isInitialized && captureKey(event)) return true
        // The NX keyboard types: a physical keyboard's characters, Backspace, Enter and Tab go to it; the pad's keys go to
        // the pad as when no prompt is open (no text field needs them first).
        if (::state.isInitialized && state.textEntry.value != null && PadKeymap.buttonFor(event.keyCode) == null) {
            when (val a = keyboardKeyAction(event.keyCode, event.unicodeChar, chord = event.isCtrlPressed || event.isAltPressed || event.isMetaPressed)) {
                KeyboardKeyAction.Pass -> Unit
                else -> {
                    if (event.action == KeyEvent.ACTION_DOWN) when (a) {
                        is KeyboardKeyAction.Type -> state.keyboardType(a.text)
                        KeyboardKeyAction.Backspace -> state.keyboardBackspace(repeat = event.repeatCount > 0)
                        KeyboardKeyAction.Paste -> state.keyboardPaste()
                        is KeyboardKeyAction.Press -> state.onButton(a.button)
                        KeyboardKeyAction.Pass -> Unit
                    }
                    return true
                }
            }
        }
        if (::state.isInitialized && (!state.textEntryOpen || state.textEntry.value != null) && PadKeymap.buttonFor(event.keyCode) != null) {
            when (event.action) {
                KeyEvent.ACTION_DOWN -> { onUserInteraction(); return onKeyDown(event.keyCode, event) }
                KeyEvent.ACTION_UP -> { onUserInteraction(); return onKeyUp(event.keyCode, event) }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    /** A press (true) or a release (false); null for any other action. */
    private fun KeyEvent.pressOrNull(): Boolean? = when (action) {
        KeyEvent.ACTION_DOWN -> true
        KeyEvent.ACTION_UP -> false
        else -> null
    }

    /** A press or release for Controls → System buttons' wait; true when it used it. */
    private fun systemButtonKey(event: KeyEvent): Boolean {
        val down = event.pressOrNull() ?: return false
        if (!state.systemButtonKey(SystemButtonKeys.model(event.device), SystemButtonKeys.source(event), event.keyCode, event.scanCode, down, event.repeatCount > 0)) return false
        onUserInteraction()
        return true
    }

    /**
     * Controls -> Shortcuts' press to bind: the raw key code goes to [AppState.captureKey] before [PadKeymap.buttonFor], so a
     * code no NxButton names (an extra paddle's BUTTON_1..16) binds, and MENU opens nothing while it waits. An
     * auto-repeat is dropped while it waits: the A held from starting it must not bind itself.
     */
    private fun captureKey(event: KeyEvent): Boolean {
        val down = event.pressOrNull() ?: return false
        if (down && event.repeatCount > 0) return state.bindWaits
        if (!state.captureKey(event.keyCode, down)) return false
        onUserInteraction()
        return true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val button = PadKeymap.buttonFor(keyCode) ?: return super.onKeyDown(keyCode, event)
        // Ignore auto-repeats: the InputRouter runs its own repeat rules for held directions.
        if ((event?.repeatCount ?: 0) == 0) pad(PadEvent.Down(button))
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        val button = PadKeymap.buttonFor(keyCode) ?: return super.onKeyUp(keyCode, event)
        pad(PadEvent.Up(button))
        return true
    }

    /** A finger on the menu boosts its refresh rate too on Android 11-14, where not every device does it by itself. */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        frameRateBoost.onTouch(ev)
        return super.dispatchTouchEvent(ev)
    }

    override fun onGenericMotionEvent(event: MotionEvent?): Boolean {
        if (event != null &&
            event.source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK &&
            event.action == MotionEvent.ACTION_MOVE
        ) {
            // Press to bind first: most pads send their d-pad only as the hat, so its directions go there as d-pad keys,
            // and one it takes never moves the menu.
            if (::state.isInitialized) {
                var taken = false
                captureHat.update(event.getAxisValue(MotionEvent.AXIS_HAT_X), event.getAxisValue(MotionEvent.AXIS_HAT_Y)) { code, down ->
                    if (state.captureKey(code, down)) taken = true
                }
                if (taken) { onUserInteraction(); return true }
            }
            // The hat, else the left stick (as the in-game menu reads them): held directions repeat like the d-pad's.
            // Behind a text box too (sign-in, Rename, New collection): it moves between the field and the buttons as
            // the d-pad does, and never types.
            axes.update(
                event.getAxisValue(MotionEvent.AXIS_HAT_X), event.getAxisValue(MotionEvent.AXIS_HAT_Y),
                event.getAxisValue(MotionEvent.AXIS_X), event.getAxisValue(MotionEvent.AXIS_Y),
            )
            return true
        }
        return super.onGenericMotionEvent(event)
    }
}

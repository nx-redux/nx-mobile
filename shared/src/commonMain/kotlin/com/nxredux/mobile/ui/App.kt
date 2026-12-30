package com.nxredux.mobile.ui

import com.nxredux.mobile.kids.KidsMode
import com.nxredux.mobile.library.path
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.settings.AppIconStyle
import com.nxredux.mobile.settings.ConsoleArt
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.MenuStyles
import com.nxredux.mobile.settings.UnselectedArt
import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.background
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.ui.components.FooterMode
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.InView
import com.nxredux.mobile.ui.components.ListSelection
import com.nxredux.mobile.ui.components.LocalAppIconStyle
import com.nxredux.mobile.ui.components.LocalAppIcons
import com.nxredux.mobile.ui.components.LocalControllerConnected
import com.nxredux.mobile.ui.components.LocalDialogFocus
import com.nxredux.mobile.ui.components.LocalFooterMode
import com.nxredux.mobile.ui.components.LocalHasTouchscreen
import com.nxredux.mobile.ui.components.LocalNxHintBarEnd
import com.nxredux.mobile.ui.components.LocalNxHintBarStart
import com.nxredux.mobile.ui.components.LocalNxPageTyping
import com.nxredux.mobile.ui.components.LocalPageSlide
import com.nxredux.mobile.ui.components.LocalPageView
import com.nxredux.mobile.ui.components.LocalTabSwipe
import com.nxredux.mobile.ui.components.NxDialog
import com.nxredux.mobile.ui.components.NxHelpText
import com.nxredux.mobile.ui.components.NxLoadingOverlay
import com.nxredux.mobile.ui.components.NxOverlayExit
import com.nxredux.mobile.ui.components.NxScreenBackground
import com.nxredux.mobile.ui.components.NxSettingInfoPopup
import com.nxredux.mobile.ui.components.NxSettingPicker
import com.nxredux.mobile.ui.components.NxTextPrompt
import com.nxredux.mobile.ui.components.PageSlide
import com.nxredux.mobile.ui.components.TabSwipe
import com.nxredux.mobile.ui.components.footerModeFor
import com.nxredux.mobile.ui.components.inert
import com.nxredux.mobile.ui.components.nxListInset
import com.nxredux.mobile.ui.components.nxPageInset
import com.nxredux.mobile.ui.components.nxScreenInsets
import com.nxredux.mobile.ui.components.tabFixedParts
import com.nxredux.mobile.ui.components.tabPageView
import com.nxredux.mobile.ui.games.CutOutAspects
import com.nxredux.mobile.ui.games.abstractArtFetcher
import com.nxredux.mobile.ui.games.abstractArtKeyer
import com.nxredux.mobile.ui.games.fileRefMapper
import com.nxredux.mobile.ui.games.homeShownGame
import com.nxredux.mobile.ui.games.nextSavedChange
import com.nxredux.mobile.ui.keyboard.LocalPromptKeyboard
import com.nxredux.mobile.ui.keyboard.NxKeyboardBar
import com.nxredux.mobile.ui.keyboard.PromptKeyboard
import com.nxredux.mobile.ui.layouts.BackdropTarget
import com.nxredux.mobile.ui.layouts.HomeFrame
import com.nxredux.mobile.ui.layouts.HomeSheetUi
import com.nxredux.mobile.ui.layouts.LayoutToggles
import com.nxredux.mobile.ui.layouts.LocalDualMenu
import com.nxredux.mobile.ui.layouts.LocalLauncherChrome
import com.nxredux.mobile.ui.layouts.LocalMinimalPage
import com.nxredux.mobile.ui.layouts.LocalRowEdges
import com.nxredux.mobile.ui.layouts.LocalUnselectedArt
import com.nxredux.mobile.ui.layouts.MinimalMorph
import com.nxredux.mobile.ui.layouts.MinimalPage
import com.nxredux.mobile.ui.layouts.NxAmbientBackdrop
import com.nxredux.mobile.ui.layouts.NxBackdropPicture
import com.nxredux.mobile.ui.layouts.RowEdges
import com.nxredux.mobile.ui.layouts.TabletGameFacts
import com.nxredux.mobile.ui.layouts.backdropPictureDelayMs
import com.nxredux.mobile.ui.layouts.backdropPictureTarget
import com.nxredux.mobile.ui.layouts.launcherChromeFor
import com.nxredux.mobile.ui.layouts.layoutToggles
import com.nxredux.mobile.ui.pad.ConsolePad
import com.nxredux.mobile.ui.pad.HandheldShell
import com.nxredux.mobile.ui.pad.LIST_PAD_ALPHA
import com.nxredux.mobile.ui.pad.LIST_PAD_BRIGHTNESS
import com.nxredux.mobile.ui.pad.LIST_PAD_DECODE_SHARE
import com.nxredux.mobile.ui.pad.LocalInSkin
import com.nxredux.mobile.ui.pad.LocalPadBelow
import com.nxredux.mobile.ui.pad.LocalPortrait
import com.nxredux.mobile.ui.pad.LocalSkinPacks
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.pad.PadEvent
import com.nxredux.mobile.ui.pad.PadVibrationProvider
import com.nxredux.mobile.ui.pad.PrefetchPads
import com.nxredux.mobile.ui.pad.SkinPad
import com.nxredux.mobile.ui.pad.consolePad
import com.nxredux.mobile.ui.pad.padColorMatrix
import com.nxredux.mobile.ui.pad.padPainter
import com.nxredux.mobile.ui.pad.releasePads
import com.nxredux.mobile.ui.pad.rememberControllerConnected
import com.nxredux.mobile.ui.pad.rememberHasTouchscreen
import com.nxredux.mobile.ui.pad.splitWindow
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxColors
import com.nxredux.mobile.ui.theme.NxDefaults
import com.nxredux.mobile.ui.theme.NxMenuEasing
import com.nxredux.mobile.ui.theme.NxMotion
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.theme.NxTheme
import com.nxredux.mobile.ui.theme.nxColorsFor
import com.nxredux.mobile.ui.topscreen.breakAfterHyphens
import com.nxredux.mobile.ui.topscreen.firstParagraph
import com.nxredux.mobile.ui.topscreen.synopsisOf
import com.nxredux.mobile.update.AppRelease
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.compose.AsyncImagePainter
import coil3.compose.setSingletonImageLoaderFactory
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import androidx.compose.runtime.withFrameNanos
import coil3.request.addLastModifiedToFileCacheKey
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.zIndex
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.key
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.painterResource
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * The image loader every picture uses, the game screen's too: the generated abstract art's fetcher ([abstractArtFetcher])
 * and key, and local files (ROM art, save-state screenshots) read by path: its mapper runs before Coil's String mapper,
 * which would parse '#' and '?'. A file's cache key holds its modified time (Coil 3's default leaves it out): the mapper
 * drops a ref's `?v=` version, so a screenshot rewritten under the same name would otherwise show from the memory cache.
 * The key alone cannot refresh a picture already shown: an unchanged model is never requested again, so the index's art
 * refs carry their file's modified time too ([com.nxredux.mobile.library.artRef]) and a rewrite is a new model on every
 * screen; the key covers a rewrite the index has not seen yet (a file manager's). The large bundled pictures load through it too ([BundledPictureFetcher]). Its memory cache
 * is bounded ([pictureMemory]) and released with the other picture holders.
 */
internal fun nxImageLoader(context: PlatformContext): ImageLoader =
    ImageLoader.Builder(context).components {
        fileRefMapper()?.let { add(it) }; add(abstractArtFetcher()); abstractArtKeyer()?.let { add(it) }
        add(BundledPictureFetcher); add(BundledPictureKeyer)
    }
        .addLastModifiedToFileCacheKey(true)
        .pictureMemory(context)
        .build()
        .also { loader -> PictureHolders.register(IMAGE_LOADER_HOLDER) { loader.memoryCache?.clear() } }

/** Root composable. The host creates AppState once (so a folder pick can reach setHome/addExtra) and passes it in. */
@Composable
fun App(state: AppState, onPadEvent: (PadEvent) -> Unit = {}, keyboard: Boolean = false) {
    setSingletonImageLoaderFactory(::nxImageLoader)   // a no-op when the platform installed it first (Android: at process start)
    val screen by state.screen.collectAsState()
    val error by state.error.collectAsState()
    val androidGamesAsk by state.androidGamesAsk.collectAsState()
    val downloadPlayAsk by state.downloadPlayAsk.collectAsState()
    val firstTip by state.firstTip.collectAsState()
    val updatePopup by state.updatePopup.collectAsState()
    val chooser by state.chooser.collectAsState()   // touch only: a value row's chooser
    // Collected but not read here: each page reads them only where the selection shows ([PageContent]), so a selection
    // change recomposes the selected tile, the caption, the background and the hints, not the whole page.
    val selection = state.selection.collectAsState()
    val resumeInfo = state.resumeInfo.collectAsState()
    val notice by state.notice.collectAsState()
    val loading by state.loading.collectAsState()
    val loadingMessage by state.loadingMessage.collectAsState()
    val launchWaiting by state.launchWaiting.collectAsState()
    val nav by state.nav.collectAsState()
    val gameInfo = state.gameInfo.collectAsState()   // read in each page ([PageContent]): a refresh recomposes the pages, not the shell
    val netplayPage = state.netplay?.page?.collectAsState()   // the Netplay sheet's page (null: closed); no controller, no sheet
    val displayDualMenu by state.displayDualMenu.collectAsState()   // a second display has the top screen: the skin keeps one
    val windowSize = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val tabletWindow = remember(windowSize) { state.tabletWindow() }   // read again when the window changes (fold, unfold)
    LaunchedEffect(Unit) { state.loadOnce() }   // App may be composed again on the other display (the main menu there)
    // Read at start, so a game list's first open spaces its cut-outs by their known shapes before they load.
    val imageContext = LocalPlatformContext.current
    LaunchedEffect(Unit) { CutOutAspects.loadOnce(imageContext) }
    ReleaseUndrawnPictures(state)
    // Settings are plain properties: every Pad theme change republishes the screen, so re-read it when the screen changes.
    val padTheme = remember(screen) { state.settings.padTheme }
    val padVibration = remember(screen) { state.settings.padVibration }   // Controls → Pad vibration, likewise
    // Appearance → Pad skin, likewise; hidden while first setup and onboarding have not asked yet, previewed on its step.
    // Keyed on what it reads, never the selection: a selection key would recompose this whole root on every step.
    // Any controller connected (a clip-on and built-in controls too): no skin, as in a game ([com.nxredux.mobile.ui.pad.menuSkinShown]).
    val controllerConnected = rememberControllerConnected()   // once, above the shell: survives rotation and pad/no-pad flips
    val skinDualMenu by state.skinDualMenu.collectAsState()
    val padWanted = remember(screen, skinDualMenu) { state.menuPadShown() } && !controllerConnected
    // Setup's end ([NavMotion.SETUP_DONE]) one step after the other: its last page fades out, the pad joins, Home fades in.
    // Either page would jump into the pad's smaller screen. By frames: a clock would run out before the fade on a busy phone.
    val firstNav = remember { nav.seq }
    var setupLeaving by remember(nav.seq) { mutableStateOf(nav.motion == NavMotion.SETUP_DONE && nav.seq != firstNav) }
    val homeIn = remember(nav.seq) { Animatable(if (setupLeaving) 0f else 1f) }
    var setupEnding by remember(nav.seq) { mutableStateOf(setupLeaving) }   // until Home is in: a pop-up over the menu waits for it
    DisposableEffect(setupEnding) { state.asksHeld = setupEnding; onDispose { state.asksHeld = false } }
    LaunchedEffect(nav.seq) {
        if (!setupLeaving) return@LaunchedEffect
        animate(0f, 1f, animationSpec = tween(NxMotion.FADE)) { _, _ -> }
        withFrameNanos { }
        setupLeaving = false
        repeat(3) { withFrameNanos { } }   // Home is laid out for the pad's screen a frame after it is there
        homeIn.animateTo(1f, tween(NxMotion.FOLLOW, easing = NxMenuEasing))
        setupEnding = false
    }
    val padBefore = remember { booleanArrayOf(padWanted) }
    val menuPad = if (setupLeaving) padBefore[0] else padWanted
    SideEffect { padBefore[0] = menuPad }
    // A pad skin theme (NX Carbon): its pack, for the menu's skin layout (the screen fills the area where it has none).
    // Read only while the pad shows: a handheld's built-in controls never parse a pack or decode its pictures.
    val skinPacks = LocalSkinPacks.current
    val skin = remember(padTheme, skinPacks, menuPad) { if (menuPad) padTheme.skin?.let(skinPacks) else null }
    val look = rememberMenuLook(state, screen)   // the accents and the launcher chrome's settings, likewise
    LaunchedEffect(controllerConnected) { state.onControllerConnected(controllerConnected) }   // a Shortcuts bind row's line
    val touchscreen = rememberHasTouchscreen()   // for a game list's Recent, Search and Layout icons
    // Bars and the cutout above and below only (the side cutout is in each page's inset: [nxPageInset]), never the IME: the shell must not shrink for a keyboard, Android's or NX's (NxModal pads for it where needed).
    Box(Modifier.fillMaxSize().background(NxDefaults.colors.background).onAnyTouch(state::onTouch).windowInsetsPadding(nxScreenInsets())) {
        HandheldShell(
            controllerConnected = controllerConnected,
            showPad = menuPad,   // Pad skin Off: the menus full screen, no on-screen pad ([AppState.menuPadShown])
            skin = skin,
            skinPad = { m, placement, picture, parts -> PadVibrationProvider(padVibration) { SkinPad(placement, picture, parts, onPadEvent, m) } },
            // the Fold's inner screen and tablets upright: the menu below, the top screen in the skin's frame above the hinge
            tablet = tabletWindow,
            twoScreens = !displayDualMenu,
            top = { m -> Box(m) { MenuTopScreen(state, inSkin = true) } },
            onTwoScreens = state::onSkinDualMenu,
            screen = { m ->
                NxTheme(colors = look.colors) {
                    val footer = footerModeFor(controllerConnected, LocalPadBelow.current)
                    // AppState needs it too: its chrome ([AppState.launcherChrome]) follows whether Button hints' Hide is in effect.
                    LaunchedEffect(footer) { state.onFooterMode(footer) }
                    // Onboarding's customise pages follow the device: the pad is a choice only without a controller (a
                    // clip-on counts too: the menu shows no skin with one, so its page would preview nothing).
                    val portrait = LocalPortrait.current
                    LaunchedEffect(portrait, controllerConnected) { state.onPadContext(portrait, controllerConnected) }
                    MenuLocals(state, look, footer, touchscreen, controllerConnected) {
                        // A parent with the full menu while Kids Mode is on: the bar above every page, its button back to Kids Mode.
                        val kidsMode by state.kidsModeState.collectAsState()
                        Box(m) {
                        Column(Modifier.fillMaxSize()) {
                        if (kidsMode == KidsMode.Parent) KidsParentBar(state::kidsEndParent)
                        Box(Modifier.weight(1f).fillMaxWidth().onGloballyPositioned {
                            val at = it.positionInWindow()
                            val window = it.findRootCoordinates().size
                            state.onContentArea(PxRect(at.x, at.y, it.size.width.toFloat(), it.size.height.toFloat()), window.width, window.height)
                        }) {
                            // The window decides whether Settings splits; AppState needs it for RIGHT on a category.
                            val split = settingsSplit(splitWindow())
                            LaunchedEffect(split) { state.onSettingsSplit(split) }
                            val tablet = settingsTablet(splitWindow(), menuBarHeight(), LocalInSkin.current)
                            LaunchedEffect(tablet) { state.onSettingsTablet(tablet) }
                            // Only a [NavStep] changes the key: every other screen change (a refresh, Settings, a menu) swaps the page in place.
                            val shown = remember { HashMap<Int, Screen>() }   // each page's screen as last shown, so the one sliding out keeps its own
                            val minimalMorph = remember { MinimalMorph() }   // where a Minimal morph to the next page starts
                            val tabSwipe = remember { TabSwipe() }   // a main menu page dragged between tabs ([tabSwipe])
                            AnimatedContent(
                                targetState = nav.seq, transitionSpec = { pageTransition(nav.motion) },
                                modifier = Modifier.fillMaxSize().clipToBounds(), label = "page",
                            ) { seq ->
                                val live = seq == nav.seq
                                val page = if (live) screen.also { shown.keys.removeAll { k -> k < seq - 2 }; shown[seq] = it } else shown[seq]
                                // The page's selection and resume info: the live ones while it shows, then the last it showed.
                                val isLive = rememberUpdatedState(live)
                                val pageSelection = remember { liveOrLast(isLive, selection) }
                                val pageResume = remember { liveOrLast(isLive, resumeInfo) }
                                // How this page came in, for a Minimal morph ([NavMotion.MINIMAL_FORWARD], [NavMotion.MINIMAL_BACK]).
                                val minimalPage = remember { MinimalPage(minimalMorph, isLive, nav.motion) }
                                val setupIn = if (live && nav.motion == NavMotion.SETUP_DONE) Modifier.graphicsLayer {
                                    alpha = homeIn.value
                                    translationY = (1f - homeIn.value) * SETUP_DONE_RISE.toPx()
                                } else Modifier
                                Box(setupIn.fillMaxSize()) { CompositionLocalProvider(LocalMinimalPage provides minimalPage, LocalTabSwipe provides tabSwipe) {
                                    // The main menu's tabs side by side for a sideways swipe ([TabPager]); the info is the current map for both pages.
                                    if (live && page != null && pagedTabs(page) != null) TabPager(state, page, pageSelection, pageResume, gameInfo, isLive, tabSwipe)
                                    else page?.let { PageContent(state, it, pageSelection, pageResume, gameInfo, isLive) }
                                } }
                                // The page sliding out takes no taps: they would act on the page sliding in.
                                if (!live) Box(Modifier.fillMaxSize().inert())
                            }
                            // A grown card is the game's whole picture, which the game shows with no frame over it.
                            val framed = animateFloatAsState(if ((screen as? Screen.Switcher)?.grown == true) 0f else 1f, NxMotion.fade(), label = "frame")
                            ScreenEdges(Modifier.graphicsLayer { alpha = framed.value })
                            // The Netplay side panel over the game list it was opened on; kept mounted so SlidePanel animates out.
                            NetplayOverlay(state, netplayPage?.value)
                            // Kept for its fade once the load is over ([NxOverlayExit]), the last message with it. The wait for a
                            // game's start ends as the game comes up over the menu, which holds still under it: no fade.
                            NxOverlayExit(loadingMessage.takeIf { loading }) { NxLoadingOverlay(it) }
                            if (!loading && launchWaiting) NxLoadingOverlay(LAUNCH_WAIT_TEXT)
                            // An installed library's Android games question over the menu (first setup asks it as a step). A one-time
                            // answer: a scrim tap does not give it, and AppState ignores answers in its first moments.
                            androidGamesAsk?.takeUnless { setupEnding }?.let { ask ->
                                NxDialog(ask.title, ask.text, onConfirm = { state.answerAndroidGames(true) }, confirmLabel = "Yes",
                                    onCancel = { state.answerAndroidGames(false) }, cancelLabel = "Not now", scrimDismisses = false)
                            }
                            // "Keep Download Play?" over an empty DS or 3DS console. It lights its own button: B closes it
                            // unanswered (asked again next visit), so neither B nor a scrim tap may mean Hide.
                            downloadPlayAsk?.takeUnless { setupEnding }?.let { ask ->
                                NxDialog(ask.title, ask.text, onConfirm = { state.answerDownloadPlay(keep = true) }, confirmLabel = DownloadPlayAsk.KEEP,
                                    onCancel = { state.answerDownloadPlay(keep = false) }, cancelLabel = DownloadPlayAsk.HIDE, scrimDismisses = false, buttonFocus = ask.focus)
                            }
                            // A first-launch tip ([FirstTip]): Got it until the next launch, or Don't show again.
                            firstTip?.takeUnless { setupEnding }?.let { tip ->
                                NxDialog(tip.title, tip.text, onConfirm = { state.answerTip(hide = false) }, confirmLabel = FIRST_TIP_CLOSE,
                                    onCancel = { state.answerTip(hide = true) }, cancelLabel = FIRST_TIP_HIDE, scrimDismisses = false)
                            }
                            // A newer release, asked once a day at most over the menu; Not now silences that version.
                            updatePopup?.takeUnless { setupEnding }?.let { r ->
                                NxDialog("Update available", updateText(r), onConfirm = { state.answerUpdate(true) }, confirmLabel = "Update",
                                    onCancel = { state.answerUpdate(false) }, cancelLabel = "Not now", scrimDismisses = false)
                            }
                            PageOverlays(state, chooser, error, notice)
                        }
                        }
                        // This window is in the hands: the NX keyboard lies over the pages' bottom (over the drawn pad when one
                        // shows, below), so the page under a prompt keeps its size and place while it types.
                        if (keyboard && !menuPad) NxKeyboardBar(state, Modifier.align(Alignment.BottomCenter))
                        }
                    }
                }
            },
        )
        // A drawn pad: the keyboard covers it while it types (taps on the keys or a controller), leaving the screen its
        // full height for the prompt's box; a phone's screen above the pad is too short for both.
        if (keyboard && menuPad) Box(Modifier.align(Alignment.BottomCenter)) {
            NxTheme(colors = look.colors) { MenuLocals(state, look, footerModeFor(controllerConnected, false), touchscreen, controllerConnected) { NxKeyboardBar(state) } }
        }
    }
}

/**
 * [content] on Settings' insets: the plates' edges on both sides (the title and the rows' words then sit on the words'
 * edge, [nxListInset] in), the hint bar on that same edge, as the RetroAchievements split's right page.
 */
@Composable
private fun PlateInsetPage(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(start = settingsPlateStart(), end = settingsPlateEnd())) {
        CompositionLocalProvider(LocalNxHintBarStart provides nxListInset(), content = content)
    }
}

/**
 * Lets go of the pictures a layout no longer draws ([pictureRelease]) when the player switches a tab or the game lists to
 * a layout, or Consoles background or List art to a value, that draws fewer kinds ([AppState.picturesDrawn]). Settings
 * are plain properties, re-read on every screen and on each layout pick ([AppState.layoutPicks]) and List art change; moving between pages and
 * tabs changes no setting, so it never releases. Once the switch has been drawn: the new layout's painters then hold
 * what it shows, and a painter keeps drawing its picture whatever the cache drops. Its own scope, so a screen change
 * recomposes this alone.
 */
@Composable
private fun ReleaseUndrawnPictures(state: AppState) {
    val screen by state.screen.collectAsState()
    val art by state.artLayout.collectAsState()
    val picks by state.layoutPicks.collectAsState()   // a pick with no dropdown to close leaves the screen as it was
    val drawn = remember(screen, art, picks) { state.picturesDrawn() }
    val settled = remember { arrayOf(drawn) }   // what the last settled layouts drew; a switch undone before it settles releases nothing
    val loader = SingletonImageLoader.get(LocalPlatformContext.current)
    LaunchedEffect(drawn) {
        val release = pictureRelease(settled[0], drawn)
        if (release != PictureRelease.NONE) withFrameNanos { }
        settled[0] = drawn
        when (release) {
            PictureRelease.NONE -> Unit
            PictureRelease.PADS -> releasePads(loader)
            // The image cache alone: every holder is emptied only once the menu is hidden ([PictureHolderSet.onTrim]).
            PictureRelease.ALL -> PictureHolders.release(IMAGE_LOADER_HOLDER, state::pictureReleaseFailed)
        }
    }
}

/**
 * The settings the launcher screens' look reads: Appearance → Accent and Secondary accent ([colors]; Auto follows the
 * accent), Layouts → Button hints, Home stats, the Netplay hint and the other Layouts switches ([toggles]) (the chrome,
 * [launcherChromeFor]).
 */
internal data class MenuLook(
    val colors: NxColors, val buttonHints: Boolean, val homeStats: Boolean,
    val netplayHint: Boolean, val unselectedArt: UnselectedArt = UnselectedArt.DEFAULT,
    val appIconStyle: AppIconStyle = AppIconStyle.DEFAULT, val toggles: LayoutToggles = LayoutToggles.ALL,
)

/** [MenuLook] from the settings. They are plain properties: every change republishes the screen, so it is re-read on each [screen]. */
@Composable
internal fun rememberMenuLook(state: AppState, screen: Screen): MenuLook {
    val accents = remember(screen) { state.settings.accent to state.settings.secondaryAccent }
    val colors = remember(accents) { nxColorsFor(accents.first, accents.second) }
    return remember(screen, colors) {
        val st = state.settings
        MenuLook(
            colors, st.menuButtonHints, st.menuHomeStats,
            st.showNetplayHint, st.unselectedArt, st.appIconStyle,
            layoutToggles(
                st.infoHidden, st.titleHidden, st.menuTabWords, st.menuRecentIcon, st.menuSearchIcon, st.menuTabName,
                st.gameListLayoutOptions, st.gameListAchievementsPanel,
            ),
        )
    }
}

/**
 * The CompositionLocals every launcher screen reads, for the main window's [App] and the second display's
 * [MenuTopScreen] alike: the [footer] mode, the launcher chrome ([launcherChromeFor] from [look] and [footer]), the
 * [touchscreen], whether a physical [controller] is connected and the app icons.
 */
@Composable
internal fun MenuLocals(state: AppState, look: MenuLook, footer: FooterMode, touchscreen: Boolean, controller: Boolean, content: @Composable () -> Unit) {
    // The Info groups hold on a phone's single screen only: on two screens or a tablet everything shows.
    val inSkin = LocalInSkin.current
    val single = !state.dualMenu.collectAsState().value && !settingsTablet(splitWindow(), menuBarHeight(framed = controller || inSkin), inSkin)
    val chrome = remember(look, footer, single) {
        launcherChromeFor(look.buttonHints, footer, look.netplayHint, look.homeStats, look.toggles.phone(single))
    }
    val entry by state.textEntry.collectAsState()
    val nx = state.nxKeyboard
    val keyboard = remember(entry, nx) { PromptKeyboard(entry, state::keyboardTapField, state::promptAnswer, state::keyboardToggleReveal, state.textEntryConfirmLabel, nx) }
    val rowEdges = remember { RowEdges() }
    CompositionLocalProvider(
        LocalRowEdges provides rowEdges,
        LocalPromptKeyboard provides keyboard,
        LocalFooterMode provides footer, LocalLauncherChrome provides chrome, LocalHasTouchscreen provides touchscreen,
        LocalControllerConnected provides controller,
        LocalAppIcons provides state.appIcons, LocalDialogFocus provides state.dialogFocus,
        LocalUnselectedArt provides look.unselectedArt, LocalAppIconStyle provides look.appIconStyle,
        LocalDualMenu provides state.dualMenu.collectAsState().value,
        content = content,
    )
}

/** The Netplay side panel over the game list it was opened on ([page]); it takes every press while it shows. */
@Composable
internal fun NetplayOverlay(state: AppState, page: NetplayPage?) =
    NetplaySheet(
        page, onButton = state::onButton, onSelect = { i -> state.netplay?.select(i) },
        onConnection = { link -> state.netplay?.pickConnection(link) }, onEmulator = { i -> state.netplay?.pickEmulator(i) },
        scrollSteps = state.netplay?.textScroll?.steps,
    )

/**
 * The wall clock for the "Today" / "2 days ago" labels: read once, then again when one of [gameInfo]'s labels turns
 * ([nextWhenChange]), so an idle menu does not keep "Today" a day on. It checks each minute (a coroutine wake, no
 * recomposition) rather than sleeping the whole span, since a suspended device's delay would lag the wall clock. Only
 * while the menu is started: a stopped one (under a game) does not wake; started again, a label that turned meanwhile
 * turns at once. [saves]: the save times a Game Switcher's cards word ("Saved 11 min ago"), whose labels turn it too.
 */
@Composable
internal fun rememberNow(gameInfo: Map<String, GameInfo>, saves: List<Long> = emptyList()): Long {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val now by produceState(nowMs(), gameInfo, saves, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val next = listOfNotNull(nextWhenChange(value, gameInfo.values.mapNotNull { it.lastPlayedAt }), nextSavedChange(value, saves)).minOrNull() ?: break
                while (nowMs() < next) delay((next - nowMs()).coerceIn(1L, 60_000L))
                value = nowMs()
            }
        }
    }
    return now
}

/**
 * [source] while [live], then the last value it gave: a page sliding out keeps its own selection (and resume info), not
 * the new list's. The value is remembered as it is read, and a page reads it wherever it shows it.
 */
internal fun <T> liveOrLast(live: State<Boolean>, source: State<T>): State<T> {
    var last = source.value
    return derivedStateOf(structuralEqualityPolicy()) { if (live.value) source.value.also { last = it } else last }
}

/**
 * NextUI's page slides (nextui.c, GFX_animateSlidePages): 250 ms, ease-out cubic, both pages moving together. A folder
 * pushes left on A and right on B. The Game Switcher moves the same way NextUI's does, up on open and down on exit, but
 * only part of the way ([SWITCHER_LIFT]), one page fading into the other: a whole screen's height in that time jolts.
 * Setup's end is its own: a fade out, then Home's fade in ([NavMotion.SETUP_DONE]).
 */
private const val NX_PAGE_SLIDE_MS = 250
/** How far the page and the Game Switcher move as one gives way to the other: a share of the height, one over this. */
private const val SWITCHER_LIFT = 4
/** The page coming in for the Game Switcher's move starts its fade this long after the one leaving, so the two are never both plain to see. */
private const val SWITCHER_FADE_LAG_MS = 50
private val NOTICE_RISE = 8.dp
/** How far Home rises into place as it fades in, once setup's last page has faded away. */
private val SETUP_DONE_RISE = 8.dp

private fun pageTransition(motion: NavMotion): ContentTransform {
    val spec = tween<IntOffset>(NX_PAGE_SLIDE_MS, easing = EaseOutCubic)
    return when (motion) {
        NavMotion.FORWARD -> slideInHorizontally(spec) { it } togetherWith slideOutHorizontally(spec) { -it }
        NavMotion.BACK -> slideInHorizontally(spec) { -it } togetherWith slideOutHorizontally(spec) { it }
        NavMotion.SWITCHER_OPEN -> switcherTransition(up = true)
        NavMotion.SWITCHER_CLOSE -> switcherTransition(up = false)
        // Home's own fade in comes after it, once the pad is there ([App]).
        NavMotion.SETUP_DONE -> EnterTransition.None togetherWith fadeOut(NxMotion.fade())
        // A Minimal morph: the pages swap at once, the new one drawing the name's flight ([MinimalFlight]).
        NavMotion.NONE, NavMotion.MINIMAL_FORWARD, NavMotion.MINIMAL_BACK -> EnterTransition.None togetherWith ExitTransition.None
    }
}

private fun switcherTransition(up: Boolean): ContentTransform {
    val from = if (up) 1 else -1
    return slideInVertically(NxMotion.follow()) { from * it / SWITCHER_LIFT } + fadeIn(tween(NxMotion.FADE, SWITCHER_FADE_LAG_MS, LinearEasing)) togetherWith
        slideOutVertically(NxMotion.follow()) { -from * it / SWITCHER_LIFT } + fadeOut(NxMotion.fade())
}

/** A List's game picture (a game list's, List Home's) under a black of this alpha ([ListArtBackground]), so the names read. */
private const val LIST_ART_DIM = 0.68f   // role: a List's game art dim: the picture shows at 32%

/**
 * The tabs [s] pages between ([TabPager]) and the one it shows: a main menu (a [Screen.Systems] tab, the Games tab or
 * the Widgets page) of two tabs or more, no tab pushed over it; null otherwise. The Widgets page stays paged in Edit,
 * so its widget views are not rebuilt; Edit turns its swipe off.
 */
internal fun pagedTabs(s: Screen): Pair<List<MenuCategory>, Int>? = when (s) {
    is Screen.Systems -> if (s.pushed || s.tabs.size < 2) null else s.tabs.map { it.category } to s.tab
    is Screen.Games -> s.tabBar?.takeIf { !it.pushed && it.categories.size > 1 }?.let { it.categories to it.index }
    is Screen.Widgets -> s.tabBar.takeIf { it.categories.size > 1 }?.let { it.categories to it.index }
    else -> null
}

/**
 * The main menu's tabs side by side: the tab showing ([screen]'s) and the ones either side of it, each tab's page its
 * own composition (keyed by its tab), so the page a swipe uncovers is already built before the drag starts and stays
 * when it commits. The pages shift together by [swipe]'s drag, the next tab's just right of the showing one and the
 * previous one's just left; a page beside is drawn only while it is in view and takes no taps, and loads its pictures
 * only from the moment a drag starts uncovering it ([LocalPageView]), so the tabs out of view hold none. Its fixed parts
 * ([pageFixed]) show only on the tab showing, except to and from the Widgets page ([tabFixedParts]). A swipe settles
 * its incoming page to rest first, then commits ([TabSwipe.pending]) so no neighbour page is built mid-slide and the
 * fixed chrome swaps cleanly at the end; L1 / R1 and tab taps cancel any settle and switch at once.
 */
@Composable
private fun TabPager(
    state: AppState, screen: Screen, selection: State<ListSelection>, resume: State<ResumeInfo>,
    gameInfo: State<Map<String, GameInfo>>, live: State<Boolean>, swipe: TabSwipe,
) {
    // Either kind of tab: a Systems tab or the Games tab, each page beside it either kind too ([AppState.tabPage]).
    val (tabs, tab) = pagedTabs(screen) ?: return
    val n = tabs.size
    val scope = rememberCoroutineScope()
    val lastTab = remember { intArrayOf(tab) }
    DisposableEffect(swipe) {
        onDispose {
            swipe.cancelSettle()
            swipe.pending = 0
            swipe.drag = 0f
            swipe.scope = null
        }
    }
    SideEffect {
        swipe.scope = scope
        if (tab != lastTab[0]) {
            lastTab[0] = tab
            swipe.pending = 0
            swipe.cancelSettle()
            swipe.drag = 0f
        }
    }
    val notLive = remember { mutableStateOf(false) }
    val count = rememberUpdatedState(n)
    val showing = rememberUpdatedState(tab)
    val shown = listOf((tab - 1).mod(n), (tab + 1).mod(n), tab).distinct()
    // Asked again on every screen change, but a neighbour that comes back equal keeps its last instance: the pages
    // compare their screen by instance, so a menu step or a search keystroke over this tab would recompose both
    // undrawn neighbours for a copy that says the same.
    val lastBesides = remember { arrayOfNulls<Map<Int, Pair<Screen, ListSelection>?>>(1) }
    val besides = remember(screen, tabs, tab) {
        val last = lastBesides[0]
        shown.filter { it != tab }.associateWith { i -> state.tabPage(i).let { page -> last?.get(i)?.takeIf { it == page } ?: page } }
            .also { lastBesides[0] = it }
    }
    val dragDir by remember(swipe) {
        derivedStateOf {
            if (count.value < 2 || lastTab[0] != showing.value || swipe.drag == 0f) 0
            else if (swipe.drag < 0f) 1 else -1
        }
    }
    val uncoveredTab = if (dragDir == 0) -1 else (tab + dragDir).mod(n)
    val uncoveredPage = if (uncoveredTab >= 0) besides[uncoveredTab] else null
    val uncoveredSelection = remember(uncoveredPage) { mutableStateOf(uncoveredPage?.second ?: ListSelection(0, 0)) }
    BoxWithConstraints(
        Modifier.fillMaxSize().onSizeChanged {
            val w = it.width.toFloat()
            if (swipe.width != 0f && swipe.width != w && swipe.drag != 0f) {
                swipe.cancelSettle()
                swipe.pending = 0
                swipe.drag = 0f
            }
            swipe.width = w
        },
    ) {
        val portrait = maxHeight > maxWidth
        val rawCurrent = tabBackdropTarget(state, screen, selection, portrait)
        val settledTab = remember { intArrayOf(tab) }
        var settledCurrent by remember { mutableStateOf(rawCurrent) }
        val immediate = settledTab[0] != tab || backdropPictureDelayMs(settledCurrent?.url, rawCurrent?.url) == 0L
        val currentBackdrop = if (immediate) rawCurrent else settledCurrent
        LaunchedEffect(tab, rawCurrent) {
            val sameTab = settledTab[0] == tab
            settledTab[0] = tab
            if (sameTab) delay(backdropPictureDelayMs(settledCurrent?.url, rawCurrent?.url))
            settledCurrent = rawCurrent
        }
        val peekingBackdrop = uncoveredPage?.let { tabBackdropTarget(state, it.first, uncoveredSelection, portrait) }
        NxAmbientBackdrop(
            current = currentBackdrop,
            peeking = peekingBackdrop,
            dragging = dragDir != 0,
            swipeProgress = {
                if (swipe.width > 0f && lastTab[0] == showing.value) (abs(swipe.drag) / swipe.width).coerceIn(0f, 1f) else 0f
            },
        )
        for (i in shown) key(tabs[i]) {
            val current = i == tab
            val isCurrent = rememberUpdatedState(current)
            val page = rememberUpdatedState(i)
            // Hidden until it shows or a drag uncovers it ([tabPageView]); a commit's leftover drag (from [lastTab]) uncovers nothing.
            val view by remember(swipe) { derivedStateOf { tabPageView(count.value, showing.value, page.value, swipe.drag, lastTab[0]) } }
            val categories = rememberUpdatedState(tabs)
            val fixed = remember(swipe) { derivedStateOf { tabFixedParts(categories.value, showing.value, page.value, swipe.drag, lastTab[0]) } }
            // Where it sits: the showing page at 0, the next one a page right, the previous a page left (with two tabs,
            // the other is both: on the side the drag uncovers).
            val side = rememberUpdatedState(if (current) 0 else if (i == (tab + 1).mod(n)) 1 else -1)
            val both = rememberUpdatedState(!current && n == 2)
            val slide = remember(swipe) {
                PageSlide(
                    shift = { w -> (if (both.value) (if (swipe.drag > 0f) -1 else 1) else side.value) * w + swipe.drag },
                    fixed = { fixed.value },
                    width = { swipe.width },
                )
            }
            // A page beside: as AppState would show that tab, on its remembered row.
            val beside = if (current) null else besides[i]
            val pageSelection = if (beside == null) selection else remember(beside) { mutableStateOf(beside.second) }
            // Only the tab showing has the Minimal morph: a page beside, composed first, would play it out of sight.
            val minimalPage = LocalMinimalPage.current.takeIf { current }
            CompositionLocalProvider(LocalPageSlide provides slide, LocalPageView provides view, LocalMinimalPage provides minimalPage) {
                Box(
                    Modifier.fillMaxSize().zIndex(if (current) 1f else 0f)
                        .graphicsLayer { translationX = slide.shift(size.width) }
                        .drawWithContent {
                            // Always draw the current page so its [pageFixed] chrome stays visible through the commit boundary;
                            // draw a neighbour only while it is uncovered in view.
                            val x = slide.shift(size.width)
                            if (isCurrent.value || (x > -size.width && x < size.width)) drawContent()
                        },
                ) {
                    PageContent(state, beside?.first ?: screen, pageSelection, resume, gameInfo, if (current) live else notLive, ambientBackdrop = true)
                    if (!current) Box(Modifier.fillMaxSize().inert())
                }
            }
        }
    }
}

/** A main menu tab's ambient backdrop picture, or null when that tab does not show a Backdrop picture. */
@Composable
private fun tabBackdropTarget(
    state: AppState,
    s: Screen,
    selection: State<ListSelection>,
    portrait: Boolean,
): BackdropTarget? {
    val dual = LocalDualMenu.current
    val art = state.artLayout.collectAsState().value
    state.dualMenu.collectAsState().value
    state.layoutPicks.collectAsState().value
    val style = state.styleOf(s)
    return when (s) {
        is Screen.Systems -> {
            val category = s.category ?: MenuCategory.HOME
            val consoleArt = state.settings.consoleArt
            val sysPortrait = LocalPortrait.current
            val homeBackdrop = art.homeBackdrop && !dual
            val bg by remember(s, style, consoleArt, sysPortrait, selection, homeBackdrop) {
                derivedStateOf(structuralEqualityPolicy()) {
                    menuBackground(style, category, s.rows.getOrNull(selection.value.index), consoleArt, sysPortrait, homeBackdrop)
                }
            }
            (bg as? MenuBackground.Backdrop)?.url?.let { BackdropTarget(it) }
        }
        is Screen.Games -> {
            if (gameListBack(style, art.picture && !dual) != GameListBack.BACKDROP) null
            else {
                val picture by remember(s, portrait, selection) {
                    derivedStateOf(structuralEqualityPolicy()) {
                        s.entries.getOrNull(selection.value.index)?.let { e ->
                            gameBackground(e)?.let { BackdropTarget(it, portrait && isWideArt(e, it)) }
                        }
                    }
                }
                picture
            }
        }
        else -> null
    }
}

/** An update dialog's body: the version line, then the release's first paragraph when it has one. */
private fun updateText(r: AppRelease): String = "NX Redux ${r.version}" + if (r.notes.isNotBlank()) "\n\n${r.notes}" else ""

/**
 * A value row's picker, About's update confirm, the Problem dialog and the notice, over the focused page (a tool's on
 * the top screen: [MenuTopScreen]).
 */
@Composable
internal fun BoxScope.PageOverlays(state: AppState, chooser: ValueChooser?, error: String?, notice: String?) {
    // A touch value row's picker (the in-game menu's).
    NxOverlayExit(chooser) { c -> NxSettingPicker(c.title, c.labels, c.current, c.selected, onPick = state::chooseValue, onDismiss = state::closeChooser) }
    val settingInfo by state.settingInfo.collectAsState()   // a Settings row's full description
    NxSettingInfoPopup(settingInfo?.let { p -> NxHelpText(p.title, p.text, p.scrollSeq, p.scrollDir) }, onClose = state::closeSettingInfo)
    // About's Update to: here, so it shows on whichever screen Settings is on.
    val updateConfirm by state.updateConfirm.collectAsState()
    NxOverlayExit(updateConfirm) { r ->
        NxDialog("Update to ${r.version}", updateText(r), onConfirm = { state.answerUpdateConfirm(true) }, confirmLabel = "Update",
            onCancel = { state.answerUpdateConfirm(false) }, cancelLabel = "Cancel", scrimDismisses = false)
    }
    NxOverlayExit(error) { NxDialog("Problem", it, onConfirm = state::dismissError) }
    val pageMessage by state.message.collectAsState()
    NxOverlayExit(pageMessage) { (title, text) -> NxDialog(title, text, onConfirm = state::dismissMessage) }
    // The source is null by the time it fades out: the words it last showed are kept for that.
    val noticeKept = remember { arrayOfNulls<String>(1) }
    if (notice != null) noticeKept[0] = notice
    val risePx = with(LocalDensity.current) { NOTICE_RISE.roundToPx() }
    AnimatedVisibility(
        notice != null, modifier = Modifier.align(Alignment.TopCenter),
        enter = fadeIn(NxMotion.settle()) +
            slideInVertically(NxMotion.settle()) { -risePx },
        exit = fadeOut(NxMotion.quick()),
    ) {
        Text(
            noticeKept[0].orEmpty(), color = LocalNxColors.current.main, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.notice, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp).background(LocalNxColors.current.modalPanel, RoundedCornerShape(12.dp)).padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

/**
 * A page's background and screen; the background slides with it, as NextUI slides the whole captured screen.
 * [selection] and [resume] are read only where they show (the background, and inside the screens: the selected tile,
 * the caption, the header, the hints), so a selection change does not recompose the whole page. [live]: whether this
 * is the page showing (false while it slides out).
 */
@Composable
internal fun PageContent(
    state: AppState, page: Screen, pageSelection: State<ListSelection>, resume: State<ResumeInfo>,
    info: State<Map<String, GameInfo>>, live: State<Boolean>, ambientBackdrop: Boolean = false,
) {
    val allInfo by info
    val saves = (page as? Screen.Switcher)?.entries.orEmpty().mapNotNull { it.resume.savedAt }
    val now = rememberNow(allInfo, saves)
    // A game's own Game Settings is a modal over the game list it came from: that list is the page drawn here, as it was
    // (the same composition group, so its list state survives the modal), on the selection it had; the modal goes on top.
    val under = if (gameSettingsModal(page)) state.gameSettingsUnder() else null
    val s = under?.first ?: page
    // Every page draws from the whole game info; each page's Info group picks what shows ([shownInfo]).
    val gameInfo = allInfo
    // The stored facts land as each game is first highlighted: read only where a caption shows them, not by the page.
    val storedMeta = state.gameMeta.collectAsState()
    val toggles = LocalLauncherChrome.current.toggles
    val meta = { GameMeta(storedMeta.value, shown = true) }
    val frozen = remember(under) { under?.let { mutableStateOf(it.second) } }
    val selection: State<ListSelection> = frozen ?: pageSelection
    // Its hint bars step out from under a typed prompt's keyboard, read from the page's own screen ([textEntryOpen]),
    // and from a game list's art panel name prompt, which the screen does not hold.
    val artNaming = state.artNameDraft.collectAsState().value != null && state.artPanel.collectAsState().value != null &&
        (page is Screen.Games || page is Screen.Systems && page.category == MenuCategory.HOME)
    CompositionLocalProvider(LocalNxPageTyping provides (textEntryOpen(page) || artNaming)) {
        Box(Modifier.fillMaxSize()) {
            state.dualMenu.collectAsState().value   // read so the page redraws in a game list's dual screen layout ([AppState.styleOf])
            state.layoutPicks.collectAsState().value   // and in a layout just picked
            val style = state.styleOf(s)   // this page's own: a page sliding out keeps its style while the next one's may differ
            val orientation = state.orientationOf(s)   // likewise its orientation
            // A Grid reports its columns only while its page is the one showing (a page sliding out never overwrites the count).
            // Equal, not the same object: a main menu tab's page laid out beside the one showing (its swipe's neighbour) holds an
            // equal copy of the screen, and keeps it once it shows, so an identity check would drop its reports for good.
            // Keyed on [live] too: the page sends its reports again when it starts showing ([HomeGridScreen]).
            val shows = live.value
            val onGridLayout: (Int) -> Unit = remember(s, shows) { { columns -> if (state.screen.value == s) state.onGridLayout(columns) } }
            val onHomeLayout: (HomeFrame) -> Unit = remember(s, shows) { { f -> if (state.screen.value == s) state.onHomeLayout(f) } }   // likewise Home's body frame
            val homeView = state.homeView.collectAsState()   // what Home draws beside its rows
            val homeHeld = state.homeHeld.collectAsState()
            val homeSheet = state.homeToolsSheet.collectAsState()
            val index = { selection.value.index }
            val minimalOpening = state.minimalOpening.collectAsState()   // a Minimal page's row being opened (its page draws the band)
            // Full-height background behind everything (list, scroll arrows, hint bar).
            PageBackground(state, s, style, selection, live, ambientBackdrop)
            when (s) {
                is Screen.PermissionsStep -> WithIndex(selection) { val (t, b) = remember(s) { state.setupChrome() }; PermissionsStepScreen(s, t, b, it, state::select, state::setupStepRow, state::onButton) }
                is Screen.FilePicker -> WithIndex(selection) { FilePickerScreen(s, it, state::select, { state.openSelected() }, onHint = state::onButton, onDraft = state::filePickerDraft) }
                is Screen.PickFolder -> WithIndex(selection) { val (t, b) = remember(s) { state.setupChrome() }; PickFolderScreen(s, state.homeFolderName, t, b, it, state::select, state::setupStepRow, state::onButton) }
                is Screen.Onboarding -> WithIndex(selection) { val edit by state.rowEdit.collectAsState(); OnboardingScreen(s, it, state::select, state::onboardingRow, editing = rowEditIndex(s, edit, it), onHint = state::onButton, onSetting = state::onboardingSettingEvent, onDraftKey = state::onboardingDraftKey, onDraftUser = state::onboardingDraftUser, onDraftPassword = state::onboardingDraftPassword, pictureScroll = state.onboardingPictureScroll, onPictureView = state::onOnboardingPictureView) }
                is Screen.HomeStorage -> WithIndex(selection) { HomeStorageScreen(s, remember(s) { state.homeStorageText(s) }, it, state::select, state::homeStorageRow, state::onButton) }
                is Screen.BiosImportResult -> WithIndex(selection) { BiosImportResultScreen(s, it, state::select, { state.biosResultDone() }, state::onButton) }
                Screen.AddFirstExtra -> WithIndex(selection) { val (t, b) = remember(s) { state.setupChrome() }; AddFirstExtraScreen(t, b, it, state::select, state::setupStepRow, state::onButton, note = remember(s) { state.setupNote() }) }
                is Screen.FolderSummary -> WithIndex(selection) { val (t, _) = remember(s) { state.setupChrome() }; FolderSummaryScreen(s, t, it, state::select, state::setupStepRow, state::onButton, note = remember(s) { state.setupNote() }) }
                is Screen.AndroidGamesStep -> WithIndex(selection) { val (t, b) = remember(s) { state.setupChrome() }; AndroidGamesStepScreen(s.ask, t, b, it, state::select, state::setupStepRow, state::onButton) }
                Screen.Loading -> Box(Modifier.fillMaxSize())
                // Kids Mode's pages: the tiles while Locked, the parent's PIN and the unlock sheet after it.
                Screen.KidsHome -> WithIndex(selection) {
                    val tiles by state.kidsTiles.collectAsState()
                    val mode by state.kidsModeState.collectAsState()
                    KidsHomeScreen(tiles, it, mode, state::kidsNow, state::kidsOpenApp, state::kidsLockPressed, state::onKidsColumns)
                }
                is Screen.KidsPin -> WithIndex(selection) {
                    KidsPinScreen(s, it, state::kidsNow, onKey = state::kidsPinTap)
                }
                Screen.KidsUnlock -> WithIndex(selection) { KidsUnlockScreen(it, state::kidsUnlockChip, state::kidsOpenFullMenu, state::kidsOpenSettings, state::onKidsUnlockColumns) }
                // A parent's Kids Mode pages: setup's steps (and Allowed apps), a day's play time.
                is Screen.KidsSetup -> WithIndex(selection) { KidsSetupScreen(s, it, state::select, state::kidsSetupRow, state::kidsSetupSetting, state::onButton) }
                is Screen.KidsDayEdit -> WithIndex(selection) { KidsDayEditScreen(s, it, state::select, state::kidsDayRow, state::kidsDaySetting, state::onButton) }
                // layoutKey: the tab or list laid out, not the Screen: a republish of the same page (a context menu opening or
                // closing, another tab rebuilt) must not snap a carousel or backdrop mid-glide; its own tiles changing still do.
                is Screen.Systems -> {
                    val category = s.category
                    val layoutChoices = remember(category) { category?.let(MenuTabLayouts::choices).orEmpty() }
                    val canLayout = state.settings.gameListLayoutOptions && layoutChoices.isNotEmpty()
                    val layoutInUse = category?.takeIf { layoutChoices.isNotEmpty() }?.let {
                        MenuTabLayouts.indexOf(it, MenuStyles.styleOf(state.settings.menuStyles, it), MenuStyles.orientationOf(state.settings.menuOrientations, it), state.settings.homeCarouselAlignment)
                    }
                    val raPanelHome by state.raPanel.collectAsState()
                    val homeArt = state.artLayout.collectAsState().value
                    // The Details panel is offered on Home's highlighted game where it has something to show. Its stored facts
                    // and achievements land after the highlight: read here as state, so the icon and hint follow them.
                    val homeMeta = state.gameMeta.collectAsState()
                    val homeInfo = state.gameInfo.collectAsState()
                    val homeDual = state.dualMenu.collectAsState()
                    val homePanel by remember(s, selection) {
                        derivedStateOf { homeMeta.value; homeInfo.value; homeDual.value; state.offersPanel(s.rows.getOrNull(selection.value.index).listed()) }
                    }
                    MainMenuScreen(
                        s, index, state::select, { state.openSelected() }, state::selectTab,
                        onSwipeSelect = state::select, onTabSwipe = state::swipeTab, onHint = state::onButton, onLongPress = { state.openContextMenu(it) },
                        style = style, orientation = orientation, onGridLayout = onGridLayout,
                        layoutKey = s.category, homeShown = remember(s) { state.homeTabOn },
                        onHomeLayout = onHomeLayout, homeView = homeView.value,
                        homeHeld = { homeHeld.value },
                        // Most played's facts are its game's.
                        homeGameInfo = { r -> (if (r == MainRow.MostPlayedCard) homeView.value.top?.game else r.game())?.let { homeShownGame(gameInfo[it.path], toggles.home) } },
                        homeStored = { r -> homeRowGame(r, homeView.value)?.let { storedMeta.value[it.path] } },   // Most played's: its game's
                        // Carousel Home's caption: a game's facts and synopsis as a game list's (Most played's are its game's),
                        // Home's Info group picking what shows; none on two screens, where the top screen has the
                        // game's details (the reason line stays).
                        homeFacts = { r -> if (homeDual.value) emptyList() else gameInfoFor(gameInfo, now, homeRowGame(r, homeView.value), full = true, meta()) },
                        homeSynopsis = { r -> if (homeDual.value) null else homeRowGame(r, homeView.value)?.let { g -> firstParagraph(synopsisOf(meta().byPath[g.path]))?.let(::breakAfterHyphens) } },
                        homeNow = { now },
                        homeListBoxed = homeArt.homeList.boxed,
                        homeGridLandscape = homeArt.homeGrid == GridArt.LANDSCAPE,
                        homeCarouselArt = homeArt.homeCarousel,
                        homeCarouselAlignment = homeArt.homeAlignment,
                        homeSheet = homeSheet.value?.let { at -> HomeSheetUi(state.homeSheetTools(), at, state::homeSheetSelect, state::homeSheetOpen, state::homeSheetClose) },
                        canNetplay = { state.canNetplay(s.rows.getOrNull(selection.value.index).listed()) },
                        canResume = { resume.value.canResume },
                        // Home on a game with details: its Details panel, by the info icon or X.
                        onPanel = state::toggleRaPanel.takeIf { s.category == MenuCategory.HOME && homePanel && toggles.detailsIcon },   // Top row → Details icon
                        panelOpen = raPanelHome != null, panelLabel = panelLabel(state.dualMenu.collectAsState().value),
                        raSignedIn = state.settings.raToken != null,
                        controllerArt = state.settings.consoleArt == ConsoleArt.CONTROLLER,
                        minimalOpening = minimalOpening.value?.takeIf { s.category != null && it.page == s.category },
                        canSearch = state.canSearch,
                        onKidsLock = state::kidsParentPressed.takeIf { state.kidsModeState.collectAsState().value is KidsMode.Open },
                        onTopScreen = { state.openTopScreenMenu(); Unit }.takeIf { state.topScreenActions.collectAsState().value },
                        // Per page (s, not the screen now: a sliding-out page keeps its own): the screen carries its hidden tabs
                        // (none over a pushed one), so both follow every rebuild. With none, a long press on a tab word is a plain tap.
                        onTabMenu = state::openTabMenu.takeIf { s.hidden.isNotEmpty() },
                        // Every row has a menu while it holds a hidden tab. Recent and Search are never in it: an icon
                        // stands in for a hidden hint.
                        tabMenu = s.hidden.isNotEmpty(),
                        dual = state.dualMenu.collectAsState().value,
                        onLayout = state::toggleLayoutMenu.takeIf { canLayout },
                        layoutOpen = s.layoutMenu != null,
                        layoutGlyph = layoutInUse?.takeIf { canLayout }?.let { layoutChoices[it].glyph },
                    )
                    NxOverlayExit(s.layoutMenu) { at ->
                        if (category != null && layoutInUse != null) {
                            PageLayoutPanel(
                                look = GameListLook.of(state.settings, category),
                                spec = PageLayoutSpec.of(category),
                                dual = state.dualMenu.collectAsState().value.let { state.acrossOnly(category) },
                                highlighted = at,
                                onPick = state::pickLayoutItem, onStep = state::stepLayoutRow,
                                onDismiss = state::closeLayoutMenu,
                                top = MENU_ICONS_TOP + MENU_ICONS_ROW - menuTopLift(),
                            )
                        }
                    }
                    // Home's Details and Art panels over its page, as a game list's.
                    if (s.category == MenuCategory.HOME) {
                        val artPanelHome by state.artPanel.collectAsState()
                        val artNameDraftHome by state.artNameDraft.collectAsState()
                        RaPanelOverlay(
                            raPanelHome.takeIf { state.screen.value === s }, onRow = state::openRaPanelRow, onButton = state::onButton,
                            onTab = state::selectRaPanelTab, scroll = state.raPanelScroll,
                        )
                        ArtPanelOverlay(
                            artPanelHome.takeIf { state.screen.value === s },
                            onTap = state::artPanelTap, onTab = state::artPanelTab, onHint = state::onButton, onDismiss = state::closeArtPanel, scrollSteps = state.artPanelScroll,
                        )
                        artNameDraftHome?.takeIf { artPanelHome != null }?.let {
                            NxTextPrompt("Search another name", it, state::artNameDraft, onConfirm = { state.onButton(NxButton.A) }, onCancel = { state.onButton(NxButton.B) })
                        }
                    }
                    MenuOverlay(state, s.menu.takeIf { state.screen.value === s })
                    s.search?.let { NxTextPrompt("Search", it, state::searchDraft, onConfirm = { state.onButton(NxButton.A) }, onCancel = { state.onButton(NxButton.B) }) }
                }
                is Screen.Games -> GamesPage(state, s, selection, resume, gameInfo, now, shows)
                is Screen.Widgets -> WidgetsPage(state, s, selection)
                // Only the picker showing reports its columns.
                is Screen.WidgetPicker -> SettingsHintBar {
                    val onColumns: (Int) -> Unit = remember(s) { { columns -> if (state.screen.value === s) state.onWidgetPickerColumns(columns) } }
                    WithIndex(selection) { WidgetPickerScreen(s, it, state.widgetHost, state::widgetFirstSize, state::select, { state.openSelected() }, onColumns, state::onButton) }
                }
                is Screen.Switcher -> GameSwitcherCarousel(
                    s, state::onButton, onSelect = state::onSwitcherSelect, busy = state::launchInFlight, onGrown = state::onSwitcherGrown, now = now, backdropArt = state.artLayout.collectAsState().value.backdrop,
                )
                // The other screens take the index as a value: [WithIndex] reads it, so only the screen recomposes.
                // Settings: two panes on a wide landscape window (the root on the left, its pages on the right), else one page.
                is Screen.Settings, is Screen.EmulatorList, is Screen.EmulatorConsoles, is Screen.EmulatorOptions, is Screen.SettingsMenu, is Screen.ToolApps ->
                    // A game's own Game Settings: a modal over the game list it came from, the list dimmed and inert behind it.
                    if (gameSettingsModal(s)) Unit   // no list to draw under it: the modal alone (below)
                    // Its bars' hints start on the section words' edge, in line with the text above them.
                    else SettingsHintBar {
                        if (settingsSplitView(splitWindow(), s)) SettingsSplitScreen(state, s, selection) { SettingsPage(state, s, selection, titled = true) }
                        else NarrowSettingsPage(state, s, selection)
                        (s as? Screen.Settings)?.nameDraft?.let { NxTextPrompt("Player name", it, state::playerNameDraft, onConfirm = { state.onButton(NxButton.A) }, onCancel = { state.onButton(NxButton.B) }) }
                    }
                // Cheats & Patches and RetroAchievements: the Settings root's look, so the Settings hint bar rules too.
                is Screen.CheatDb -> state.cheatDb?.let { c -> SettingsHintBar { WithIndex(selection) { CheatDbScreen(s, c, it, state::select, { state.openSelected() }, onHint = state::onButton, onEnding = { e -> state.cheatDbEnding = e }) } } } ?: Box(Modifier.fillMaxSize())
                Screen.DeviceSync -> state.deviceSync?.let {
                    val setup by state.syncSetup.collectAsState()
                    // The Settings root's look: its hints start at the words' edge.
                    CompositionLocalProvider(LocalNxHintBarStart provides settingsSectionStart(), LocalNxHintBarEnd provides nxPageInset().end) {
                        DeviceSyncScreen(it, onHint = state::onButton, setup = setup, onSetupTap = state::syncSetupTap)
                    }
                } ?: Box(Modifier.fillMaxSize())
                is Screen.RetroAchievements -> state.achievements?.let { c ->
                    SettingsHintBar {
                        RaPageWithProfile(state, c, split = settingsSplit(splitWindow())) { showHints ->
                            WithIndex(selection) { RetroAchievementsScreen(c, it, state::select, { state.openSelected() }, onHint = state::onButton, showHints = showHints) }
                        }
                    }
                } ?: Box(Modifier.fillMaxSize())
                // On Settings' insets like Game Tracker: the title and list on the hint bar's edge, as the other tool pages.
                is Screen.RaDownload -> state.achievements?.let { c ->
                    Box(Modifier.fillMaxSize().padding(start = settingsPlateStart(), end = settingsPlateEnd())) {
                        CompositionLocalProvider(LocalNxHintBarStart provides nxListInset()) {
                            WithIndex(selection) { RaDownloadScreen(s, c, it, state::select, {}, onHint = state::onButton) }
                        }
                    }
                } ?: Box(Modifier.fillMaxSize())
                is Screen.GameTime -> PlateInsetPage {
                    WithIndex(selection) { GameTimeScreen(s, it, state::select, { state.openSelected() }, state::gameTimeSelectModal, onHint = state::onButton) }
                }
                // A game's sessions: on a split window beside the tracker list (the RetroAchievements column browser's rule); else one page.
                is Screen.GameTimeSessions ->
                    if (gameTimeSplitView(splitWindow(), s)) GameTimeSplitScreen(state, s, selection)
                    else PlateInsetPage { WithIndex(selection) { GameTimeSessionsScreen(s, it, state::select, onHint = state::onButton) } }
                // The RetroAchievements levels: on a split window a column browser, the level it came from on the left (the
                // same rule as the two-pane Settings); else one page.
                is Screen.RaConsoles, is Screen.RaGames, is Screen.RaGame, is Screen.RaAchievement, is Screen.RaSettings, Screen.RaProfile ->
                    if (raSplitView(splitWindow(), s)) RaSplitScreen(state, s) { RaLevelPage(state, s, selection, split = true) }
                    else if (s is Screen.RaAchievement || s is Screen.RaProfile) RaLevelPage(state, s, selection, split = false)   // its own detail page
                    else SettingsHintBar { NarrowRaPage(state, s, selection) }
                // Artwork and its pages: on a split window Settings' wide stage (its words on the left, the page or the
                // highlighted word's preview on the right); on a narrow or portrait window one page. Either way the Settings
                // look: the hint bar starts at the words' edge, as Settings'.
                is Screen.Artwork, is Screen.ArtworkConsoles, is Screen.ArtworkProgress, is Screen.ArtworkSettings,
                is Screen.ArtworkReset ->
                    if (artworkSplitView(splitWindow(), s)) SettingsHintBar {
                        ArtworkStageScreen(state, s, selection)
                    }
                    else SettingsHintBar {
                        if (s is Screen.Artwork) WithIndex(selection) { ArtworkScreen(s, state, it, state::select, { state.openSelected() }, onHint = state::onButton) }
                        else NarrowArtworkPage(state, s, selection)
                    }
            }
            GameSettingsModal(
                (page as? Screen.EmulatorOptions)?.takeIf(::gameSettingsModal), pageSelection, state.rowEdit,
                onSelect = state::select, onOpen = { state.openSelected() }, onClose = state::closeGameSettings,
                onSetting = state::settingEvent, onTruncated = state::onSettingInfoTruncated,
            )
        }
    }
}

/**
 * A game list page ([Screen.Games]) with all its overlays: the list in the game list style, the Details panel, the
 * Layout dropdown, the search prompt and the context menu (with its rename / new collection drafts). The single screen's
 * page, and the second display's top screen while the main menu is there ([MenuTopScreen]). [gameInfo]: every game's
 * info, unfiltered; [now]: [rememberNow]'s clock; [live]: the page is the one showing.
 * The Games tab ([Screen.Games.isTab]) is drawn as a game list over the main menu's bottom row ([GameListFrame]): the
 * tab row (or the menu's title row, pushed or alone), a console list's top titled by the highlighted game's console
 * ([gamesTabTitle]), START's prompt (and the Search icon) the main menu's global search, L2 Jump first in the hints.
 */
@Composable
internal fun GamesPage(state: AppState, s: Screen.Games, selection: State<ListSelection>, resume: State<ResumeInfo>, gameInfo: Map<String, GameInfo>, now: Long, live: Boolean = true) {
    state.layoutPicks.collectAsState().value   // read so the page redraws in a layout just picked ([AppState.styleOf])
    val style = state.styleOf(s)
    val orientation = state.pageTablet.collectAsState().value.let { state.orientationOf(s) }   // read so a fold or turn redraws it
    // A Grid reports its columns only while its page is the one showing (a page sliding out never overwrites the count).
    // The Games tab, as a main menu tab: its page beside the one showing in the pager holds an equal copy of the screen and
    // keeps it once it shows, so an equal screen counts, and new reporters when it starts showing make it report again.
    val shows = { shown: Screen -> shown === s || (s.isTab && shown == s) }
    val onGridLayout: (Int) -> Unit = remember(s, live) { { columns -> if (shows(state.screen.value)) state.onGridLayout(columns) } }
    val onPageRows: (Int) -> Unit = remember(s, live) { { rows -> if (shows(state.screen.value)) state.onPageRows(rows) } }   // likewise LEFT / RIGHT's page
    val index = { selection.value.index }
    val minimalOpening = state.minimalOpening.collectAsState()   // a Minimal page's row being opened (its page draws the band)
    val raPanel by state.raPanel.collectAsState()   // the Details panel over the list
    val artPanel by state.artPanel.collectAsState()   // the Fetch art / Change art panel over the list
    val artLayout by state.artLayout.collectAsState()   // Layouts → Art type, Backdrop, List art
    val artNameDraft by state.artNameDraft.collectAsState()   // the art panel game list's name prompt
    val dual by state.dualMenu.collectAsState()   // the menu is on the second display: the top screen has the game's details
    val current = { s.entries.getOrNull(selection.value.index) }
    val chrome = gameListChrome(LocalLauncherChrome.current, dual)
    // The Games page's Info group (every game list's); on two screens none, the top screen holding the game's stats.
    val shown = chrome.toggles.games
    // The stored facts land as each game is first highlighted: read only where the header, caption, tile or panel's
    // icon shows them, so a game's facts landing recomposes those, not this page.
    val storedMeta = state.gameMeta.collectAsState()
    val meta = { GameMeta(storedMeta.value, shown = true) }
    // Unfiltered by the Info toggles: whether the highlighted game has a set decides the dual trophy, not what the list shows.
    val allInfo by state.gameInfo.collectAsState()
    val signedIn = state.hasAchievements
    val panelShown = state.settings.gameListAchievementsPanel
    val hasDetails = { path: String? -> path != null && panelDetailsShown(storedMeta.value[path], dual)?.isEmpty == false }
    val icons = gameListIcons(s.source, s.isTab, state.canSearch, state.settings.gameListLayoutOptions)
    val layoutGlyph = GameListLayouts.inUse(state.settings.gameListStyle, state.settings.carouselArt, state.settings.gameListOrientation, state.settings.gameListVerticalAlignment, dual).glyph
    // The panel is offered for a game with details (from what the menus hold) or achievements to show. Read by the
    // list where its icon, hint and caption tap show ([GameListScreen]'s panelOn), not here.
    val panelIcon = remember(s, selection, allInfo, dual, signedIn, panelShown) {
        derivedStateOf {
            val path = current()?.game?.path
            val info = path?.let { allInfo[it] }
            gameListPanelIcon(gameListPanelIconAvailable(panelOffered(signedIn, hasDetails(path), dual, current()?.system?.android == true, info), panelShown), dual, info)
        }
    }
    // The Games tab: the main menu's bottom row with the tab's hints from its start (by priority, as many as fit).
    val bar = s.tabBar
    val kidsOpen = state.kidsModeState.collectAsState().value is KidsMode.Open   // a Kids play window: the lock icon, as the menu's
    val words = remember(bar) { bar?.let { tabBarWords(it.categories, it.index) } }   // the tab words in capitals, as the menu's
    // A long press on the row: the hidden-tab menu, as on any tab ([AppState.openTabMenu]); the bar carries the hidden tabs
    // (none while pushed), so it follows every rebuild. Kept across recompositions so the game list frame can skip.
    val showBarHints = menuRowHintsShown(chrome.buttonHints, chrome.noBar, s)
    val tabRow: (@Composable (State<List<Hint>>) -> Unit)? = remember(bar, showBarHints, state) {
        if (bar == null) null else { hints ->
            MenuHintsRow(state::onButton, showHints = showBarHints, gamesTab = true, alone = true, pushed = bar.pushed) { hints.value }
        }
    }
    val topTabs: (@Composable (Int) -> Unit)? = remember(bar, words, state) {
        if (bar == null || words == null) null else { icons ->
            MenuTopRow(words.labels, words.selected, { state.selectTab(words.tabOf(it)) }, tabBarTitle(bar), state::openTabMenu.takeIf { bar.hidden.isNotEmpty() }, icons)
        }
    }
    val swipe = Modifier.menuTabSwipe(
        enabled = bar != null && pagedTabs(s) != null && s.menu == null && s.search == null && s.layoutMenu == null,
        style = style, orientation = orientation, selection = { selection.value.index },
        itemCount = { s.entries.size }, onTabSwipe = state::swipeTab,
    )
    // The Games tab's title: the highlighted game's console, read where the title is drawn.
    val titleFor: (() -> String)? = if (s.isTab) remember(s.entries, selection) { { gamesTabTitle(s.entries, selection.value.index) } } else null
    CompositionLocalProvider(LocalLauncherChrome provides chrome) {
        GameListScreen(
            s.source.title, s.entries, index,
            canResume = { resume.value.canResume }, menuAvailable = s.source != ListSource.Hidden,
            canOpen = { current().let { it != null && (s.source == ListSource.Hidden || it.system.core != null || it.system.android) } },
            canNetplay = { state.canNetplay(current()) },
            openLabel = if (s.source == ListSource.Hidden) "Unhide" else "Open",
            onSelect = state::select, onOpen = { state.openSelected() }, onHint = state::onButton,
            onLongPress = { state.openContextMenu(it) }, modifier = swipe,
            showTag = listShowsConsoleTag(s.source), consoleList = (s.source.base as? ListSource.Console)?.system?.unassigned == false,
            emptyText = if (s.source is ListSource.Search || s.source is ListSource.Filtered) "No results" else null,
            // The selected game's info as the Games page's Info group lets it: the captions and the header's fallback.
            info = { shownInfo(gameInfoFor(gameInfo, now, current()?.game, full = true, meta()), shown) },
            // The header's one line: the first element on that the game has ([gameListHeaderLine]).
            headerInfo = { gameListHeaderFor(gameInfo, now, current()?.game, meta(), shown) },
            // A row's card keeps the place the elements on give it, whether the selected game has them or not.
            captionLayoutInfo = { shownInfo(captionLayoutInfo(allInfo, now, current()?.game, storedMeta.value), shown) },
            // Description on: the selected game's synopsis, its first paragraph (some run long), which a vertical stack's
            // caption shows where it has room.
            synopsis = { current()?.game?.let { g -> firstParagraph(synopsisOf(meta().byPath[g.path]))?.let(::breakAfterHyphens) } },
            // A tablet's details area over the Grid and the Carousel, as Home's.
            tablet = remember(allInfo, signedIn, now) { TabletGameFacts({ allInfo[it.game.path] }, { storedMeta.value[it.game.path] }, signedIn, { now }) },
            onFrame = state::onPageFrame,
            style = style, orientation = orientation, alignment = state.settings.gameListVerticalAlignment, onGridLayout = onGridLayout, onPageRows = onPageRows, layoutKey = s.source,
            artBox = artLayout.list.boxed,
            carouselArt = artLayout.carousel, gridArt = artLayout.grid,
            // The Games tab's Search icon is START's there: the global search.
            onSearch = (if (s.isTab) state::openSearch else state::openListSearch).takeIf { icons.search },
            onLayout = state::toggleLayoutMenu.takeIf { icons.layout }, layoutOpen = s.layoutMenu != null,
            layoutGlyph = layoutGlyph.takeIf { icons.layout },
            // Layouts → Details panel Hide: no icon or hint (X and the game's menu still open it).
            onPanel = state::toggleRaPanel, panelOn = { panelIcon.value }, panelOpen = raPanel != null, panelDual = dual,
            minimalOpening = minimalOpening.value?.takeIf { it.page == s.source },
            jumpHint = s.isTab, tabRow = tabRow, topTabs = topTabs,
            onKidsLock = state::kidsParentPressed.takeIf { s.isTab && kidsOpen }, titleFor = titleFor,
        )
    }
    RaPanelOverlay(raPanel.takeIf { state.screen.value === s }, onRow = state::openRaPanelRow, onButton = state::onButton, onTab = state::selectRaPanelTab, scroll = state.raPanelScroll)
    ArtPanelOverlay(
        artPanel.takeIf { state.screen.value === s },
        onTap = state::artPanelTap, onTab = state::artPanelTab, onHint = state::onButton, onDismiss = state::closeArtPanel, scrollSteps = state.artPanelScroll,
    )
    artNameDraft?.takeIf { artPanel != null }?.let {
        NxTextPrompt("Search another name", it, state::artNameDraft, onConfirm = { state.onButton(NxButton.A) }, onCancel = { state.onButton(NxButton.B) })
    }
    NxOverlayExit(s.layoutMenu) { at ->
        PageLayoutPanel(
            look = GameListLook.of(state.settings), spec = PageLayoutSpec.GAME_LIST,
            dual = dual || state.gameListsAcross(), highlighted = at,
            onPick = state::pickLayoutItem, onStep = state::stepLayoutRow,
            onDismiss = state::closeLayoutMenu,
            top = MENU_ICONS_TOP + MENU_ICONS_ROW - menuTopLift(),
        )
    }
    // The Games tab's is START's global search (the main menu's prompt), and so is its results'; any other list's is its own search.
    s.search?.let { NxTextPrompt(if (s.isTab || s.source is ListSource.Search) "Search" else "Search ${s.source.base.title}", it, state::searchDraft, onConfirm = { state.onButton(NxButton.A) }, onCancel = { state.onButton(NxButton.B) }) }
    MenuOverlay(state, s.menu.takeIf { state.screen.value === s })
}

/**
 * Settings on a narrow window (a phone held upright, a landscape window too narrow for the stage), one level at a time:
 * the root is the section block alone; a page below it is the rows block ([settingsNarrowBlock]), its path then its
 * title its first line ([settingsNarrowCrumb]); B (or the back gesture) goes back.
 */
@Composable
private fun NarrowSettingsPage(state: AppState, s: Screen, selection: State<ListSelection>) {
    val crumb = settingsNarrowCrumb(s)
    val block = remember(crumb) { SettingsBlockMode(crumb) }
    CompositionLocalProvider(LocalSettingsBlock provides block.takeIf { settingsNarrowBlock(s) }) {
        SettingsPage(state, s, selection, titled = false)
    }
}

/**
 * An Artwork page below the root on a narrow window, as a narrow Settings page ([NarrowSettingsPage]): the rows block,
 * "Artwork / page" its first line.
 */
@Composable
private fun NarrowArtworkPage(state: AppState, s: Screen, selection: State<ListSelection>) {
    val block = remember { SettingsBlockMode(ARTWORK_TITLE) }
    CompositionLocalProvider(LocalSettingsBlock provides block) {
        WithIndex(selection) { ArtworkScreen(s, state, it, state::select, { state.openSelected() }, onHint = state::onButton, split = true) }
    }
}

/**
 * A RetroAchievements level on a narrow window (its games, a game's achievements, its Settings), as a narrow Settings
 * page: the rows block, "RetroAchievements / page" its first line; Settings' dialogs over it.
 */
@Composable
private fun NarrowRaPage(state: AppState, s: Screen, selection: State<ListSelection>) {
    val block = remember { SettingsBlockMode(RA_TITLE) }
    CompositionLocalProvider(LocalSettingsBlock provides block) { RaLevelPage(state, s, selection, split = true) }
    if (s is Screen.RaSettings) RaSettingsDialogs(s, state, state::onButton)
}

/** A Settings screen drawn as one page (or as the two-pane Settings' focused right pane, [titled]: the split draws its dialog). */
@Composable
private fun SettingsPage(state: AppState, s: Screen, selection: State<ListSelection>, titled: Boolean) {
    val settingTruncated by state.settingInfoTruncated.collectAsState()   // the selected row's cut-off line: its X Info hint
    val rowEdit by state.rowEdit.collectAsState()   // the row the pad is changing
    when (s) {
        is Screen.Settings -> WithIndex(selection) {
            SettingsScreen(s, it, state::select, { state.openSelected() }, onHint = state::onButton, dialog = !titled, onSetting = state::settingEvent, onTruncated = state::onSettingInfoTruncated, truncated = settingTruncated, editing = rowEditIndex(s, rowEdit, it))
        }
        is Screen.EmulatorList -> WithIndex(selection) { EmulatorListScreen(s, it, state::select, { state.openSelected() }, onHint = state::onButton, split = titled || LocalSettingsBlock.current != null) }
        is Screen.EmulatorConsoles -> WithIndex(selection) { EmulatorConsolesScreen(s, it, state::select, { state.openSelected() }, onHint = state::onButton) }
        is Screen.EmulatorOptions -> WithIndex(selection) { EmulatorOptionsScreen(s, it, state::select, { state.openSelected() }, onHint = state::onButton, onSetting = state::settingEvent, onTruncated = state::onSettingInfoTruncated, truncated = settingTruncated, editing = rowEditIndex(s, rowEdit, it), dialog = !titled) }
        is Screen.SettingsMenu -> WithIndex(selection) { SettingsMenuScreen(s, it, state::settingsCategoryTap, hintBar = true, onHint = state::onButton) }
        is Screen.ToolApps -> {
            // Only the drawer showing reports its columns (one sliding out never overwrites the count).
            val onColumns: (Int) -> Unit = remember(s) { { columns -> if (state.screen.value === s) state.onToolAppsLayout(columns) } }
            WithIndex(selection) { ToolAppsScreen(s, it, state::select, { state.openSelected() }, onColumns, onHint = state::onButton, onLongPress = state::openContextMenu) }
            MenuOverlay(state, s.menu.takeIf { state.screen.value === s })
        }
        else -> Unit
    }
}

/** Reads [selection]'s index in its own scope, so a selection change recomposes only [content], not the page around it. */
@Composable
internal fun WithIndex(selection: State<ListSelection>, content: @Composable (Int) -> Unit) = content(selection.value.index)

/**
 * A page's full-height background. It reads [selection] itself, and only through the background it gives (a Grid or
 * Carousel page's is plain whatever is selected), so a selection change recomposes it only when the picture changes.
 * [live]: false on the page sliding out, whose Backdrop picture fades to black as it goes.
 */
@Composable
internal fun PageBackground(
    state: AppState, s: Screen, style: MenuStyle, selection: State<ListSelection>, live: State<Boolean>,
    ambientBackdrop: Boolean = false,
) {
    when (s) {
        is Screen.Systems -> {
            val category = s.category ?: MenuCategory.HOME
            val consoleArt = state.settings.consoleArt
            val portrait = LocalPortrait.current   // List Home's game picture: the screen's shape picks its art
            // Keyed on [selection] too: a page laid out beside the one showing reads a still copy of its row, and swaps
            // to the live one when it starts showing, which the picture must then follow.
            // On two screens no Backdrop picture under the bottom screen's Carousel (its setting kept for one screen).
            val homeBackdrop = state.artLayout.collectAsState().value.homeBackdrop && !LocalDualMenu.current
            val bg by remember(s, style, consoleArt, portrait, selection, homeBackdrop) {
                derivedStateOf(structuralEqualityPolicy()) { menuBackground(style, category, s.rows.getOrNull(selection.value.index), consoleArt, portrait, homeBackdrop) }
            }
            // A List Consoles tab with its controllers: the rows' pads, the ones beside the selection decoded ahead.
            val pads = if (style == MenuStyle.LIST && category != MenuCategory.HOME && consoleArt == ConsoleArt.CONTROLLER) {
                remember(s.rows) { s.rows.map { r -> (r as? MainRow.System)?.systems?.firstNotNullOfOrNull { consolePad(it.tag) } } }
            } else null
            // Grid and Carousel: plain, as menuBackground gives every non-List style (a Carousel Consoles tab on Background aside).
            // List Home's picture by its own List art; a Consoles List's by the game lists' (they show no game).
            val art = state.artLayout.collectAsState().value
            MainMenuBackground(bg, if (category == MenuCategory.HOME) art.homeList else art.list, pads, ambientBackdrop) { selection.value.index }
        }
        is Screen.Games -> {
            // A Carousel, cards or cut-outs: the selected game's picture while Layouts → Backdrop is On, else plain. Grid:
            // plain black, as its tab (the tiles carry the art). Minimal: the names alone, no art.
            val back = gameListBack(style, state.artLayout.collectAsState().value.picture && !LocalDualMenu.current)   // none on two screens
            if (back == GameListBack.PLAIN) {
                if (!ambientBackdrop) Box(Modifier.fillMaxSize().background(LocalNxColors.current.background))
                return
            }
            if (back == GameListBack.BACKDROP && ambientBackdrop) return
            // Backdrop: [gameBackground]'s picture; List: Layouts → List art ([listArtShown]). A game list never shows
            // a console background.
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val portrait = maxHeight > maxWidth
                if (back == GameListBack.BACKDROP) {
                    val picture by remember(s, portrait, selection) {
                        derivedStateOf(structuralEqualityPolicy()) {
                            s.entries.getOrNull(selection.value.index)?.let { e -> gameBackground(e).let { it to (portrait && isWideArt(e, it)) } }
                        }
                    }
                    // In from black on opening; out to black while the page slides away (B back to the tab, the switcher).
                    NxBackdropPicture(backdropPictureTarget(live.value, picture?.first), Modifier.fillMaxSize(), tallWide = picture?.second == true)
                } else {
                    // List: Layouts → List art ([listArtShown]).
                    val art = state.artLayout.collectAsState().value.list
                    val shown by remember(s, portrait, art, selection) {
                        derivedStateOf(structuralEqualityPolicy()) { listArtShown(s.entries.getOrNull(selection.value.index), art, portrait) }
                    }
                    ListArtBackground(shown, maxWidth, ambientBackdrop)
                }
            }
        }
        is Screen.Switcher -> Box(Modifier.fillMaxSize().background(Color.Black))
        // The widgets bring their own grounds: plain behind them.
        is Screen.Widgets -> if (!ambientBackdrop) Box(Modifier.fillMaxSize().background(LocalNxColors.current.background))
        // The welcome carries its own large mark: plain black behind it. Every other setup page, the folder steps too, is
        // Settings' rows block ([SetupBlockPage]): the Settings background.
        is Screen.Onboarding -> when {
            s.step == OnboardingStep.WELCOME -> Box(Modifier.fillMaxSize().background(Color.Black))
            else -> SettingsBackground()
        }
        is Screen.PermissionsStep, is Screen.PickFolder, Screen.AddFirstExtra, is Screen.FolderSummary, is Screen.AndroidGamesStep,
        is Screen.HomeStorage, is Screen.BiosImportResult -> SettingsBackground()
        // The folder picker: the small mark only, so the large one never sits behind its names.
        is Screen.FilePicker -> SettingsBackground()
        // Settings, Artwork and the tools drawn as Settings' root: the small mark only ([SettingsBackground]).
        is Screen.Artwork, is Screen.ArtworkConsoles, is Screen.ArtworkProgress, is Screen.ArtworkSettings, is Screen.ArtworkReset,
        is Screen.RetroAchievements, is Screen.CheatDb, Screen.DeviceSync -> SettingsBackground()
        // RetroAchievements' levels drawn as the rows block (a narrow window; its detail page keeps its own).
        is Screen.RaConsoles, is Screen.RaGames, is Screen.RaGame, is Screen.RaSettings ->
            if (raSplitView(splitWindow(), s)) MarkBackground(s) else SettingsBackground()
        else -> if (settingsPane(s) != null) SettingsBackground() else MarkBackground(s)
    }
}

/** The NX mark; two panes (the RetroAchievements column browser, Game Tracker), centred on the right pane (same size), as the page it sits behind. */
@Composable
private fun MarkBackground(s: Screen) = NxScreenBackground(
    url = null, fallback = Res.drawable.background, fade = false, modifier = Modifier.fillMaxSize().clipToBounds(), centred = true,
    markShift = settingsMarkShift(twoPaneView(splitWindow(), s)),
)

@Composable
private fun Modifier.pageGround(ambientBackdrop: Boolean): Modifier =
    if (ambientBackdrop) this else background(LocalNxColors.current.background)

/**
 * A List's background ([ListArtShown]; a game list's and List Home's): the full-screen picture (shifted right of
 * centre, the diagonal fade, dimmed by [LIST_ART_DIM]), the NX mark for none; a boxed picture whole on the right over
 * plain black at full strength, falling back to the full-screen picture when it fails to load; or plain black.
 */
@Composable
private fun ListArtBackground(shown: ListArtShown, width: Dp, ambientBackdrop: Boolean = false) {
    when (shown) {
        ListArtShown.None -> if (!ambientBackdrop) Box(Modifier.fillMaxSize().background(LocalNxColors.current.background))
        is ListArtShown.Full -> {
            // A picture replacing a picture waits for the selection to rest, as a Backdrop's does ([backdropPictureDelayMs]):
            // a held step through the list would otherwise decode a full-screen picture for every game it passes.
            var rested by remember { mutableStateOf(shown) }
            LaunchedEffect(shown) {
                delay(backdropPictureDelayMs(rested.url, shown.url))
                rested = shown
            }
            val url = rested.url
            if (url == null) NxScreenBackground(url = null, fallback = Res.drawable.background, fade = false, modifier = Modifier.fillMaxSize(), centred = true)
            else Box(Modifier.fillMaxSize()) {
                NxScreenBackground(
                    url = url, fallback = null, fade = true, modifier = Modifier.fillMaxSize(),
                    decodeShare = DIMMED_ART_DECODE_SHARE, tallWide = rested.tallWide,
                )
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = LIST_ART_DIM)))   // role: a List's game art dim
            }
        }
        is ListArtShown.Boxed -> {
            var failed by remember(shown.url) { mutableStateOf(false) }
            if (failed) { ListArtBackground(ListArtShown.Full(shown.fallback, shown.fallbackTallWide), width, ambientBackdrop); return }
            Box(Modifier.fillMaxSize().pageGround(ambientBackdrop)) {
                InView {
                    AsyncImage(
                        // Full strength: the names stop short of the box, so nothing reads over it.
                        model = shown.url, contentDescription = null, contentScale = ContentScale.Fit,
                        onState = { if (it is AsyncImagePainter.State.Error) failed = true },
                        modifier = Modifier.align(Alignment.CenterEnd).padding(end = nxPageInset().end)   // on the page's end inset
                            .width(width * listArtWidthShare(smallScreen())).fillMaxHeight(LIST_ART_HEIGHT_SHARE),
                    )
                }
            }
        }
    }
}

/**
 * A main menu tab's full-height background, as [menuBackground] gives it: a List console's controller ([MenuBackground.Pad])
 * or logo, List Home's game picture or tool logo, else plain (a Grid or Carousel tab: [MenuBackground.Plain]).
 */
@Composable
private fun MainMenuBackground(
    bg: MenuBackground, listArt: GameListArt, pads: List<ConsolePad?>? = null,
    ambientBackdrop: Boolean = false, selected: () -> Int = { 0 },
) {
    // Whatever the selected row draws (a console without a controller shows its logo), so the next console's pad is
    // decoded before it is stepped onto.
    if (pads != null) BoxWithConstraints(Modifier.fillMaxSize()) {
        val box = listPadBox(maxWidth, maxHeight, LocalPortrait.current)
        PrefetchPads(pads, selected, box.width, box.height, LIST_PAD_DECODE_SHARE)
    }
    when (bg) {
        // List Consoles on Background: as a game list's List background (shifted right of centre, the diagonal fade).
        is MenuBackground.Picture -> NxScreenBackground(url = bg.url, fallback = null, fade = true, modifier = Modifier.fillMaxSize())
        // List Home's game: as a game list's List shows it, by Layouts → List art ([listArtShown]).
        is MenuBackground.Game -> BoxWithConstraints(Modifier.fillMaxSize()) {
            val shown = remember(bg, listArt, maxHeight > maxWidth) { listArtShown(bg.entry, listArt, maxHeight > maxWidth, bg.shot) }
            ListArtBackground(shown, maxWidth, ambientBackdrop)
        }
        // Carousel Home's Backdrop, Carousel Consoles on Background: as a game list's Backdrop.
        is MenuBackground.Backdrop -> if (!ambientBackdrop) NxBackdropPicture(bg.url, Modifier.fillMaxSize())
        is MenuBackground.Logo -> Box(Modifier.fillMaxSize().pageGround(ambientBackdrop)) {
            // The logos vary in height, so each fits its box.
            val portrait = LocalPortrait.current
            Image(
                painterResource(bg.res), contentDescription = null,
                colorFilter = ColorFilter.tint(LocalNxColors.current.main), contentScale = ContentScale.Fit, alpha = 0.16f,   // role: the console logo, ink at 16%
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = if (portrait) 16.dp else 32.dp)
                    .fillMaxWidth(if (portrait) 0.44f else 0.40f).fillMaxHeight(0.6f),
            )
        }
        is MenuBackground.Pad -> BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().pageGround(ambientBackdrop)) {
            // Clipped to page bounds so the offset/rotated pad does not bleed onto the adjacent tab during a swipe.
            val portrait = LocalPortrait.current
            val p = bg.pad
            val box = listPadBox(maxWidth, maxHeight, portrait)   // the box below, for the decode size
            // A pad not decoded yet is drawn as nothing and appears in place; never the console before it.
            Image(
                padPainter(p, box.width, box.height, LIST_PAD_DECODE_SHARE), contentDescription = null, contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.colorMatrix(ColorMatrix(padColorMatrix(LIST_PAD_BRIGHTNESS * p.brightness, 1f))),
                modifier = Modifier.align(Alignment.CenterEnd)
                    .offset(x = maxWidth * (if (portrait) 0.22f else 0.16f), y = maxHeight * (if (portrait) 0f else 0.02f))
                    .fillMaxWidth(if (portrait) 0.82f else 0.74f).fillMaxHeight(if (portrait) 0.8f else 1f)
                    .graphicsLayer { rotationZ = -12f; alpha = LIST_PAD_ALPHA },
            )
        }
        MenuBackground.Plain -> if (!ambientBackdrop) Box(Modifier.fillMaxSize().background(LocalNxColors.current.background))
    }
}

/** A List console's controller box on a [maxW] × [maxH] page ([MenuBackground.Pad]), its decode size. */
private fun listPadBox(maxW: Dp, maxH: Dp, portrait: Boolean): DpSize =
    DpSize(maxW * (if (portrait) 0.82f else 0.74f), maxH * (if (portrait) 0.8f else 1f))

/** The open context menu, its answers going to [state]. */
@Composable
private fun MenuOverlay(state: AppState, menu: ContextMenu?) = ContextMenuOverlay(
    menu, onButton = state::onButton, onSelect = state::menuSelect, onOpen = state::menuOpen, onDraft = state::menuDraft,
)

/**
 * [content] under the Settings hint bar's rules: starting at the section words' edge (Settings, the tools drawn as its
 * root).
 */
@Composable
private fun SettingsHintBar(content: @Composable () -> Unit) =
    CompositionLocalProvider(
        LocalNxHintBarStart provides settingsSectionStart(),
        LocalNxHintBarEnd provides nxPageInset().end,
        content = content,
    )

/** [onTouch] on every finger down anywhere inside, seen before the children and never consumed (Kids Mode's Parent idle). */
internal fun Modifier.onAnyTouch(onTouch: () -> Unit): Modifier = pointerInput(onTouch) {
    awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            if (e.type == PointerEventType.Press) onTouch()
        }
    }
}

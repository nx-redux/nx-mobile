package com.nxredux.mobile.launcher

import android.view.Display
import com.nxredux.mobile.ui.TopScreenAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TopScreenTest {
    @Test fun outsideDualModeAppsLaunchAsUsual() = assertNull(topScreenDisplay(dual = false, menuOnSecond = false, own = 0, second = 10))

    @Test fun noSecondDisplayLaunchesAsUsual() = assertNull(topScreenDisplay(dual = true, menuOnSecond = false, own = 0, second = null))

    @Test fun theUsualLayoutsTopScreenIsTheSecondDisplay() = assertEquals(10, topScreenDisplay(dual = true, menuOnSecond = false, own = 0, second = 10))

    @Test fun withTheMenuOnTheSecondDisplayTheTopScreenIsThisOne() = assertEquals(0, topScreenDisplay(dual = true, menuOnSecond = true, own = 0, second = 10))

    @Test fun noTopScreenIsTheUsualLaunch() = assertEquals(LaunchRoute.USUAL, launchRoute(top = null, own = 0))

    @Test fun aTopScreenOnThisDisplayLaunchesHere() = assertEquals(LaunchRoute.HERE, launchRoute(top = 0, own = 0))

    @Test fun aTopScreenOnAnotherDisplayGoesThroughAHost() = assertEquals(LaunchRoute.HOST, launchRoute(top = 10, own = 0))

    @Test fun theFirstShowingIsTheHostItselfBeforeTheAppCoversIt() {
        val watch = CoverWatch()
        assertFalse(watch.resumed())
        watch.covered()
        assertTrue(watch.resumed())
    }

    @Test fun aHostCoveredBeforeItEverShowedIsFreedOnItsFirstShowing() {
        val watch = CoverWatch()
        watch.covered()   // onStop without a resume: the app came up at once
        assertTrue(watch.resumed())
    }

    @Test fun aHeldTopSendsAnotherAppToTheBottom() = assertEquals(LaunchRoute.BOTTOM, launchRoute(top = 10, own = 0, held = true, isTopApp = false))

    @Test fun theAppAlreadyOnTopOpensThereAgain() = assertEquals(LaunchRoute.HOST, launchRoute(top = 10, own = 0, held = true, isTopApp = true))

    @Test fun aFreeTopStillGoesThroughAHost() = assertEquals(LaunchRoute.HOST, launchRoute(top = 10, own = 0, held = false, isTopApp = false))

    @Test fun theSwappedArrangementNeverUsesTheBottomRoute() = assertEquals(LaunchRoute.HERE, launchRoute(top = 0, own = 0, held = true, isTopApp = false))

    @Test fun outsideDualModeAHeldFlagChangesNothing() = assertEquals(LaunchRoute.USUAL, launchRoute(top = null, own = 0, held = true, isTopApp = false))

    @Test fun theBottomAppOutlivesAFreedTop() {
        val apps = HeldApps()
        apps.topOpened("video/a"); apps.bottomOpened("racer/a")
        assertEquals("video/a", apps.top); assertEquals("racer/a", apps.bottom)
        apps.topFreed()
        assertNull(apps.top); assertEquals("racer/a", apps.bottom)
    }

    @Test fun lettingGoOfTheTopScreenForgetsBothApps() {
        val apps = HeldApps()
        apps.topOpened("video/a"); apps.bottomOpened("racer/a")
        apps.letGo()
        assertNull(apps.top); assertNull(apps.bottom)
    }

    @Test fun aBottomAppMovedUpWhileTheTopIsFreeIsNoLongerTheBottomApp() {
        val apps = HeldApps()
        apps.bottomOpened("racer/a")
        apps.topOpened("racer/a")
        assertEquals("racer/a", apps.top); assertNull(apps.bottom)
    }

    @Test fun anAppMovedToTheTopIsNoLongerTheBottomApp() {
        val apps = HeldApps()
        apps.topOpened("video/a"); apps.bottomOpened("racer/a")
        apps.topOpened("racer/a")
        assertEquals("racer/a", apps.top); assertNull(apps.bottom)
    }

    @Test fun aSecondBottomAppReplacesTheFirst() {
        val apps = HeldApps()
        apps.topOpened("video/a"); apps.bottomOpened("racer/a"); apps.bottomOpened("chess/a")
        assertEquals("chess/a", apps.bottom)
    }

    @Test fun aHostOverAnotherAppsTopScreenGetsACoverFirst() = assertTrue(coverBeforeHost(held = true, sameApp = false))

    @Test fun reopeningTheSameTopAppNeedsNoCover() = assertFalse(coverBeforeHost(held = true, sameApp = true))

    @Test fun aFreeTopNeedsNoCoverBeforeTheHost() = assertFalse(coverBeforeHost(held = false, sameApp = false))

    @Test fun aCoverOnTheTopScreenStays() = assertTrue(coverStays(secondScreen = true, second = 10, coverDisplay = 10))

    @Test fun secondScreenOffLetsEveryCoverGo() = assertFalse(coverStays(secondScreen = false, second = 10, coverDisplay = 10))

    @Test fun noSecondDisplayLetsEveryCoverGo() = assertFalse(coverStays(secondScreen = true, second = null, coverDisplay = 10))

    @Test fun aCoverOnAnotherDisplayGoes() = assertFalse(coverStays(secondScreen = true, second = 10, coverDisplay = 0))

    @Test fun aCoverOnAnUnknownDisplayStaysWhileThereIsATopScreen() = assertTrue(coverStays(secondScreen = true, second = 10, coverDisplay = null))

    @Test fun aCoverOnAnUnknownDisplayGoesOnceTheTopIsLetGoOf() = assertFalse(coverStays(secondScreen = false, second = 10, coverDisplay = null))

    @Test fun theShownMenuWatchingItsDisplaysDecidesTheTopScreen() = assertTrue(secondScreenKnown(inFront = true, watching = true))

    @Test fun aStoppedDisplayReadingIsNotARemoval() = assertFalse(secondScreenKnown(inFront = true, watching = false))

    @Test fun aMenuNotInFrontDecidesNothing() = assertFalse(secondScreenKnown(inFront = false, watching = true))

    @Test fun aCoverOnItsOwnDisplayIsInPlace() = assertFalse(coverMisplaced(meant = 10, on = 10))

    @Test fun aCoverMovedToAnotherDisplayIsMisplaced() = assertTrue(coverMisplaced(meant = 10, on = 0))

    @Test fun aCoverWithNoDisplayAskedIsLeftWhereItIs() = assertFalse(coverMisplaced(meant = Display.INVALID_DISPLAY, on = 0))

    @Test fun homeOnTheShownMenuClearsTheTopScreen() = assertTrue(homeClearsTop(menuWasStopped = false))

    @Test fun homeFromAnAppThatCoveredTheMenuKeepsTheTopApp() = assertFalse(homeClearsTop(menuWasStopped = true))

    @Test fun swapSendsEachAppToTheOtherScreen() =
        assertEquals(ActionPlan(toTop = "racer/a", toBottom = "video/a", close = false), actionPlan(TopScreenAction.SWAP, "video/a", "racer/a"))

    @Test fun movingTheTopAppDownClosesTheTopThenOpensItBelow() =
        assertEquals(ActionPlan(toTop = null, toBottom = "video/a", close = true), actionPlan(TopScreenAction.TOP_TO_BOTTOM, "video/a", null))

    @Test fun movingTheBottomAppUpOnlyOpensItOnTop() =
        assertEquals(ActionPlan(toTop = "racer/a", toBottom = null, close = false), actionPlan(TopScreenAction.BOTTOM_TO_TOP, "video/a", "racer/a"))

    @Test fun closeOnlyClearsTheTop() =
        assertEquals(ActionPlan(toTop = null, toBottom = null, close = true), actionPlan(TopScreenAction.CLOSE, "video/a", "racer/a"))

    @Test fun anAppsLabelIsReadOnceUntilTheAppChanges() {
        val reads = mutableListOf<String>()
        val label = LastLabel { reads += it; it.substringBefore('/').uppercase() }
        assertEquals("VIDEO", label.of("video/a"))
        assertEquals("VIDEO", label.of("video/a"))
        assertEquals("RACER", label.of("racer/a"))
        assertEquals(listOf("video/a", "racer/a"), reads)
    }

    @Test fun aMissingLabelIsLookedUpAgain() {
        var reads = 0
        val label = LastLabel { reads++; if (reads == 1) null else "Video" }
        assertNull(label.of("video/a"))
        assertEquals("Video", label.of("video/a"))
        assertEquals("Video", label.of("video/a"))
        assertEquals(2, reads)
    }

    @Test fun aFreedHostCoversTheDisplayItWasStartedFor() = assertEquals(10, freedHostCover(startedFor = 10, on = 10))

    @Test fun aFreedHostMovedOffItsDisplayCoversNothing() = assertNull(freedHostCover(startedFor = 10, on = 0))

    @Test fun aFreedHostWithNoDisplayAskedCoversNothing() = assertNull(freedHostCover(startedFor = Display.INVALID_DISPLAY, on = 0))

    @Test fun anActionWhoseAppsAreGoneDoesNothing() {
        assertNull(actionPlan(TopScreenAction.SWAP, "video/a", null))
        assertNull(actionPlan(TopScreenAction.BOTTOM_TO_TOP, "video/a", null))
        for (a in TopScreenAction.entries) assertNull(actionPlan(a, null, null))
    }

    @Test fun withTheTopFreeOnlyTheBottomAppCanMove() {
        assertEquals(ActionPlan(toTop = "racer/a", toBottom = null, close = false), actionPlan(TopScreenAction.BOTTOM_TO_TOP, null, "racer/a"))
        for (a in listOf(TopScreenAction.SWAP, TopScreenAction.TOP_TO_BOTTOM, TopScreenAction.CLOSE)) assertNull(actionPlan(a, null, "racer/a"))
    }

    @Test fun closingTheTopAppQuietsItsSound() = assertTrue(actionPlan(TopScreenAction.CLOSE, "video/a", "racer/a")!!.quiets)

    @Test fun movingTheTopAppDownKeepsItsSound() = assertFalse(actionPlan(TopScreenAction.TOP_TO_BOTTOM, "video/a", null)!!.quiets)

    @Test fun swappingOrMovingUpQuietsNothing() {
        assertFalse(actionPlan(TopScreenAction.SWAP, "video/a", "racer/a")!!.quiets)
        assertFalse(actionPlan(TopScreenAction.BOTTOM_TO_TOP, null, "racer/a")!!.quiets)
    }

    @Test fun aHeldTopIsWhereAnActionOpens() = assertEquals(10, actionDisplay(active = true, held = 10, top = 0, own = 0))

    @Test fun withTheTopFreeAnActionOpensOnTheTopScreen() = assertEquals(10, actionDisplay(active = false, held = 7, top = 10, own = 0))

    @Test fun withTheTopFreeAndNoTopScreenAnActionHasNowhereToOpen() = assertNull(actionDisplay(active = false, held = 10, top = null, own = 0))

    @Test fun withTheTopFreeTheMenusOwnDisplayIsNowhereToOpen() = assertNull(actionDisplay(active = false, held = 10, top = 0, own = 0))

    @Test fun secondScreenOffLetsTheTopGo() = assertTrue(releasesTop(known = true, secondScreen = false, second = 10, active = false, held = 10))

    @Test fun noSecondDisplayLetsTheTopGo() = assertTrue(releasesTop(known = true, secondScreen = true, second = null, active = false, held = 10))

    @Test fun aHeldDisplayOtherThanTheSecondLetsTheTopGo() = assertTrue(releasesTop(known = true, secondScreen = true, second = 11, active = true, held = 10))

    @Test fun theHeldSecondDisplayKeepsTheTop() = assertFalse(releasesTop(known = true, secondScreen = true, second = 10, active = true, held = 10))

    @Test fun aFreeTopWithASecondDisplayKeepsTheBottomApp() = assertFalse(releasesTop(known = true, secondScreen = true, second = 11, active = false, held = 10))

    @Test fun anUnknownSecondDisplayLetsNothingGo() = assertFalse(releasesTop(known = false, secondScreen = false, second = null, active = true, held = 10))
}

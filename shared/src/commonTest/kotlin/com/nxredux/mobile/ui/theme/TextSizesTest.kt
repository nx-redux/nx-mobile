package com.nxredux.mobile.ui.theme

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.ui.components.NxNotePlace
import com.nxredux.mobile.ui.components.nxListLabelSize
import com.nxredux.mobile.ui.components.nxNoteLine
import com.nxredux.mobile.ui.components.nxNoteSize
import kotlin.test.Test
import kotlin.test.assertEquals

/** The shared text roles ([NxTextSizes]), from the list label (16 sp here) or fixed. */
class TextSizesTest {
    private val label = 16.sp

    @Test fun listLabelIsSixtyTwoPercentOfThePitch() {
        assertEquals(16.12f, NxTextSizes.listLabel(26.dp).value, 1e-4f)
        assertEquals(NxTextSizes.listLabel(32.5.dp).value, nxListLabelSize().value)
    }

    @Test fun headlineSecondaryAndCaptionStepFromTheLabel() {
        assertEquals(18.4f, NxTextSizes.headline(label).value, 1e-4f)
        assertEquals(12.8f, NxTextSizes.secondary(label).value, 1e-4f)
        assertEquals(10.24f, NxTextSizes.caption(label).value, 1e-4f)
        // A rich row: its title is the secondary size, its second line one step under that, the caption.
        assertEquals(NxTextSizes.caption(label).value, NxTextSizes.secondary(NxTextSizes.secondary(label)).value, 1e-4f)
    }

    @Test fun linesAreRoomy() {
        assertEquals(15.36f, NxTextSizes.line(12.8.sp).value, 1e-4f)
        assertEquals(2.16f, NxTextSizes.RICH_BLOCK_OF_TITLE, 1e-4f)                 // both boxes: (1 + 0.8) x 1.2
    }

    @Test fun fixedSizes() {
        assertEquals(14f, NxTextSizes.pageTitle.value)
        assertEquals(10.8f, NxTextSizes.hint.value, 1e-4f)
        assertEquals(8.37f, NxTextSizes.badge(13.5.dp).value, 1e-4f)
        assertEquals(16f, NxTextSizes.modalText.value)
        assertEquals(12f, NxTextSizes.modalSmall.value)
        assertEquals(16f, NxTextSizes.button.value)
        assertEquals(14f, NxTextSizes.buttonCompact.value)
        assertEquals(20f, NxTextSizes.buttonLarge.value)
        assertEquals(15f, NxTextSizes.dialogBody.value)
        assertEquals(16f, NxTextSizes.menuMessage.value)
        assertEquals(13f, NxTextSizes.menuInfo.value)
        assertEquals(16f, NxTextSizes.settingName.value)
        assertEquals(13f, NxTextSizes.settingNameCompact.value)
        assertEquals(13f, NxTextSizes.settingValue.value)
        assertEquals(13f, NxTextSizes.settingDescription.value)
        assertEquals(17f, NxTextSizes.settingDescriptionLine.value)
    }

    // The system font size is followed between 0.85 and 1.3, held there past either end (Android goes to 2.0).
    @Test fun theFontScaleIsHeldToItsRange() {
        assertEquals(1f, nxFontScale(1f))
        assertEquals(1.15f, nxFontScale(1.15f))
        assertEquals(1.3f, nxFontScale(2f))
        assertEquals(0.85f, nxFontScale(0.5f))
    }

    @Test fun theSelectionNameHasThreeSteps() {
        assertEquals(18f, NxTextSizes.selectionName(smallScreen = false).value)
        assertEquals(16f, NxTextSizes.selectionName(smallScreen = true).value)
        assertEquals(38f, NxTextSizes.selectionNameLarge(short = false).value)
        assertEquals(30f, NxTextSizes.selectionNameLarge(short = true).value)
        assertEquals(40f, NxTextSizes.selectionNameDisplay.value)
    }

    @Test fun theSelectionFactsHaveASmallStep() {
        assertEquals(13f, NxTextSizes.selectionFacts().value)
        assertEquals(12f, NxTextSizes.selectionFacts(small = true).value)
    }

    @Test fun theDescriptionIsTheFactsSizeOnAnOpenLine() {
        assertEquals(NxTextSizes.selectionFacts().value, NxTextSizes.selectionSynopsis.value)
        assertEquals(17.55f, NxTextSizes.selectionSynopsisLine().value, 1e-4f)
    }

    @Test fun cardsAndTilesHaveASmallStepForLowRoom() {
        assertEquals(16f, NxTextSizes.cardTitle().value)
        assertEquals(14f, NxTextSizes.cardTitle(small = true).value)
        assertEquals(20f, NxTextSizes.cardTitleLarge.value)
        assertEquals(24f, NxTextSizes.cardFigure().value)
        assertEquals(18f, NxTextSizes.cardFigure(small = true).value)
        assertEquals(12f, NxTextSizes.cardSmall.value)
        assertEquals(12f, NxTextSizes.tileName.value)
        assertEquals(14f, NxTextSizes.tileNameLarge.value)
        assertEquals(14f, NxTextSizes.artPlaceholder.value)
    }

    @Test fun titlesAreSizedByWhatTheyHead() {
        assertEquals(16f, NxTextSizes.panelTitle.value)
        assertEquals(13f, NxTextSizes.panelLine.value)
        assertEquals(11f, NxTextSizes.sectionTitle.value)
        assertEquals(30f, NxTextSizes.displayTitle.value)
    }

    @Test fun pageTextAndWordListsAreFixed() {
        assertEquals(16f, NxTextSizes.pageText.value)
        assertEquals(22f, NxTextSizes.wordList.value)
        assertEquals(26f, NxTextSizes.wordListLarge.value)
        assertEquals(12f, NxTextSizes.readout.value)
    }

    @Test fun emptyAndWaitingTextIsTheSizeOfTheRoleBesideIt() {
        assertEquals(NxTextSizes.headline(label).value, NxTextSizes.emptyTitle(label).value, 1e-4f)
        assertEquals(NxTextSizes.secondary(label).value, NxTextSizes.emptyBody(label).value, 1e-4f)
        assertEquals(16f, NxTextSizes.emptyBoxTitle.value)
        assertEquals(12f, NxTextSizes.emptyBoxBody.value)
        assertEquals(NxTextSizes.secondary(label).value, NxTextSizes.emptyNote(label).value, 1e-4f)
        assertEquals(12f, NxTextSizes.emptyNotePanel.value)
        // On the list's own label: a 23.17 sp title over 16.12 sp words.
        assertEquals(23.17f, NxTextSizes.emptyTitle(nxListLabelSize()).value, 0.01f)
        assertEquals(16.12f, NxTextSizes.emptyBody(nxListLabelSize()).value, 0.01f)
    }

    @Test fun aNotesPlaceAloneGivesItsSize() {
        assertEquals(NxTextSizes.emptyNote(nxListLabelSize()), nxNoteSize(NxNotePlace.PAGE))
        assertEquals(12f, nxNoteSize(NxNotePlace.PANEL).value)
        assertEquals(13f, nxNoteSize(NxNotePlace.IN_GAME_MENU).value)
        assertEquals(NxTextSizes.line(nxNoteSize(NxNotePlace.PAGE)), nxNoteLine(NxNotePlace.PAGE))
        assertEquals(14.4f, nxNoteLine(NxNotePlace.PANEL).value, 1e-4f)
        assertEquals(17f, nxNoteLine(NxNotePlace.IN_GAME_MENU).value)   // the in-game menu's own line
    }

    @Test fun noticesAreFixed() {
        assertEquals(15f, NxTextSizes.notice.value, 1e-4f)
    }
}

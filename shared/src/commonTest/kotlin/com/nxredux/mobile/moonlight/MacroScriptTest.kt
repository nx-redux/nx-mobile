package com.nxredux.mobile.moonlight

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MacroScriptTest {
    private fun steps(src: String) = assertIs<MacroParse.Ok>(MacroScript.parse(src)).steps
    private fun error(src: String) = assertIs<MacroParse.Error>(MacroScript.parse(src)).message

    private val ctrl = 0xA2
    private val shift = 0xA0
    private val esc = 0x1B

    @Test fun aChordPressesInOrderAndReleasesInReverse() {
        assertEquals(
            listOf(MacroStep.Key(ctrl, true), MacroStep.Key(shift, true), MacroStep.Key(esc, true), MacroStep.Key(esc, false), MacroStep.Key(shift, false), MacroStep.Key(ctrl, false)),
            steps("ctrl + SHIFT+Esc"),
        )
    }

    @Test fun aLoneKeyIsATap() {
        assertEquals(listOf(MacroStep.Key('A'.code, true), MacroStep.Key('A'.code, false)), steps("a"))
    }

    @Test fun commasAndNewLinesSeparateStepsAndQuotesKeepTheirCommas() {
        assertEquals(
            listOf(MacroStep.Key(0x09, true), MacroStep.Key(0x09, false), MacroStep.Text("hi, there"), MacroStep.Wait(250), MacroStep.Click(MouseButton.RIGHT)),
            steps("Tab\n\"hi, there\", 250ms\nrclick"),
        )
    }

    @Test fun escapedQuotesAndBackslashesInText() {
        assertEquals(listOf(MacroStep.Text("say \"x\" \\")), steps("\"say \\\"x\\\" \\\\\""))
    }

    @Test fun pausesInSecondsAndWithAWait() {
        assertEquals(listOf(MacroStep.Wait(1500), MacroStep.Wait(200)), steps("1.5s, wait 200ms"))
    }

    @Test fun heldKeysAreReleasedAtTheEndIfTheScriptLeavesThemDown() {
        assertEquals(
            listOf(MacroStep.Key(shift, true), MacroStep.Key('A'.code, true), MacroStep.Key('A'.code, false), MacroStep.Key(shift, false)),
            steps("down:Shift, a"),
        )
        assertEquals(
            listOf(MacroStep.Key(shift, true), MacroStep.Key(shift, false)),
            steps("down:Shift, up:Shift"),
        )
    }

    @Test fun theKeyboardAndDoubleClickSteps() {
        assertEquals(listOf(MacroStep.ToggleKeyboard, MacroStep.Click(MouseButton.LEFT, 2)), steps("@keyboard, dclick"))
    }

    @Test fun plusAndCommaAreKeysByName() {
        assertEquals(0xBB, MacroScript.keyCode("Plus"))
        assertEquals(0xBC, MacroScript.keyCode("comma"))
        assertEquals(listOf(MacroStep.Key(ctrl, true), MacroStep.Key(0xBB, true), MacroStep.Key(0xBB, false), MacroStep.Key(ctrl, false)), steps("Ctrl+Plus"))
    }

    @Test fun mistakesSayWhatIsWrong() {
        assertEquals("Unknown key “foo”", error("Ctrl+foo"))
        assertEquals("A quote is not closed", error("\"abc"))
        assertTrue(error("Ctrl+").contains("no key beside"))
        assertTrue(error("  ").startsWith("Nothing to do"))
        assertTrue(error("11s").contains("at most 10"))
        assertTrue(error("10s, 10s, 10s, 10s").contains("30 seconds"))
        assertTrue(error("a".repeat(PadButton.MAX_SCRIPT + 1)).startsWith("Too long"))
    }

    @Test fun everyDefaultButtonIsAValidScript() {
        DEFAULT_PAD_BUTTONS.forEach { assertIs<MacroParse.Ok>(MacroScript.parse(it.script), it.label) }
    }

    private class Recorder : StreamInput {
        val events = mutableListOf<String>()
        override val streaming: StateFlow<Boolean> = MutableStateFlow(true)
        override fun mouseMove(dx: Int, dy: Int) { events += "move $dx $dy" }
        override fun mouseButton(button: MouseButton, down: Boolean) { events += "mouse ${button.name} $down" }
        override fun scroll(vertical: Int, horizontal: Int) { events += "scroll $vertical $horizontal" }
        override fun key(vk: Int, down: Boolean) { events += "key $vk $down" }
        override fun text(text: String) { events += "text $text" }
        override fun toggleKeyboard() { events += "keyboard" }
    }

    @Test fun playingASequenceSendsItInOrderWithItsPauses() = runTest {
        val input = Recorder()
        MacroRunner(this, input).play(steps("Ctrl+C, 500ms, \"x\", click"))
        assertEquals(
            listOf("key $ctrl true", "key ${'C'.code} true", "key ${'C'.code} false", "key $ctrl false", "text x", "mouse LEFT true", "mouse LEFT false"),
            input.events,
        )
        assertTrue(testScheduler.currentTime >= 500)
    }

    @Test fun aCancelledMacroLetsGoOfTheKeysItHolds() = runTest {
        val input = Recorder()
        val runner = MacroRunner(this, input)
        runner.run(PadButton("hold", "Hold", "down:Shift, 5s, a"))
        testScheduler.advanceTimeBy(100)
        runner.cancelAll()
        advanceUntilIdle()
        assertEquals(listOf("key $shift true", "key $shift false"), input.events)
    }

    @Test fun pressingARunningButtonAgainDoesNotRunItTwice() = runTest {
        val input = Recorder()
        val runner = MacroRunner(this, input)
        val b = PadButton("w", "W", "2s, \"x\"")
        runner.run(b); runner.run(b)
        advanceUntilIdle()
        assertEquals(listOf("text x"), input.events)
    }
}

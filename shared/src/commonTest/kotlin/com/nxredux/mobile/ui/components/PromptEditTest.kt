package com.nxredux.mobile.ui.components

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.test.Test
import kotlin.test.assertEquals

/** What an edit leaves in a prompt's field ([nxPromptEdit]). */
class PromptEditTest {
    private fun at(text: String, cursor: Int = text.length) = TextFieldValue(text, TextRange(cursor))

    @Test fun lineBreaksAndTabsAreDropped() =
        assertEquals("ab c", nxPromptEdit(at(""), at("a\nb\t c\r")).text)

    @Test fun withoutALimitTheEditStands() {
        val new = at("a long enough name", cursor = 3)
        assertEquals(new, nxPromptEdit(at(""), new))
    }

    @Test fun aFullFieldRefusesMoreAndKeepsItsEnd() {
        val old = at("abcd", cursor = 1)
        assertEquals(old, nxPromptEdit(old, at("aXbcd", cursor = 2), maxLength = 4))
        assertEquals("acd", nxPromptEdit(old, at("acd", cursor = 1), maxLength = 4).text)
    }

    @Test fun aPasteIntoTheRoomLeftIsCut() {
        val cut = nxPromptEdit(at("ab"), at("abcdefgh"), maxLength = 4)
        assertEquals("abcd", cut.text)
        assertEquals(TextRange(4), cut.selection)
    }

    @Test fun aPasteInTheMiddleKeepsTheTextAfterIt() {
        val cut = nxPromptEdit(at("abcd", cursor = 1), at("a12345bcd", cursor = 6), maxLength = 6)
        assertEquals("a12bcd", cut.text)
        assertEquals(TextRange(3), cut.selection)
    }

    @Test fun aPasteOverTheSelectionOfAFullFieldIsCut() {
        val all = TextFieldValue("abcd", TextRange(0, 4))
        assertEquals("1234", nxPromptEdit(all, at("123456"), maxLength = 4).text)
        val part = TextFieldValue("abcd", TextRange(1, 3))
        assertEquals("a12d", nxPromptEdit(part, at("a12345d", cursor = 6), maxLength = 4).text)
    }

    @Test fun aTextAlreadyTooLongCanBeShortened() {
        assertEquals("abcde", nxPromptEdit(at("abcdef"), at("abcde"), maxLength = 4).text)
        assertEquals("abcdef", nxPromptEdit(at("abcdef"), at("abcdefg"), maxLength = 4).text)
    }
}

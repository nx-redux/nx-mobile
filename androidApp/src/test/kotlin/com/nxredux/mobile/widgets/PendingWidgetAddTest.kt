package com.nxredux.mobile.widgets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingWidgetAddTest {
    private val freed = mutableListOf<Int>()
    private val answers = mutableListOf<Int?>()
    private val add = PendingWidgetAdd { freed += it }

    @Test
    fun kept_answers_the_id_once_and_frees_nothing() {
        add.begin(7) { answers += it }
        assertTrue(add.busy)
        add.kept(7)
        add.kept(7)
        add.failed(7)
        assertEquals(listOf<Int?>(7), answers)
        assertTrue(freed.isEmpty())
        assertFalse(add.busy)
    }

    @Test
    fun failed_frees_the_id_then_answers_null_once() {
        add.begin(7) { assertEquals(listOf(7), freed); answers += it }
        add.failed(7)
        add.failed(7)
        add.kept(7)
        assertEquals(listOf<Int?>(null), answers)
        assertEquals(listOf(7), freed)
    }

    @Test
    fun an_answer_for_another_id_is_ignored() {
        add.begin(7) { answers += it }
        add.kept(8)
        add.failed(8)
        assertTrue(answers.isEmpty())
        assertTrue(freed.isEmpty())
        assertEquals(7, add.id)
    }

    @Test
    fun abandoned_frees_the_id_without_an_answer() {
        add.begin(7) { answers += it }
        add.abandon()
        add.kept(7)
        assertTrue(answers.isEmpty())
        assertEquals(listOf(7), freed)
        assertNull(add.id)
    }

    @Test
    fun abandon_with_nothing_under_way_does_nothing() {
        add.abandon()
        assertTrue(freed.isEmpty())
    }

    @Test
    fun the_answer_may_start_the_next_add() {
        add.begin(7) { answers += it; add.begin(8) { a -> answers += a } }
        add.kept(7)
        assertEquals(8, add.id)
        add.failed(8)
        assertEquals(listOf<Int?>(7, null), answers)
        assertEquals(listOf(8), freed)
    }
}

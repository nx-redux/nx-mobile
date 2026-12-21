package com.nxredux.mobile.storage

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MirrorRulesTest {
    @Test fun interrupted_write_leftovers_are_transient() {
        assertTrue(MirrorRules.isTransient("Tetris.srm.part"))
        assertTrue(MirrorRules.isTransient("Tetris.state.part"))
        assertTrue(MirrorRules.isTransient("Tetris.srm.1a2b.tmp"))
        assertFalse(MirrorRules.isTransient("Tetris.srm"))
        assertFalse(MirrorRules.isTransient("Tetris.srm.20261005-120000.bak"))
        assertFalse(MirrorRules.isTransient("party.srm"))
    }

    @Test fun a_free_backup_name_never_reuses_an_existing_one() {
        assertEquals("G.sav.20261014-180000.bak", SaveCopyRules.freeBackupName("G.sav", "20261014-180000") { false })
        val taken = setOf("G.sav.20261014-180000.bak", "G.sav.20261014-180000-2.bak")
        assertEquals("G.sav.20261014-180000-3.bak", SaveCopyRules.freeBackupName("G.sav", "20261014-180000") { it in taken })
        assertTrue(SaveCopyRules.isBackupOf("G.sav.20261014-180000-3.bak", "G.sav"))
    }
}

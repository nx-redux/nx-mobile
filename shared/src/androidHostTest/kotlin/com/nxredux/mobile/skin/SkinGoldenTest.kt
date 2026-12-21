package com.nxredux.mobile.skin

import kotlin.test.Test
import kotlin.test.assertTrue

class SkinGoldenTest {
    private val pack = skinPack()

    // The pack's layouts place as recorded (skin-pack) on every device class: a change to the boxes, the box solver or the
    // layout choice shows here. SKIN_PACK_RECORD=1 re-records them from the pack (after a deliberate change, or for a new
    // console); without it a missing snapshot fails, so a lost one is never written back from the code it guards.
    @Test
    fun thePackPlacesAsRecorded() {
        val record = System.getenv("SKIN_PACK_RECORD") == "1"
        for ((v, file) in PACK_SNAPSHOTS) {
            if (record) { recordPackSnapshot(file, pack, v); continue }
            assertTrue(packSnapshotExists(file), "$file: no snapshot, run with SKIN_PACK_RECORD=1")
            val snap = readPackSnapshot(file)
            for (d in GOLDEN_DEVICES) assertMatchesGolden(snap.getValue(d.name), placeFor(pack, v, d), label = "$file ${d.name}")
        }
    }
}

package com.nxredux.mobile.runner

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibretroRunnerFlagsTest {
    @Test fun aResumeFromTheSwitcherOpensWithNoAnimation() = assertTrue(opensWithNoAnimation(fromSwitcher = true, resumeSlot = 9))

    @Test fun aSwitcherGameWithNoResumePointKeepsItsFade() = assertFalse(opensWithNoAnimation(fromSwitcher = true, resumeSlot = null))

    @Test fun aResumeFromAnywhereElseKeepsItsFade() = assertFalse(opensWithNoAnimation(fromSwitcher = false, resumeSlot = 9))
}

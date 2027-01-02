package com.nxredux.mobile.scraper

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FailureTraceTest {
    @Test fun namesEachTypeAndWhereItWasThrownButNoMessage() {
        val trace = failureTrace(IllegalStateException("/storage/secret.txt", IOException("https://host/?key=secret")))
        assertEquals(2, trace.size)
        assertTrue(trace[0].startsWith("java.lang.IllegalStateException\n"))
        assertTrue(trace[1].startsWith("caused by java.io.IOException\n"))
        assertTrue(trace.all { "FailureTraceTest" in it })
        assertFalse(trace.any { "secret" in it })
    }

    @Test fun aLongStackFitsOneLogcatEntry() {
        val t = Exception().apply {
            stackTrace = Array(500) { StackTraceElement("com.nxredux.mobile.scraper.SomeController\$run\$1", "invokeSuspend", "SomeController.kt", it) }
        }
        assertTrue(failureTrace(t).single().length < 4_000)
    }

    @Test fun aCauseLoopEnds() {
        val a = Exception(); val b = Exception(a); a.initCause(b)
        assertTrue(failureTrace(a).size <= 5)
    }
}

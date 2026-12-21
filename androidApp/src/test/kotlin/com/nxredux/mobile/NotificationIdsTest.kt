package com.nxredux.mobile

import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationIdsTest {
    // Two foreground services on one id overwrite (and, stopping, remove) each other's notification. The ids are read
    // off the object, so a new constant is checked without being added to any list.
    @Test fun everyServiceHasItsOwnId() {
        val ids = NotificationIds::class.java.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == Int::class.javaPrimitiveType }
            .associate { it.name to it.getInt(null) }
        assertTrue("$ids", ids.size >= NotificationIds.all.size)
        assertEquals("$ids", ids.size, ids.values.toSet().size)
    }
}

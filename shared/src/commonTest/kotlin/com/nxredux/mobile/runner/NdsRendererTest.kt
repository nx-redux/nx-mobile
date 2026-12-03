package com.nxredux.mobile.runner

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NdsRendererTest {
    @Test fun the_core_id_matches_the_registry() {
        assertEquals("melondsds", NdsRenderer.CORE_ID_MELONDSDS)
    }

    @Test fun gpu_by_default_from_gles_3_2() {
        assertEquals(mapOf("melonds_render_mode" to "opengl"), NdsRenderer.defaults(0x30002, null))
        assertEquals(mapOf("melonds_render_mode" to "opengl"), NdsRenderer.defaults(0x30003, "Adreno (TM) 740"))
        assertEquals(mapOf("melonds_render_mode" to "software"), NdsRenderer.defaults(0x30001, null))
        assertEquals(mapOf("melonds_render_mode" to "software"), NdsRenderer.defaults(0x20000, null))
        assertEquals(mapOf("melonds_render_mode" to "software"), NdsRenderer.defaults(0, null))
    }

    @Test fun software_by_default_on_an_adreno_6xx() {
        for (gpu in listOf("Adreno (TM) 650", "Adreno (TM) 618", "Adreno (TM) 660"))
            assertEquals(mapOf("melonds_render_mode" to "software"), NdsRenderer.defaults(0x30002, gpu), gpu)
        for (gpu in listOf("Adreno (TM) 740", "Adreno (TM) 830", "Mali-G76 MC4", "ANGLE ((Samsung Xclipse 540) on Vulkan 1.3.279)"))
            assertEquals(mapOf("melonds_render_mode" to "opengl"), NdsRenderer.defaults(0x30002, gpu), gpu)
    }

    @Test fun the_renderer_applies_on_restart() {
        assertEquals(setOf("melonds_render_mode"), NdsRenderer.APPLY_ON_RESTART)
    }

    @Test fun the_notice_shows_only_when_opengl_did_not_start() {
        assertTrue(NdsRenderer.showFallbackNotice("opengl", hardwareRendered = false))
        assertFalse(NdsRenderer.showFallbackNotice("opengl", hardwareRendered = true))
        assertFalse(NdsRenderer.showFallbackNotice("software", hardwareRendered = false))
        assertFalse(NdsRenderer.showFallbackNotice(null, hardwareRendered = false))
    }

    @Test
    fun theRunningGameRendersSoftwareInSoftwareModeOrAfterAFallback() {
        assertFalse(NdsRenderer.rendersSoftware(NdsRenderer.OPENGL, fellBack = false))
        assertTrue(NdsRenderer.rendersSoftware(NdsRenderer.OPENGL, fellBack = true))
        assertTrue(NdsRenderer.rendersSoftware(NdsRenderer.SOFTWARE, fellBack = false))
        assertTrue(NdsRenderer.rendersSoftware(null, fellBack = false))
    }
}

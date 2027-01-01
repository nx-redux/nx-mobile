package com.nxredux.mobile.runner

import com.nxredux.mobile.options.PxRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.concurrent.thread

/** One hub for the process, as in the app: each test leaves no request behind. */
class SwitcherHandOverHubTest {
    private val hub = SwitcherHandOverHub

    private fun awaitRequest(): SwitcherRequest {
        repeat(200) { hub.requests.value?.let { return it }; Thread.sleep(5) }
        error("no request came")
    }

    @Test fun aTakenRequestIsGoneAndAnswersWithTheMenusArea() {
        hub.menuArea(PxRect(0f, 10f, 1080f, 900f), 1080, 2400)
        var answer: SwitcherAnswer? = null
        val game = thread { answer = hub.open("/Roms/GBA/a.gba", null, alive = true, place = null, waitMs = 60_000) }
        val request = awaitRequest()
        assertEquals("/Roms/GBA/a.gba", request.gamePath)
        hub.taken(request.id)
        assertNull(hub.requests.value)
        game.join(10_000)   // well before its own wait ends: the menu's word released it
        assertEquals(SwitcherAnswer(PxRect(0f, 10f, 1080f, 900f), 1080, 2400, taken = true), answer)
    }

    @Test fun theMenusAreaIsThereWithNothingAskedOfIt() {
        hub.menuArea(PxRect(500f, 1400f, 850f, 980f), 1848, 2448)
        assertEquals(SwitcherAnswer(PxRect(500f, 1400f, 850f, 980f), 1848, 2448), hub.menuNow)
        assertNull(hub.requests.value)
    }

    @Test fun aRequestNobodyTookStaysForAMenuThatIsStarting() {
        val answer = hub.open("/Roms/GBA/a.gba", null, alive = false, place = null, waitMs = 1)
        assertFalse(answer.taken)
        val request = hub.requests.value!!
        assertEquals("/Roms/GBA/a.gba", request.gamePath)
        hub.taken(request.id)
    }

    @Test fun anOldRequestTakenLateLeavesTheNewOne() {
        hub.open("/Roms/GBA/a.gba", null, alive = true, place = null, waitMs = 1)
        val old = hub.requests.value!!.id
        hub.open("/Roms/GBA/b.gba", null, alive = true, place = null, waitMs = 1)
        hub.taken(old)
        val request = hub.requests.value!!
        assertEquals("/Roms/GBA/b.gba", request.gamePath)
        hub.taken(request.id)
        assertNull(hub.requests.value)
    }
}

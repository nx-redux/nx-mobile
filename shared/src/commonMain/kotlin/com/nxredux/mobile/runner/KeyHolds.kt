package com.nxredux.mobile.runner

/**
 * Who holds each core key, as a plain press or a turbo one. The core keeps one pressed flag and one turbo flag per key,
 * and any release clears both: a release while another press still holds the key goes as a release, then a fresh press
 * of what is left.
 */
class KeyHolds {
    /** A key event for the core: a press ([turbo]: one that pulses) or a release. */
    data class Send(val down: Boolean, val turbo: Boolean = false)

    private class Held {
        val plain = HashSet<Any>()
        val turbo = HashSet<Any>()
    }

    private val held = HashMap<Pair<Int, Int>, Held>()

    /** [holder] presses [code] on [port]; a repeat of its own press sends nothing. */
    fun press(port: Int, code: Int, holder: Any, turbo: Boolean): List<Send> {
        val h = held.getOrPut(port to code, ::Held)
        val wasPlain = h.plain.isNotEmpty()
        val wasTurbo = h.turbo.isNotEmpty()
        (if (turbo) h.plain else h.turbo).remove(holder)
        (if (turbo) h.turbo else h.plain).add(holder)
        return sends(wasPlain, wasTurbo, h)
    }

    /** [holder] lets go of [code] on [port]; a key nothing tracked is released anyway, as before there was tracking. */
    fun release(port: Int, code: Int, holder: Any): List<Send> {
        val key = port to code
        val h = held[key] ?: return listOf(Send(down = false))
        val wasPlain = h.plain.isNotEmpty()
        val wasTurbo = h.turbo.isNotEmpty()
        h.plain.remove(holder)
        h.turbo.remove(holder)
        if (h.plain.isEmpty() && h.turbo.isEmpty()) {
            held.remove(key)
            return listOf(Send(down = false))
        }
        return sends(wasPlain, wasTurbo, h)
    }

    /** Forgets every hold: the caller released the keys in the core itself. */
    fun clear() = held.clear()

    /** Forgets [port]'s holds. */
    fun clear(port: Int) {
        held.keys.removeAll { it.first == port }
    }

    private fun sends(wasPlain: Boolean, wasTurbo: Boolean, h: Held): List<Send> {
        val plain = h.plain.isNotEmpty()
        val turbo = h.turbo.isNotEmpty()
        val lost = (wasPlain && !plain) || (wasTurbo && !turbo)
        return buildList {
            if (lost) add(Send(down = false))
            if (plain && (lost || !wasPlain)) add(Send(down = true))
            if (turbo && (lost || !wasTurbo)) add(Send(down = true, turbo = true))
        }
    }
}

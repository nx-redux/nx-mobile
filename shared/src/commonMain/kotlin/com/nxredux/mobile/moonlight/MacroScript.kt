package com.nxredux.mobile.moonlight

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One thing a macro does. */
sealed interface MacroStep {
    /** A key (Windows virtual-key code) pressed or released. */
    data class Key(val vk: Int, val down: Boolean) : MacroStep

    /** Text typed whatever the PC's layout. */
    data class Text(val text: String) : MacroStep

    /** A pause. */
    data class Wait(val ms: Long) : MacroStep

    /** A mouse button clicked [times] times. */
    data class Click(val button: MouseButton, val times: Int = 1) : MacroStep

    /** Android's keyboard over the stream, opened or closed. */
    data object ToggleKeyboard : MacroStep
}

/** What [MacroScript.parse] made of a script. */
sealed interface MacroParse {
    data class Ok(val steps: List<MacroStep>) : MacroParse

    /** [message] says what is wrong, in words for the person typing the script. */
    data class Error(val message: String) : MacroParse
}

/**
 * The little language behind a pad button, typed on NX Redux's keyboard. Steps are separated by commas or new lines;
 * names are not case sensitive:
 *
 * - `Ctrl+Shift+Esc`: a chord: its keys go down in order and come up in reverse. A lone `Esc` is a tap.
 * - `down:Shift`, `up:Shift`: hold a key until `up:` (or the macro ends: held keys are released then).
 * - `"hello, world"`: type text. `\"` and `\\` stand for a quote and a backslash.
 * - `250ms`, `1.5s`, `wait 200ms`: pause (up to 10 s a pause, 30 s in all).
 * - `click`, `rclick`, `mclick`, `dclick`: mouse clicks at the pointer.
 * - `@keyboard`: Android's keyboard.
 *
 * Keys: A-Z, 0-9, F1-F24, Esc, Tab, Enter, Space, Backspace, Delete, Insert, Home, End, PgUp, PgDn, Up, Down, Left,
 * Right, Ctrl, Shift, Alt, Win (and L/R versions: LCtrl, RShift...), CapsLock, NumLock, ScrollLock, PrintScreen,
 * Pause, Menu, Num0-Num9, NumPlus, NumMinus, NumMul, NumDiv, NumDot, Comma, Period, Minus, Equals, Semicolon, Quote,
 * Slash, Backslash, Grave, LBracket, RBracket, VolUp, VolDown, Mute, PlayPause, NextTrack, PrevTrack.
 */
object MacroScript {
    const val MAX_WAIT_MS = 10_000L
    const val MAX_TOTAL_WAIT_MS = 30_000L
    const val MAX_STEPS = 200

    fun parse(source: String): MacroParse {
        if (source.length > PadButton.MAX_SCRIPT) return MacroParse.Error("Too long: at most ${PadButton.MAX_SCRIPT} characters")
        val tokens = tokenize(source) ?: return MacroParse.Error("A quote is not closed")
        if (tokens.isEmpty()) return MacroParse.Error("Nothing to do: type a key such as Ctrl+C")
        val steps = ArrayList<MacroStep>()
        val held = LinkedHashSet<Int>()
        var totalWait = 0L
        for (token in tokens) {
            if (token.quoted) { steps += MacroStep.Text(token.text); continue }
            val t = token.text.trim()
            val low = t.lowercase()
            when {
                low == "@keyboard" -> steps += MacroStep.ToggleKeyboard
                low in CLICKS -> steps += CLICKS.getValue(low)
                low.startsWith("down:") || low.startsWith("hold:") -> {
                    val vk = keyCode(t.substringAfter(':').trim()) ?: return unknownKey(t.substringAfter(':'))
                    held += vk
                    steps += MacroStep.Key(vk, true)
                }
                low.startsWith("up:") -> {
                    val vk = keyCode(t.substringAfter(':').trim()) ?: return unknownKey(t.substringAfter(':'))
                    held -= vk
                    steps += MacroStep.Key(vk, false)
                }
                else -> {
                    val ms = waitMillis(low)
                    if (ms != null) {
                        if (ms > MAX_WAIT_MS) return MacroParse.Error("A pause is at most ${MAX_WAIT_MS / 1000} seconds")
                        totalWait += ms
                        if (totalWait > MAX_TOTAL_WAIT_MS) return MacroParse.Error("The pauses add up to more than ${MAX_TOTAL_WAIT_MS / 1000} seconds")
                        steps += MacroStep.Wait(ms)
                    } else {
                        val parts = t.split('+').map { it.trim() }
                        if (parts.any { it.isEmpty() }) return MacroParse.Error("“$t” has a + with no key beside it (write a plus key as Plus)")
                        val codes = parts.map { keyCode(it) ?: return unknownKey(it) }
                        for (vk in codes) steps += MacroStep.Key(vk, true)
                        for (vk in codes.asReversed()) steps += MacroStep.Key(vk, false)
                    }
                }
            }
            if (steps.size > MAX_STEPS) return MacroParse.Error("Too many steps: at most $MAX_STEPS")
        }
        // Keys left held are let go at the end, so a macro never leaves Shift stuck on the PC.
        for (vk in held.reversed()) steps += MacroStep.Key(vk, false)
        return MacroParse.Ok(steps)
    }

    /** [source] parsed, or null when it is not a script. */
    fun stepsOrNull(source: String): List<MacroStep>? = (parse(source) as? MacroParse.Ok)?.steps

    private class Token(val text: String, val quoted: Boolean)

    /** Splits at commas and new lines outside quotes; null when a quote is left open. */
    private fun tokenize(src: String): List<Token>? {
        val out = ArrayList<Token>()
        val cur = StringBuilder()
        var i = 0
        fun flush() { cur.toString().trim().takeIf { it.isNotEmpty() }?.let { out += Token(it, false) }; cur.clear() }
        while (i < src.length) {
            val c = src[i]
            when {
                c == '"' -> {
                    flush()
                    val text = StringBuilder()
                    i++
                    var closed = false
                    while (i < src.length) {
                        val d = src[i]
                        if (d == '\\' && i + 1 < src.length && (src[i + 1] == '"' || src[i + 1] == '\\')) { text.append(src[i + 1]); i += 2; continue }
                        if (d == '"') { closed = true; i++; break }
                        text.append(d); i++
                    }
                    if (!closed) return null
                    if (text.isNotEmpty()) out += Token(text.toString(), true)
                    continue
                }
                c == ',' || c == '\n' || c == '\r' -> flush()
                else -> cur.append(c)
            }
            i++
        }
        flush()
        return out
    }

    private fun unknownKey(name: String) = MacroParse.Error("Unknown key “${name.trim()}”")

    private val CLICKS = mapOf(
        "click" to MacroStep.Click(MouseButton.LEFT), "lclick" to MacroStep.Click(MouseButton.LEFT),
        "rclick" to MacroStep.Click(MouseButton.RIGHT), "mclick" to MacroStep.Click(MouseButton.MIDDLE),
        "dclick" to MacroStep.Click(MouseButton.LEFT, 2), "dblclick" to MacroStep.Click(MouseButton.LEFT, 2),
    )

    private val WAIT = Regex("""^(?:(?:wait|delay|sleep)[ :]*)?(\d+(?:\.\d+)?)\s*(ms|s)$""")

    /** A pause in ms for `250ms`, `1.5s`, `wait 200ms`; null when [low] is not one. */
    private fun waitMillis(low: String): Long? {
        val m = WAIT.matchEntire(low) ?: return null
        val n = m.groupValues[1].toDouble()
        return (if (m.groupValues[2] == "s") n * 1000 else n).toLong()
    }

    /** The Windows virtual-key code for [name] (any case); null when there is no such key. */
    fun keyCode(name: String): Int? = KEYS[name.trim().lowercase().replace(" ", "").replace("_", "")]

    /** Every name [keyCode] knows, as written in [MacroScript]'s help: the editor shows them. */
    val keyNames: Set<String> get() = KEYS.keys

    private val KEYS: Map<String, Int> = buildMap {
        for (c in 'a'..'z') put(c.toString(), c.code - 32)
        for (d in '0'..'9') put(d.toString(), d.code)
        for (n in 1..24) put("f$n", 0x70 + n - 1)
        for (n in 0..9) put("num$n", 0x60 + n)
        put("esc", 0x1B); put("escape", 0x1B)
        put("tab", 0x09)
        put("enter", 0x0D); put("return", 0x0D)
        put("space", 0x20); put("spacebar", 0x20)
        put("backspace", 0x08); put("bksp", 0x08)
        put("delete", 0x2E); put("del", 0x2E)
        put("insert", 0x2D); put("ins", 0x2D)
        put("home", 0x24); put("end", 0x23)
        put("pgup", 0x21); put("pageup", 0x21); put("pgdn", 0x22); put("pagedown", 0x22)
        put("left", 0x25); put("up", 0x26); put("right", 0x27); put("down", 0x28)
        put("shift", 0xA0); put("lshift", 0xA0); put("rshift", 0xA1)
        put("ctrl", 0xA2); put("control", 0xA2); put("lctrl", 0xA2); put("rctrl", 0xA3)
        put("alt", 0xA4); put("lalt", 0xA4); put("ralt", 0xA5); put("altgr", 0xA5)
        put("win", 0x5B); put("lwin", 0x5B); put("rwin", 0x5C); put("meta", 0x5B); put("super", 0x5B); put("cmd", 0x5B)
        put("menu", 0x5D); put("apps", 0x5D)
        put("capslock", 0x14); put("caps", 0x14)
        put("numlock", 0x90); put("scrolllock", 0x91)
        put("printscreen", 0x2C); put("prtsc", 0x2C); put("snapshot", 0x2C)
        put("pause", 0x13)
        put("nummul", 0x6A); put("numplus", 0x6B); put("numminus", 0x6D); put("numdot", 0x6E); put("numdiv", 0x6F)
        put("semicolon", 0xBA); put("equals", 0xBB); put("plus", 0xBB); put("comma", 0xBC); put("minus", 0xBD)
        put("period", 0xBE); put("dot", 0xBE); put("slash", 0xBF); put("grave", 0xC0); put("backtick", 0xC0)
        put("lbracket", 0xDB); put("backslash", 0xDC); put("rbracket", 0xDD); put("quote", 0xDE)
        put("mute", 0xAD); put("voldown", 0xAE); put("volup", 0xAF)
        put("nexttrack", 0xB0); put("prevtrack", 0xB1); put("stop", 0xB2); put("playpause", 0xB3)
    }

    /** The modifier flag Moonlight's keyboard packet carries for a modifier key, 0 for any other ([StreamInput.key] sets them). */
    fun modifierFlag(vk: Int): Int = when (vk) {
        0xA0, 0xA1, 0x10 -> 1
        0xA2, 0xA3, 0x11 -> 2
        0xA4, 0xA5, 0x12 -> 4
        0x5B, 0x5C -> 8
        else -> 0
    }
}

/**
 * Runs pad buttons into a stream, one at a time per button (a second press of a running button is ignored), each on
 * [scope]. A macro that is cancelled ([cancelAll], or the scope going) lets go of the keys it holds.
 */
class MacroRunner(private val scope: CoroutineScope, private val input: StreamInput) {
    private val running = HashMap<String, Job>()

    fun run(button: PadButton) {
        if (running[button.id]?.isActive == true) return
        val steps = MacroScript.stepsOrNull(button.script) ?: return
        running[button.id] = scope.launch { play(steps) }
    }

    fun cancelAll() {
        running.values.forEach { it.cancel() }
        running.clear()
    }

    /** Plays [steps] into the stream; keys still down at the end, or when cancelled, are released. */
    suspend fun play(steps: List<MacroStep>) {
        val down = LinkedHashSet<Int>()
        try {
            for (step in steps) {
                when (step) {
                    is MacroStep.Key -> {
                        if (step.down) down += step.vk else down -= step.vk
                        input.key(step.vk, step.down)
                        delay(KEY_GAP_MS)
                    }
                    is MacroStep.Text -> input.text(step.text)
                    is MacroStep.Wait -> delay(step.ms)
                    is MacroStep.Click -> repeat(step.times) {
                        input.mouseButton(step.button, true); delay(CLICK_MS)
                        input.mouseButton(step.button, false); delay(CLICK_MS)
                    }
                    MacroStep.ToggleKeyboard -> input.toggleKeyboard()
                }
            }
        } finally {
            for (vk in down.reversed()) input.key(vk, false)
        }
    }

    private companion object {
        const val KEY_GAP_MS = 12L
        const val CLICK_MS = 30L
    }
}

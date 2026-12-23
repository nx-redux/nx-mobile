package com.nxredux.mobile.ui.games

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import coil3.PlatformContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The most pictures whose shape is kept: a line of about 100 bytes each, so the file stays near 200 KB at most. */
internal const val CUT_OUT_ASPECTS_MAX = 2000

/**
 * Cut-out pictures' last measured shapes (width over height) by ref, so a row can space a picture by its real width
 * before it loads. A ref carries its file's modified time, so a replaced picture is a new key and is measured again.
 * Holds the [max] most recently measured, the oldest dropped first. Used on the main thread only; [encode] and [load]
 * carry it to and from its file.
 */
internal class CutOutAspectCache(private val max: Int = CUT_OUT_ASPECTS_MAX) {
    private val map = LinkedHashMap<String, Float>()
    // Read by [get], so rows composed before the file was read take its shapes once it is.
    private var revision by mutableIntStateOf(0)

    val size: Int get() = map.size

    operator fun get(ref: String): Float? {
        revision
        return map[ref]
    }

    /** Keeps [aspect] for [ref] as the newest entry; true when what the file should hold changed. */
    fun put(ref: String, aspect: Float): Boolean {
        if (!aspect.isFinite() || aspect <= 0f || '\n' in ref) return false
        val old = map.remove(ref)
        map[ref] = aspect
        while (map.size > max) map.remove(map.keys.first())
        return old != aspect
    }

    /** One line per entry, oldest first: the aspect, a space, the ref. */
    fun encode(): String = buildString { for ((ref, a) in map) append(a).append(' ').append(ref).append('\n') }

    /**
     * Takes the entries [text] holds ([encode]'s form, broken lines skipped) under the ones measured since, which are
     * newer, then keeps the newest [max].
     */
    fun load(text: String) {
        val since = map.toList()
        map.clear()
        for (line in text.lineSequence()) {
            val space = line.indexOf(' ')
            if (space <= 0) continue
            val a = line.substring(0, space).toFloatOrNull() ?: continue
            put(line.substring(space + 1), a)
        }
        for ((ref, a) in since) put(ref, a)
        revision++
    }
}

/** Where the shapes are kept between runs: app-private, never the home folder. */
internal interface CutOutAspectsFile {
    fun read(): String?
    fun write(text: String)
}

internal expect fun cutOutAspectsFile(context: PlatformContext): CutOutAspectsFile

/** How long new shapes wait to be written, so a row's worth of loads is one write. */
private const val WRITE_DELAY_MS = 2000L

/** The process's [CutOutAspectCache], read from its file once and written back off the main thread. */
internal object CutOutAspects {
    val cache = CutOutAspectCache()
    private var file: CutOutAspectsFile? = null
    private var ready = false
    private var dirty = false
    private var writing: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** Reads the file the first time it is called (on the main thread); later calls return at once. */
    suspend fun loadOnce(context: PlatformContext) {
        if (file != null) return
        val f = cutOutAspectsFile(context).also { file = it }
        val text = withContext(Dispatchers.Default) { runCatching { f.read() }.getOrNull() }
        if (text != null) cache.load(text)
        ready = true
        if (dirty) scheduleWrite()
    }

    /** A picture at [ref] measured [aspect] wide: kept, and the file written soon after. Main thread. */
    fun record(ref: String, aspect: Float) {
        if (!cache.put(ref, aspect)) return
        dirty = true
        // Before the file is read a write would drop what it holds; [loadOnce] writes once it has merged them.
        if (ready) scheduleWrite()
    }

    private fun scheduleWrite() {
        if (writing?.isActive == true) return
        val f = file ?: return
        writing = scope.launch {
            // Shapes measured during a write go in the next round.
            while (dirty) {
                delay(WRITE_DELAY_MS)
                dirty = false
                val text = cache.encode()
                withContext(Dispatchers.Default) { runCatching { f.write(text) } }
            }
        }
    }
}

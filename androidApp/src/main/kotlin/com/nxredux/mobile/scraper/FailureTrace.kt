package com.nxredux.mobile.scraper

private const val MAX_CAUSES = 5
/** Logcat cuts an entry at about 4,000 bytes. */
private const val MAX_CHARS = 3_500

/**
 * [t] and its causes, one log entry each: the type and the stack. Never a message, which may carry a path or a URL with
 * credentials.
 */
internal fun failureTrace(t: Throwable): List<String> =
    generateSequence(t) { it.cause }.take(MAX_CAUSES).mapIndexed { i, e ->
        ((if (i == 0) "" else "caused by ") + e::class.java.name + e.stackTrace.joinToString("") { "\n    at $it" }).take(MAX_CHARS)
    }.toList()

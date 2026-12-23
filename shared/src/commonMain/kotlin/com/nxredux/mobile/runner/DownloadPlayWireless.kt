package com.nxredux.mobile.runner

import com.nxredux.mobile.options.N3dsOptions
import com.nxredux.mobile.options.NdsOptions

/**
 * The DS and 3DS Download Play rows only look for a nearby host, so their local wireless is on whatever the console's
 * Local Wireless says. It is the session's value: the console's stored one is never changed by it.
 */
object DownloadPlayWireless {
    val KEYS = setOf(NdsOptions.LOCAL_WIRELESS, N3dsOptions.LOCAL_WIRELESS)

    private fun key(n3ds: Boolean): String = if (n3ds) N3dsOptions.LOCAL_WIRELESS else NdsOptions.LOCAL_WIRELESS

    /** [values] as a row starts. */
    fun on(values: Map<String, String>, n3ds: Boolean): Map<String, String> =
        values + (key(n3ds) to if (n3ds) N3dsOptions.LOCAL_WIRELESS_ON else NdsOptions.LOCAL_WIRELESS_ON)

    /** What a save from a row writes of [values]: a key it leaves out keeps its stored line. */
    fun toSave(values: Map<String, String>, n3ds: Boolean): Map<String, String> = values - key(n3ds)

    /** The [stored] values restored in a running row, its wireless staying as it is [now]. */
    fun restored(stored: Map<String, String>, now: Map<String, String>, n3ds: Boolean): Map<String, String> =
        stored + now.filterKeys { it == key(n3ds) }
}

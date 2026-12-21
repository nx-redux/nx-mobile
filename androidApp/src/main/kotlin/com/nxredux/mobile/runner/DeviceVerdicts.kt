package com.nxredux.mobile.runner

/**
 * A yes/no about an input device, asked once per device id: the asking is a call to the system's input service, too
 * slow for every key and joystick event. [forget] when the device changes or goes, so the next event asks again.
 */
internal class DeviceVerdicts {
    private val known = HashMap<Int, Boolean>()

    fun of(deviceId: Int, ask: () -> Boolean): Boolean = known.getOrPut(deviceId, ask)

    fun forget(deviceId: Int) { known.remove(deviceId) }
}

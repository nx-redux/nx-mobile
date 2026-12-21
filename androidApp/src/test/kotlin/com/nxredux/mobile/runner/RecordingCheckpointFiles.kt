package com.nxredux.mobile.runner

import com.nxredux.mobile.netplay.cablelink.CheckpointFiles

/** Records checkpoints and commits in call order. */
internal class RecordingCheckpointFiles : CheckpointFiles {
    var session: ByteArray? = null
    var real: ByteArray? = null
    val log = ArrayList<String>()
    override fun readSession() = session
    override fun writeSession(bytes: ByteArray) { session = bytes; log += "checkpoint ${bytes[0]}" }
    override fun deleteSession() { session = null }
    override fun writeReal(bytes: ByteArray) { real = bytes; log += "commit ${bytes[0]}" }
}

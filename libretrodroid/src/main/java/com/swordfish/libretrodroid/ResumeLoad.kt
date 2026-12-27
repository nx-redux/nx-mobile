package com.swordfish.libretrodroid

/** How a resume's state load ended ([resumeLoad]). */
enum class ResumeLoad {
    LOADED,
    /** The core refused the state: the game started again. */
    REFUSED,
    /** The state brought another save than the game's save file: undone, the core held for the player's choice. */
    SAVE_DIFFERS,
}

/** The running core as [resumeLoad] drives it. */
internal interface ResumeCore {
    fun saveMemory(): ByteArray
    fun clock(): ByteArray
    fun load(state: ByteArray): Boolean
    /** Empty arrays are left out. */
    fun restore(saveMemory: ByteArray, clock: ByteArray)
    fun reset()
    /** No frame runs until the frontend plays the game on. */
    fun hold()
}

/**
 * Loads [state] into a game only just started. A core may refuse a state after taking part of it: the game then gets
 * back the save memory and clock it had and starts again. Some cores keep the cartridge's save inside their states, so
 * a state older than the save file would bring the old save back, and the next write would put it over the file.
 * [fileSave] is the save memory as the save file made it, before any frame; null: no file, or nothing to check. A
 * state that changes the save memory to something other than the file's is undone with the file's bytes and the core
 * held. A game may work in that memory: what the first frames changed is no difference when the state leaves it alone.
 */
internal fun resumeLoad(core: ResumeCore, state: ByteArray, fileSave: ByteArray?): ResumeLoad {
    val save = core.saveMemory()
    val clock = core.clock()
    val loaded = core.load(state)
    val differs = loaded && fileSave != null && core.saveMemory().let { !it.contentEquals(save) && !it.contentEquals(fileSave) }
    if (loaded && !differs) return ResumeLoad.LOADED
    if (differs) core.hold()
    core.restore(if (differs) fileSave else save, clock)
    core.reset()
    return if (differs) ResumeLoad.SAVE_DIFFERS else ResumeLoad.REFUSED
}

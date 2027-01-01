package com.nxredux.mobile.netplay

/**
 * Short check values of the files a same-screen session runs (nx-redux wiz_game_check.h), traded in the caps: [rom] 4 hex
 * digits of the game file (`rc=`), [bios] 3 pairs of hex digits of the BIOS files the core opens, `--` for a missing one
 * (`bc=`). Two sides that differ may drift apart, so the joiner is asked first. null: no value, which never differs.
 */
data class GameCheck(val rom: String? = null, val bios: String? = null) {
    /** What is different on the other side, [peer]; a value only one side has, or a malformed one, is no difference. */
    fun differs(peer: GameCheck): FilesDiffer = FilesDiffer(
        game = isHex(rom, ROM_LENGTH) && isHex(peer.rom, ROM_LENGTH) && rom != peer.rom,
        bios = pairs(bios).zip(pairs(peer.bios)).any { (a, b) -> isHex(a, 2) && isHex(b, 2) && a != b },
    )

    /** [value]'s three pairs; empty when it is not one. */
    private fun pairs(value: String?): List<String> = value?.takeIf { it.length == BIOS_LENGTH }?.chunked(2).orEmpty()

    private fun isHex(s: String?, length: Int): Boolean = s?.length == length && s.all { it in '0'..'9' || it in 'a'..'f' }

    companion object {
        val NONE = GameCheck()
        private const val ROM_LENGTH = 4
        private const val BIOS_LENGTH = 6
    }
}

/** Which of the two sides' files differ. */
data class FilesDiffer(val game: Boolean, val bios: Boolean) {
    val any: Boolean get() = game || bios
}

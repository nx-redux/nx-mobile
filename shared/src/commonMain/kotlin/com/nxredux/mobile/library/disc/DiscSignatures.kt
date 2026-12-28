package com.nxredux.mobile.library.disc

import com.nxredux.mobile.storage.Bytes

/** What a disc image is, by its own bytes ([DiscSignatures]), and the console it places under. */
enum class DiscKind(val consoleId: String) { PS("ps"), PS2("ps2"), PSP("psp"), SEGACD("segacd"), SATURN("saturn"), DC("dc"), PCE("pce"), GC("gc"), WII("wii") }

/** The 2048-byte user data of the first data track's sectors 0, 1 and 16 (null: not read, or past the end). */
class DataSectors(val s0: ByteArray?, val s1: ByteArray?, val s16: ByteArray?)

/**
 * Disc signatures, after rcheevos' rhash/hash_disc.c and RetroArch's task_database_cue.c: Sega's IP header at sector 0,
 * the PC Engine CD system card string at sector 1 (+32), the ISO9660 primary volume descriptor's system id at sector 16;
 * GameCube and Wii by their header magic. PS1 and PS2 discs share a system id ([isPlaystation]): [playstation] says which.
 */
object DiscSignatures {
    /**
     * Goes up whenever a disc may now place differently: a stored nothing-recognised answer, or one of [RECHECKED], from an
     * older version is probed again, without the full rescan a new index version costs.
     */
    const val VERSION = 3

    /** The consoles a version before 3 could name for another's disc: it took every DVD CHD for PSP and a PS2 CD for PS1. */
    val RECHECKED = setOf(DiscKind.PS.consoleId, DiscKind.PSP.consoleId)

    fun identify(d: DataSectors): DiscKind? {
        d.s0?.let { s ->
            when {
                Bytes.startsWithAscii(s, "SEGADISCSYSTEM") -> return DiscKind.SEGACD
                Bytes.startsWithAscii(s, "SEGA SEGAKATANA") -> return DiscKind.DC
                Bytes.startsWithAscii(s, "SEGA SEGASATURN") -> return DiscKind.SATURN
            }
        }
        if (d.s1?.let { Bytes.startsWithAscii(it, "PC Engine CD-ROM SYSTEM", at = 32) } == true) return DiscKind.PCE
        return if (systemId(d.s16) == "PSP GAME") DiscKind.PSP else null
    }

    /** Sector 16 [pvd] is a PS1 or a PS2 disc's volume descriptor. */
    fun isPlaystation(pvd: ByteArray?): Boolean = systemId(pvd) == "PLAYSTATION"

    /** [pvd]'s volume (LE u32 at 80, in sectors) is past any CD's: a DVD, which PS1 has none of. */
    fun isDvd(pvd: ByteArray): Boolean = pvd.size >= 84 && Bytes.le32(pvd, 80) > CD_MAX_SECTORS

    /** PS1 or PS2, for an [isPlaystation] disc: a DVD, or [cnf] (its SYSTEM.CNF, null: none) with a BOOT2 line, is PS2. */
    fun playstation(pvd: ByteArray, cnf: ByteArray?): DiscKind {
        val boots2 = cnf?.decodeToString()?.lineSequence()?.any { it.substringBefore('=').trim().equals("BOOT2", ignoreCase = true) } == true
        return if (isDvd(pvd) || boots2) DiscKind.PS2 else DiscKind.PS
    }

    /** The system id of the ISO9660 primary volume descriptor [p], space- or NUL-padded there; null when it is none. */
    private fun systemId(p: ByteArray?): String? {
        if (p == null || p.size < 40 || p[0] != 1.toByte() || !Bytes.startsWithAscii(p, "CD001", at = 1)) return null
        return p.copyOfRange(8, 40).decodeToString().trim { it <= ' ' }
    }

    fun nintendo(head: ByteArray): DiscKind? = when {
        head.matches(0x1C, 0xC2, 0x33, 0x9F, 0x3D) -> DiscKind.GC
        head.matches(0x18, 0x5D, 0x1C, 0x9E, 0xA3) -> DiscKind.WII
        else -> null
    }

    /** The most sectors a CD holds (99 minutes); a bigger volume is a DVD. */
    private const val CD_MAX_SECTORS = 99L * 60 * 75

    private fun ByteArray.matches(at: Int, vararg v: Int): Boolean = size >= at + v.size && v.indices.all { this[at + it] == v[it].toByte() }
}

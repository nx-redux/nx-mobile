package com.nxredux.mobile.library

import com.nxredux.mobile.library.disc.ps1BinBytes
import com.nxredux.mobile.runner.ContentRef
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RomMoverTest {
    private val cue = "FILE \"G (Track 1).bin\" BINARY\n TRACK 01 MODE2/2352\nFILE \"G (Track 2).bin\" BINARY\n TRACK 02 AUDIO\n"

    private fun source(home: List<String> = emptyList()) = FakeRomsSource(
        mapOf(
            "H" to listOf("Roms"), "H/Roms" to listOf("Game Boy Advance (GBA)"), "H/Roms/Game Boy Advance (GBA)" to home,
            "x" to listOf("G.cue", "G (Track 1).bin", "G (Track 2).bin", "K.gba", "N.chd"),
        ),
        texts = mapOf("x/G.cue" to cue),
        bytes = mapOf("x/G (Track 1).bin" to ByteArray(10), "x/G (Track 2).bin" to ByteArray(20), "x/K.gba" to ByteArray(4), "x/N.chd" to ByteArray(4)),
    )

    private fun game(file: String, name: String) = IndexedGame("x", "", file, "x/$file", "x", name)

    private val index = LibraryIndex(
        LibraryIndex.VERSION, "H", emptyList(), emptyMap(),
        listOf(
            IndexedSystem("PS", "Sony PlayStation", games = listOf(game("G.cue", "G"))),
            IndexedSystem("GBA", "Game Boy Advance", folderName = "Game Boy Advance (GBA)", games = listOf(game("K.gba", "K"))),
            IndexedSystem("", "Unassigned", unassigned = true, games = listOf(game("N.chd", "N"))),
        ),
    )

    /**
     * Folder [folder]'s placed games in [index] as move items into the home's console folders: how the mover is fed in
     * these tests (the app only moves the home's own games; an extra folder is never moved from).
     */
    private suspend fun plan(source: RomsSource, index: LibraryIndex, folder: String): List<MoveItem> = index.systems
        .filter { !it.unassigned }
        .flatMap { system ->
            val target = system.folderName.ifEmpty { com.nxredux.mobile.runner.CoreRegistry.consoleOf(system.tag)?.let { "${it.displayName} (${it.tags.first()})" }.orEmpty() }
            if (target.isEmpty()) emptyList() else system.games.filter { it.source == folder }.map { game ->
                val dir = ContentRef(game.folder)
                MoveItem(dir, listOf(game.file) + DiscSheet.loadedNames(source, dir, game.file) + MsuSets.loadedNames(source, dir, game.file, game.badge), target)
            }
        }

    @Test fun a_cue_moves_with_its_bins_and_the_unassigned_stay() = runTest {
        val src = source()
        val mover = RomMover(src, ContentRef("H"))
        val items = plan(src, index, "x")
        assertEquals(listOf("Sony PlayStation (PS)", "Game Boy Advance (GBA)"), items.map { it.targetFolder })
        assertEquals(listOf("G.cue", "G (Track 1).bin", "G (Track 2).bin"), items[0].files)
        val result = mover.run(items, { _, _ -> }) { false }
        assertEquals(MoveResult(moved = 2), result)
        assertEquals(listOf("G.cue", "G (Track 1).bin", "G (Track 2).bin"), listedNames(src, "H/Roms/Sony PlayStation (PS)"))
        assertEquals(listOf("K.gba"), listedNames(src, "H/Roms/Game Boy Advance (GBA)"))
        assertEquals(listOf("N.chd"), listedNames(src, "x"))
    }

    // An m3u whose discs sit in a .disk subfolder takes them along into a .disk of its own; the emptied one goes.
    @Test fun discs_in_a_subfolder_move_into_the_same_subfolder() = runTest {
        val src = FakeRomsSource(
            mapOf(
                "H" to listOf("Roms"), "H/Roms" to emptyList(),
                "x" to listOf("FF7.m3u", ".disk"), "x/.disk" to listOf("FF7 (Disc 1).chd", "FF7 (Disc 2).chd"),
            ),
            texts = mapOf("x/FF7.m3u" to ".disk/FF7 (Disc 1).chd\n.disk/FF7 (Disc 2).chd\n"),
        )
        val ps = LibraryIndex(LibraryIndex.VERSION, "H", emptyList(), emptyMap(), listOf(IndexedSystem("PS", "Sony PlayStation", games = listOf(game("FF7.m3u", "FF7")))))
        val items = plan(src, ps, "x")
        assertEquals(listOf("FF7.m3u", ".disk/FF7 (Disc 1).chd", ".disk/FF7 (Disc 2).chd"), items[0].files)
        assertEquals(MoveResult(moved = 1), RomMover(src, ContentRef("H")).run(items, { _, _ -> }) { false })
        assertEquals(setOf("FF7.m3u", ".disk"), listedNames(src, "H/Roms/Sony PlayStation (PS)").toSet())
        assertEquals(listOf("FF7 (Disc 1).chd", "FF7 (Disc 2).chd"), listedNames(src, "H/Roms/Sony PlayStation (PS)/.disk"))
        assertEquals(emptyList(), listedNames(src, "x"))
    }

    // A disc already in the target's subfolder, in any case, is a clash: nothing moves, and no empty subfolder is left behind.
    @Test fun a_taken_name_in_the_subfolder_is_a_clash() = runTest {
        val src = FakeRomsSource(
            mapOf(
                "H" to listOf("Roms"), "H/Roms" to listOf("Sony PlayStation (PS)"),
                "H/Roms/Sony PlayStation (PS)" to listOf(".DISK"), "H/Roms/Sony PlayStation (PS)/.DISK" to listOf("ff7 (disc 2).chd"),
                "x" to listOf("FF7.m3u", ".disk"), "x/.disk" to listOf("FF7 (Disc 1).chd", "FF7 (Disc 2).chd"),
            ),
            texts = mapOf("x/FF7.m3u" to ".disk/FF7 (Disc 1).chd\n.disk/FF7 (Disc 2).chd\n"),
        )
        val ps = LibraryIndex(LibraryIndex.VERSION, "H", emptyList(), emptyMap(), listOf(IndexedSystem("PS", "Sony PlayStation", games = listOf(game("FF7.m3u", "FF7")))))
        assertEquals(MoveResult(clashed = 1), RomMover(src, ContentRef("H")).run(plan(src, ps, "x"), { _, _ -> }) { false })
        assertEquals(listOf("FF7 (Disc 1).chd", "FF7 (Disc 2).chd"), listedNames(src, "x/.disk").sorted())
        assertEquals(listOf("ff7 (disc 2).chd"), listedNames(src, "H/Roms/Sony PlayStation (PS)/.DISK"))
    }

    // A disc that will not move puts back what moved, and the subfolder made for it goes.
    @Test fun a_failed_disc_in_a_subfolder_undoes_the_set() = runTest {
        val src = FakeRomsSource(
            mapOf(
                "H" to listOf("Roms"), "H/Roms" to emptyList(),
                "x" to listOf("FF7.m3u", ".disk"), "x/.disk" to listOf("FF7 (Disc 1).chd", "FF7 (Disc 2).chd"),
            ),
            texts = mapOf("x/FF7.m3u" to ".disk/FF7 (Disc 1).chd\n.disk/FF7 (Disc 2).chd\n"),
        )
        val ps = LibraryIndex(LibraryIndex.VERSION, "H", emptyList(), emptyMap(), listOf(IndexedSystem("PS", "Sony PlayStation", games = listOf(game("FF7.m3u", "FF7")))))
        val items = plan(src, ps, "x")
        var moves = 0
        src.onMove = { if (++moves == 3) throw IllegalStateException("provider failed") }   // the second disc
        assertEquals(MoveResult(failed = 1), RomMover(src, ContentRef("H")).run(items, { _, _ -> }) { false })
        assertEquals(setOf("FF7.m3u", ".disk"), listedNames(src, "x").toSet())
        assertEquals(listOf("FF7 (Disc 1).chd", "FF7 (Disc 2).chd"), listedNames(src, "x/.disk").sorted())
        assertEquals(emptyList(), listedNames(src, "H/Roms/Sony PlayStation (PS)"))
    }

    // A name already in the target leaves both where they are.
    @Test fun a_clash_leaves_the_game_in_place() = runTest {
        val src = source(home = listOf("K.gba"))
        val mover = RomMover(src, ContentRef("H"))
        val result = mover.run(plan(src, index, "x"), { _, _ -> }) { false }
        assertEquals(MoveResult(moved = 1, clashed = 1), result)
        assertTrue("K.gba" in listedNames(src, "x"))
    }

    @Test fun without_a_provider_move_it_copies_then_deletes() = runTest {
        val src = source().apply { moveRefused = true }
        val mover = RomMover(src, ContentRef("H"))
        assertEquals(2, mover.run(plan(src, index, "x"), { _, _ -> }) { false }.moved)
        assertEquals(listOf("N.chd"), listedNames(src, "x"))
    }

    // Cancel stops between games; the first moved whole, the second untouched.
    @Test fun cancel_stops_after_the_current_game() = runTest {
        val src = source()
        val mover = RomMover(src, ContentRef("H"))
        var done = 0
        val result = mover.run(plan(src, index, "x"), { d, _ -> done = d }) { done >= 1 }
        assertEquals(MoveResult(moved = 1, cancelled = true), result)
        assertTrue("K.gba" in listedNames(src, "x"))
        assertFalse("G.cue" in listedNames(src, "x"))
    }

    // A move that cannot happen (no target folder, a refused copy) is a failure, not a name clash.
    @Test fun a_refused_move_is_a_failure_not_a_clash() = runTest {
        val src = source().apply { moveRefused = true; readOnlyPaths += "H/Roms/Sony PlayStation (PS)" }
        val mover = RomMover(src, ContentRef("H"))
        assertEquals(MoveResult(moved = 1, failed = 1), mover.run(plan(src, index, "x"), { _, _ -> }) { false })
        assertTrue("G.cue" in listedNames(src, "x"))
    }

    // A cancelled coroutine (the app closing) mid-set still moves the set whole.
    @Test fun cancelling_the_job_mid_set_leaves_no_half_set() = runTest {
        val src = source()
        val mover = RomMover(src, ContentRef("H"))
        val items = plan(src, index, "x")
        val job = launch { mover.run(items, { _, _ -> }) { false } }
        src.onMove = { job.cancel() }                                     // at the cue's first file
        job.join()
        val moved = listedNames(src, "H/Roms/Sony PlayStation (PS)")
        assertTrue(moved.isEmpty() || moved.size == 3, "$moved")
        assertTrue(listedNames(src, "x").none { it.startsWith("G") } || listedNames(src, "x").count { it.startsWith("G") } == 3)
    }

    // A home's outside games: into Roms by console (a disc folder as a folder), and the folders they empty go.
    @Test fun loose_home_files_move_into_roms_disc_folders_whole_and_emptied_folders_go() = runTest {
        val src = FakeRomsSource(
            mapOf(
                "H" to listOf("Roms", "Stuff"), "H/Roms" to listOf("Game Boy Advance (GBA)"), "H/Roms/Game Boy Advance (GBA)" to listOf("Old.gba"),
                "H/Stuff" to listOf("K.gba", "PS"), "H/Stuff/PS" to listOf("G"), "H/Stuff/PS/G" to listOf("G.cue", "G (Track 1).bin", "G (Track 2).bin"),
            ),
            texts = mapOf("H/Stuff/PS/G/G.cue" to cue),
            bytes = mapOf("H/Stuff/K.gba" to ByteArray(4), "H/Stuff/PS/G/G (Track 1).bin" to ByteArray(10), "H/Stuff/PS/G/G (Track 2).bin" to ByteArray(20)),
        )
        val files = LibraryScanner(src).scanOutsideConsoles(ContentRef("H"), emptyMap())
        val homeIndex = LibraryIndex(LibraryIndex.VERSION, "H", emptyList(), emptyMap(),
            listOf(IndexedSystem("GBA", "Game Boy Advance", folderName = "Game Boy Advance (GBA)", games = emptyList())))
        val mover = RomMover(src, ContentRef("H"))
        val r = mover.run(mover.planLoose(files, homeIndex), { _, _ -> }) { false }
        mover.pruneEmpty(ContentRef("H"), files.map { it.relativeDir })
        assertEquals(MoveResult(moved = 2), r)
        assertEquals(setOf("Old.gba", "K.gba"), listedNames(src, "H/Roms/Game Boy Advance (GBA)").toSet())
        assertEquals(setOf("G.cue", "G (Track 1).bin", "G (Track 2).bin"), listedNames(src, "H/Roms/Sony PlayStation (PS)/G").toSet())
        assertEquals(listOf("Roms"), listedNames(src, "H"))                     // Stuff, Stuff/PS and Stuff/PS/G emptied: gone
    }

    // A disc folder whose m3u loads from its own .disk subfolder takes the discs along.
    @Test fun a_disc_folder_moves_with_the_discs_its_sheet_loads_from_a_subfolder() = runTest {
        val src = FakeRomsSource(
            mapOf(
                "H" to listOf("Roms", "PS"), "H/Roms" to emptyList(), "H/PS" to listOf("G"), "H/PS/G" to listOf("G.m3u", ".disk"),
                "H/PS/G/.disk" to listOf("G (Disc 1).cue", "G (Disc 1).bin"),
            ),
            texts = mapOf("H/PS/G/G.m3u" to ".disk/G (Disc 1).cue\n", "H/PS/G/.disk/G (Disc 1).cue" to "FILE \"G (Disc 1).bin\" BINARY\n"),
            bytes = mapOf("H/PS/G/.disk/G (Disc 1).bin" to ByteArray(10)),
        )
        val files = LibraryScanner(src).scanOutsideConsoles(ContentRef("H"), emptyMap())
        val mover = RomMover(src, ContentRef("H"))
        val r = mover.run(mover.planLoose(files, LibraryIndex(LibraryIndex.VERSION, "H", emptyList(), emptyMap(), emptyList())), { _, _ -> }) { false }
        assertEquals(MoveResult(moved = 1), r)
        assertEquals(listOf("G.m3u"), listedNames(src, "H/Roms/Sony PlayStation (PS)/G").filter { it != ".disk" })
        assertEquals(setOf("G (Disc 1).cue", "G (Disc 1).bin"), listedNames(src, "H/Roms/Sony PlayStation (PS)/G/.disk").toSet())
    }

    @Test fun a_disc_folder_moves_with_the_sbi_beside_a_disc_in_its_subfolder() = runTest {
        val src = FakeRomsSource(
            mapOf(
                "H" to listOf("Roms", "PS"), "H/Roms" to emptyList(), "H/PS" to listOf("G"), "H/PS/G" to listOf("G.m3u", ".disk"),
                "H/PS/G/.disk" to listOf("G (Disc 1).chd", "G (Disc 1).sbi"),
            ),
            texts = mapOf("H/PS/G/G.m3u" to ".disk/G (Disc 1).chd\n"),
            bytes = mapOf("H/PS/G/.disk/G (Disc 1).chd" to ByteArray(10), "H/PS/G/.disk/G (Disc 1).sbi" to ByteArray(4)),
        )
        val files = LibraryScanner(src).scanOutsideConsoles(ContentRef("H"), emptyMap())
        val mover = RomMover(src, ContentRef("H"))
        assertEquals(MoveResult(moved = 1), mover.run(mover.planLoose(files, noIndex), { _, _ -> }) { false })
        assertEquals(setOf("G (Disc 1).chd", "G (Disc 1).sbi"), listedNames(src, "H/Roms/Sony PlayStation (PS)/G/.disk").toSet())
    }

    @Test fun a_loose_disc_set_outside_roms_gets_no_playlist_and_moves_whole() = runTest {
        val src = FakeRomsSource(
            mapOf("H" to listOf("Roms", "PSX"), "H/Roms" to emptyList(), "H/PSX" to listOf("FF7 (Disc 1).chd", "FF7 (Disc 2).chd")),
            bytes = mapOf("H/PSX/FF7 (Disc 1).chd" to ByteArray(4), "H/PSX/FF7 (Disc 2).chd" to ByteArray(4)),
        )
        val files = LibraryScanner(src).scanOutsideConsoles(ContentRef("H"), emptyMap())
        assertEquals(listOf("FF7 (Disc 1).chd"), files.map { it.entry.name })   // no playlist is written outside Roms
        assertEquals(emptyList(), src.written)
        val mover = RomMover(src, ContentRef("H"))
        val items = mover.planLoose(files, LibraryIndex(LibraryIndex.VERSION, "H", emptyList(), emptyMap(), emptyList()))
        assertEquals(listOf(listOf("FF7 (Disc 1).chd", "FF7 (Disc 2).chd")), items.map { it.files })
    }

    @Test fun a_loose_ps1_disc_moves_with_its_sbi() = runTest {
        val src = FakeRomsSource(
            mapOf("H" to listOf("Roms", "PSX"), "H/Roms" to emptyList(), "H/PSX" to listOf("Dino Crisis (Spain).chd", "Dino Crisis (Spain).sbi", "Crash.chd")),
            bytes = mapOf("H/PSX/Dino Crisis (Spain).chd" to ByteArray(4), "H/PSX/Crash.chd" to ByteArray(4)),
        )
        val files = LibraryScanner(src).scanOutsideConsoles(ContentRef("H"), emptyMap())
        val items = RomMover(src, ContentRef("H")).planLoose(files, noIndex)
        assertEquals(setOf(listOf("Dino Crisis (Spain).chd", "Dino Crisis (Spain).sbi"), listOf("Crash.chd")), items.map { it.files }.toSet())
    }

    @Test fun a_loose_file_whose_name_is_taken_stays_with_its_folder() = runTest {
        val src = FakeRomsSource(
            mapOf("H" to listOf("Roms", "Stuff"), "H/Roms" to listOf("Game Boy Advance (GBA)"), "H/Roms/Game Boy Advance (GBA)" to listOf("K.gba"), "H/Stuff" to listOf("K.gba")),
            bytes = mapOf("H/Stuff/K.gba" to ByteArray(4)),
        )
        val files = LibraryScanner(src).scanOutsideConsoles(ContentRef("H"), emptyMap())
        val mover = RomMover(src, ContentRef("H"))
        val r = mover.run(mover.planLoose(files, LibraryIndex(LibraryIndex.VERSION, "H", emptyList(), emptyMap(), emptyList())), { _, _ -> }) { false }
        mover.pruneEmpty(ContentRef("H"), files.map { it.relativeDir })
        assertEquals(MoveResult(clashed = 1), r)
        assertEquals(listOf("K.gba"), listedNames(src, "H/Stuff"))
    }

    // A folder is removed only when its parent's listing still shows it: a provider whose listings come back empty
    // (the Fold's Android 17 fault) never gets a delete that would take a full folder with it.
    @Test fun nothing_is_pruned_while_listings_come_back_empty() = runTest {
        val src = FakeRomsSource(mapOf("H" to listOf("Roms", "Stuff"), "H/Stuff" to listOf("K.gba")))
        var deletes = 0
        val counting = object : RomsSource by src {
            override suspend fun deleteEmptyDirectory(parent: ContentRef, name: String): Boolean { deletes++; return src.deleteEmptyDirectory(parent, name) }
        }
        src.listingFault = ListingFault.EMPTY
        RomMover(counting, ContentRef("H")).pruneEmpty(ContentRef("H"), listOf("Stuff"))
        assertEquals(0, deletes)
    }

    // A folder where a game stayed (a clash) is kept even when its listing comes back empty; one whose games all moved goes.
    @Test fun a_folder_where_a_game_stayed_is_never_pruned() = runTest {
        val src = FakeRomsSource(mapOf("H" to listOf("Roms", "Stuff", "Done"), "H/Stuff" to listOf("K.gba"), "H/Done" to emptyList()))
        var deletes = 0
        val faulty = object : RomsSource by src {
            override suspend fun listChildren(dir: ContentRef) = if (dir.value == "H/Stuff") emptyList() else src.listChildren(dir)
            override suspend fun deleteEmptyDirectory(parent: ContentRef, name: String): Boolean { deletes++; return src.deleteEmptyDirectory(parent, name) }
        }
        RomMover(faulty, ContentRef("H")).pruneEmpty(ContentRef("H"), listOf("Stuff", "Done"), keep = listOf("Stuff"))
        assertEquals(1, deletes)                                          // Done only
        assertEquals(listOf("Roms", "Stuff"), src.listChildren(ContentRef("H")).map { it.name })
    }

    @Test fun a_legacy_cue_moves_with_its_bins_under_their_names_on_disk() = runTest {
        val bins = listOf("Pok\u00e9mon (Track 1).bin", "Pok\u00e9mon (Track 2).bin")
        val src = FakeRomsSource(
            mapOf("H" to listOf("Roms"), "H/Roms" to emptyList(), "x" to listOf("P.cue") + bins),
            texts = mapOf("x/P.cue" to legacyCueUtf8),
            bytes = mapOf("x/P.cue" to legacyCueBytes, "x/${bins[0]}" to ByteArray(10), "x/${bins[1]}" to ByteArray(20)),
        )
        val idx = LibraryIndex(LibraryIndex.VERSION, "H", emptyList(), emptyMap(), listOf(IndexedSystem("PS", "Sony PlayStation", games = listOf(game("P.cue", "P")))))
        val mover = RomMover(src, ContentRef("H"))
        val items = plan(src, idx, "x")
        assertEquals(listOf("P.cue") + bins, items.single().files)
        assertEquals(MoveResult(moved = 1), mover.run(items, { _, _ -> }) { false })
        assertEquals(listOf("P.cue") + bins, listedNames(src, "H/Roms/Sony PlayStation (PS)"))
    }

    @Test fun a_loose_legacy_cue_moves_with_its_bins() = runTest {
        val bins = listOf("Pok\u00e9mon (Track 1).bin", "Pok\u00e9mon (Track 2).bin")
        val src = FakeRomsSource(
            mapOf("H" to listOf("Roms", "Stuff"), "H/Roms" to emptyList(), "H/Stuff" to listOf("P.cue") + bins),
            texts = mapOf("H/Stuff/P.cue" to legacyCueUtf8),
            bytes = mapOf("H/Stuff/P.cue" to legacyCueBytes, "H/Stuff/${bins[0]}" to ps1BinBytes(), "H/Stuff/${bins[1]}" to ByteArray(20)),
        )
        val files = LibraryScanner(src).scanOutsideConsoles(ContentRef("H"), emptyMap())
        val mover = RomMover(src, ContentRef("H"))
        val items = mover.planLoose(files, LibraryIndex(LibraryIndex.VERSION, "H", emptyList(), emptyMap(), emptyList()))
        assertEquals(listOf("P.cue") + bins, items.single().files)
        assertEquals(MoveResult(moved = 1), mover.run(items, { _, _ -> }) { false })
    }

    private val noIndex = LibraryIndex(LibraryIndex.VERSION, "H", emptyList(), emptyMap(), emptyList())

    // A game that is its folder (a dump, a disc whose tracks are named alike in every game) stays; the rest of the tree moves.
    @Test fun a_game_that_needs_its_folder_is_not_planned() = runTest {
        val src = FakeRomsSource(mapOf(
            "H" to listOf("Roms"), "H/Roms" to listOf("PSP", "Dreamcast"),
            "H/Roms/PSP" to listOf("Patapon", "Lumines.pbp"), "H/Roms/PSP/Patapon" to listOf("EBOOT.PBP"),
            "H/Roms/Dreamcast" to listOf("Shenmue", "Crazy Taxi", "ikaruga", "ikaruga.zip"),
            "H/Roms/Dreamcast/Shenmue" to listOf("disc.gdi", "track01.bin"), "H/Roms/Dreamcast/Crazy Taxi" to listOf("Crazy Taxi.chd"),
            "H/Roms/Dreamcast/ikaruga" to listOf("gdl-0010.chd"),
        ))
        val files = LibraryScanner(src).scanOutsideConsoles(ContentRef("H"), emptyMap())
        val planned = RomMover(src, ContentRef("H")).planLoose(files, noIndex).map { it.files.first() }.toSet()
        assertFalse("EBOOT.PBP" in planned); assertFalse("disc.gdi" in planned); assertFalse("gdl-0010.chd" in planned)
        assertTrue("Lumines.pbp" in planned); assertTrue("Crazy Taxi.chd" in planned)
    }

    // A playlist in Roms itself moves with discs beside it, and stays when its discs are a console folder's.
    @Test fun a_playlist_of_a_console_folders_discs_stays() = runTest {
        val src = FakeRomsSource(
            mapOf("H" to listOf("Roms"), "H/Roms" to listOf("Sony PlayStation (PS)", "FF7.m3u"), "H/Roms/Sony PlayStation (PS)" to listOf("FF7 (Disc 1).chd")),
            texts = mapOf("H/Roms/FF7.m3u" to "Sony PlayStation (PS)/FF7 (Disc 1).chd\n"),
        )
        val m3u = LooseFile(src.child(ContentRef("H/Roms"), "FF7.m3u")!!, ContentRef("H/Roms"), "Roms", "PS")
        assertEquals(emptyList(), RomMover(src, ContentRef("H")).planLoose(listOf(m3u), noIndex))
    }

    @Test fun a_set_with_a_missing_file_is_not_touched() = runTest {
        val src = FakeRomsSource(mapOf("H" to listOf("Roms", "In"), "H/Roms" to emptyList(), "H/In" to listOf("G.cue", "G (Track 1).bin")))
        val item = MoveItem(ContentRef("H/In"), listOf("G.cue", "G (Track 1).bin", "G (Track 2).bin"), "Sony PlayStation (PS)")
        val r = RomMover(src, ContentRef("H")).run(listOf(item), { _, _ -> }) { false }
        assertEquals(MoveResult(failed = 1), r)
        assertEquals(setOf("G.cue", "G (Track 1).bin"), src.listChildren(ContentRef("H/In")).map { it.name }.toSet())
    }
}

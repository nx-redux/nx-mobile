package com.nxredux.mobile.ui

import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.storage.LocalFiles
import com.nxredux.mobile.storage.LocalVolume
import com.nxredux.mobile.ui.components.ListSelection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** The home folder a storage holds: the folder [name] at [volume]'s root, the only place a home is made. */
internal fun storageHome(volume: LocalVolume, name: String): ContentRef = FileRefs.of("${volume.path.trimEnd('/')}/$name")

/** [storageHome] made when missing; null when it cannot be made or takes no new files (saves and badges are written there). */
internal suspend fun LocalFiles.makeStorageHome(volume: LocalVolume, name: String): ContentRef? {
    val root = volume.path.trimEnd('/')
    val dir = "$root/$name"
    if (!isDirectory(dir)) mkdir(root, name)
    return FileRefs.of(dir).takeIf { canWrite(dir) }
}

/** What the home's storage choice needs from [AppState]. */
internal interface HomeStorageHost {
    /** The home read now. */
    fun home(): ContentRef?
    /** Makes [ref] the home and scans it ([AppState.setHome]); [then] once that scan ended with the home kept. */
    fun setHome(ref: ContentRef, then: () -> Unit)
    /** The library loads on the home now ([AppState.load]). */
    fun load()
    fun openSettings(section: SettingsSection)
    fun showNotice(text: String)
    /** [ref] as the pages name a folder. */
    fun folderName(ref: ContentRef): String
}

/**
 * Settings' Home folder with All files access ([Screen.HomeStorage]): the home goes to another storage's NX Redux
 * folder and nowhere else. The app moves nothing (a home holds every ROM, and the old one may be another build's), so
 * the page names the old folder for the player to move.
 */
internal class HomeStorageController(
    private val scope: CoroutineScope,
    private val screen: MutableStateFlow<Screen>,
    private val selection: MutableStateFlow<ListSelection>,
    private val error: MutableStateFlow<String?>,
    private val deps: AppDeps,
    private val host: HomeStorageHost,
) {
    /** Where the page goes when it is left: the Settings page the row is on. */
    private var then: SettingsSection? = null
    private var work: Job? = null

    /** No storage but the home's own was there when last read ([refresh]): Library's row shows nothing behind it. */
    var fixed = false
        private set

    /** The storages the home [from] can go to: each whose NX Redux folder it is not already. */
    private suspend fun choices(files: LocalFiles, from: ContentRef): List<LocalVolume> =
        files.volumes().filter { storageHome(it, deps.homeFolderName) != from }

    /** Reads the storages again (a card comes and goes while the app is away); [changed] when [fixed] turned. */
    fun refresh(changed: () -> Unit) {
        val files = deps.localFiles ?: return
        val from = host.home() ?: return
        scope.launch {
            val now = choices(files, from).isEmpty()
            if (now != fixed) { fixed = now; changed() }
        }
    }

    /** A on the Home folder row: the storages to choose from, or a notice when the home's own is the only one. */
    fun open(then: SettingsSection?) {
        val files = deps.localFiles ?: return
        val from = host.home() ?: return
        if (work?.isActive == true) return
        val origin = screen.value
        work = scope.launch {
            val volumes = choices(files, from)
            fixed = volumes.isEmpty()
            if (screen.value != origin) return@launch
            if (volumes.isEmpty()) { host.showNotice(NO_OTHER_STORAGE); return@launch }
            this@HomeStorageController.then = then
            screen.value = Screen.HomeStorage(from, volumes)
            selection.value = ListSelection(0, volumes.size)
        }
    }

    /** A or a tap on row [index]: that storage's folder becomes the home; OK once it has. */
    fun row(index: Int) {
        val s = screen.value as? Screen.HomeStorage ?: return
        if (s.made != null) return leave()
        val files = deps.localFiles ?: return
        val volume = s.volumes.getOrNull(index) ?: return
        // One at a time: a second A while the folder is made would set the home twice, with two scans.
        if (work?.isActive == true) return
        work = scope.launch {
            val ref = files.makeStorageHome(volume, deps.homeFolderName)
            if (screen.value != s) return@launch
            if (ref == null) { error.value = "Could not make an ${deps.homeFolderName} folder on ${volume.name}."; return@launch }
            host.setHome(ref) { screen.value = s.copy(made = ref); selection.value = ListSelection(0, 1) }
        }
    }

    /** B, or OK once the home changed: back to the Settings page the row is on, else the library. */
    fun leave() {
        if (screen.value !is Screen.HomeStorage) return
        val section = then
        then = null
        if (section != null) host.openSettings(section) else host.load()
    }

    /** The page's headline and lines. */
    fun text(s: Screen.HomeStorage): Pair<String, List<String>> {
        val old = host.folderName(s.from)
        return if (s.made == null) "Change the home folder's storage" to listOf(
            "NX Redux makes an ${deps.homeFolderName} folder on the storage you choose and uses it from then on.",
            "Nothing is moved. Your games, saves and settings stay in $old until you move them yourself.",
        ) else "Home folder changed" to listOf(
            "NX Redux now uses ${host.folderName(s.made)}.",
            "Your games, saves and settings are still in $old. Move what is in it into the new folder with a file manager to keep them.",
        )
    }
}

/** The Home folder row's notice when no storage but the home's own is there. */
internal const val NO_OTHER_STORAGE = "The home folder stays here: there is no other storage to use."

/** [s]'s rows: a storage each; OK once the home changed. */
internal fun homeStorageRows(s: Screen.HomeStorage): List<String> = if (s.made != null) listOf("OK") else s.volumes.map { it.name }

/** "SD card" beside a storage other than the phone's own that does not say so by its name. */
internal fun storageValues(volumes: List<LocalVolume>): List<String?> =
    volumes.map { if (it.primary || it.name.contains("SD card", ignoreCase = true)) null else "SD card" }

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
    /** True, with the error said, when [ref] cannot be the home ([AppState.homeRefused]). */
    fun homeRefused(ref: ContentRef): Boolean
    /** Makes [ref] the home and scans it ([AppState.setHome]); [then] once that scan ended with the home kept. */
    fun setHome(ref: ContentRef, then: () -> Unit)
    /** The library loads on the home now ([AppState.load]). */
    fun load()
    fun openSettings(section: SettingsSection)
    fun showNotice(text: String)
    /** [ref] as the pages name a folder. */
    fun folderName(ref: ContentRef): String
    /** [HomeStorageController.fixed] turned: Library's row shows it. */
    fun fixedChanged()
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

    private fun fixedIs(now: Boolean) {
        if (now == fixed) return
        fixed = now
        host.fixedChanged()
    }

    private fun home(volume: LocalVolume): ContentRef = storageHome(volume, deps.homeFolderName)

    /** Reads the storages again: a card comes and goes while the app is away, and the home changes. */
    fun refresh() {
        val files = deps.localFiles ?: return
        val from = host.home() ?: return
        scope.launch { fixedIs(files.volumes().none { home(it) != from }) }
    }

    /** A on the Home folder row: the storages to choose from, or a notice when the home's own is the only one. */
    fun open(then: SettingsSection?) {
        val files = deps.localFiles ?: return
        val from = host.home() ?: return
        if (work?.isActive == true) return
        val origin = screen.value
        work = scope.launch {
            val all = files.volumes()
            val volumes = all.filter { home(it) != from }
            fixedIs(volumes.isEmpty())
            if (screen.value != origin) return@launch
            if (volumes.isEmpty()) { host.showNotice(NO_OTHER_STORAGE); return@launch }
            this@HomeStorageController.then = then
            // A home an earlier version let the player pick anywhere: no storage offers it, so leaving it is for good.
            val lost = volumes.size == all.size && !inMedia(from)
            screen.value = Screen.HomeStorage(from, volumes, lost = lost)
            selection.value = ListSelection(0, volumes.size)
        }
    }

    private fun inMedia(ref: ContentRef): Boolean = deps.homes?.media?.let { FileRefs.within(it, ref) } == true

    /** A or a tap on row [index]: that storage's folder becomes the home; OK once it has. */
    fun row(index: Int) {
        val s = screen.value as? Screen.HomeStorage ?: return
        if (s.made != null) return leave()
        val files = deps.localFiles ?: return
        val volume = s.volumes.getOrNull(index) ?: return
        // One at a time: a second A while the folder is made would set the home twice, with two scans.
        if (work?.isActive == true) return
        // Before anything is made: a folder inside an extra ROM folder would be a write to it.
        if (host.homeRefused(home(volume))) return
        work = scope.launch {
            val used = files.isDirectory("${FileRefs.path(home(volume))}/.userdata")
            val ref = files.makeStorageHome(volume, deps.homeFolderName)
            if (screen.value != s) return@launch
            if (ref == null) { error.value = "Could not make an ${deps.homeFolderName} folder on ${volume.name}."; return@launch }
            host.setHome(ref) {
                screen.value = s.copy(made = ref, used = used)
                selection.value = ListSelection(0, 1)
                refresh()
            }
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
        // A picker home's files have no path: its saves and settings are in the media folder, not beside its games.
        val data = deps.homes?.media?.takeIf { !FileRefs.isFile(s.from) }?.let(host::folderName)
        fun kept(verb: String, tail: String) =
            if (data == null) "Your games, saves and settings $verb in $old$tail" else "Your games $verb in $old, and your saves and settings in $data$tail"
        if (s.made == null) return "Change the home folder's storage" to listOfNotNull(
            "NX Redux uses the ${deps.homeFolderName} folder on the storage you choose from then on, and makes it when it is not there.",
            "Nothing is moved. ${kept("stay", " until you move them yourself.")}",
            "$old can't be chosen as the home again after this.".takeIf { s.lost },
        )
        val now = "NX Redux now uses ${host.folderName(s.made)}."
        // A folder with its own games and saves: told to move the old ones over it, a player would replace them.
        val rest = if (s.used) "It was used before, so its own games and saves show now. What was in ${if (data == null) old else "$old and $data"} is still there."
        else kept("are still", ". Move them into the new folder with a file manager to keep them.")
        return "Home folder changed" to listOf(now, rest)
    }
}

/** The Home folder row's notice when no storage but the home's own is there. */
internal const val NO_OTHER_STORAGE = "The home folder stays here: there is no other storage to use."

/** [s]'s rows: a storage each (a lone one as the button it is drawn as); OK once the home changed. */
internal fun homeStorageRows(s: Screen.HomeStorage): List<String> = when {
    s.made != null -> listOf("OK")
    s.volumes.size == 1 -> listOf("Use ${s.volumes[0].name}")
    else -> s.volumes.map { it.name }
}

/** "SD card" beside a storage other than the phone's own that does not say so by its name. */
internal fun storageValues(volumes: List<LocalVolume>): List<String?> =
    volumes.map { if (it.primary || it.name.contains("SD card", ignoreCase = true)) null else "SD card" }

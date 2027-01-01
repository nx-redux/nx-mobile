package com.nxredux.mobile.settings

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import androidx.core.net.toUri
import com.nxredux.mobile.netplay.usb.UsbAutoLink
import com.nxredux.mobile.netplay.usb.UsbAutoStatus
import com.nxredux.mobile.netplay.usb.UsbCables
import com.nxredux.mobile.netplay.usb.UsbPeer
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.runner.PicturePlace
import com.nxredux.mobile.runner.SwitcherAnswer
import com.nxredux.mobile.runner.SwitcherHandOverHub
import com.nxredux.mobile.storage.DataRoot
import com.swordfish.libretrodroid.NxLog

/**
 * The game process's calls into the main process: its settings writes and refreshes ([ProviderPreferences]; reads come
 * from its own copy of the file), the data root and USB cable the main process owns ([DataRoot], [UsbCables]),
 * Kids Mode's in-memory state ([com.nxredux.mobile.kids.AndroidKids]), and the Game Switcher's hand-over
 * ([SwitcherHandOverHub]). The provider has no `process` attribute, so it always runs where the real
 * [android.content.SharedPreferences] live. Not exported.
 */
class PrefsProvider : ContentProvider() {
    override fun onCreate(): Boolean {
        context?.let(SwitcherHandOverHub::attach)
        return true
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val context = context ?: return null
        when (method) {
            METHOD_DATA_ROOT_SETTLED -> return encode(mapOf(RESULT_PATH to DataRoot.settled(context).path))
            // Kids Mode: Parent mode lives in this process's memory only; the game process asks before it refuses a game.
            METHOD_KIDS_PARENT -> return encode(mapOf(RESULT_OK to com.nxredux.mobile.kids.AndroidKids.parentNow()))
            METHOD_KIDS_SETTINGS_HIDDEN -> return encode(mapOf(RESULT_OK to com.nxredux.mobile.kids.AndroidKids.gameSettingsHiddenNow(context)))
            METHOD_USB_CABLE_AUTO -> {
                val cable = UsbCables.get(context)
                cable.autoSeen()
                val token = if (decode(extras ?: Bundle())[ARG_START] == true) cable.startAuto() else null
                return encode(mapOf(RESULT_PEER to cable.peer().name, RESULT_LINK to cable.autoLink().name, RESULT_TOKEN to (token ?: NO_TOKEN)))
            }
            METHOD_SWITCHER_OPEN -> {
                val args = decode(extras ?: Bundle())
                val gamePath = args[ARG_GAME_PATH] as? String ?: return null
                val place = (args[ARG_PLACE] as? String)?.let(PicturePlace::decode)
                val menu = SwitcherHandOverHub.open(gamePath, args[ARG_FRAME_PATH] as? String, alive = args[ARG_ALIVE] == true, place)
                return encode(switcherResult(menu))
            }
            METHOD_SWITCHER_AREA -> return encode(switcherResult(SwitcherHandOverHub.menuNow))
            METHOD_USB_CABLE_STOP_IF -> {
                (decode(extras ?: Bundle())[ARG_TOKEN] as? Long)?.let { UsbCables.get(context).stopIf(it) }
                return encode(mapOf(RESULT_OK to true))
            }
        }
        if (method == METHOD_GET_ALL_FILES) {
            @Suppress("UNCHECKED_CAST")
            val names = decode(extras ?: Bundle())[ARG_NAMES] as? List<String> ?: return null
            return encode(mapOf(RESULT_FILES to names.associateWith { HashMap(context.getSharedPreferences(it, Context.MODE_PRIVATE).all) }))
        }
        val name = arg ?: return null
        val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        return when (method) {
            METHOD_APPLY -> {
                val args = decode(extras ?: Bundle())
                val editor = prefs.edit()
                if (args[ARG_CLEAR] == true) editor.clear()
                @Suppress("UNCHECKED_CAST")
                (args[ARG_REMOVE] as? List<String>)?.forEach { editor.remove(it) }
                @Suppress("UNCHECKED_CAST")
                (args[ARG_PUT] as? Map<String, Any?>)?.forEach { (key, value) ->
                    @Suppress("UNCHECKED_CAST")
                    when (value) {
                        is Boolean -> editor.putBoolean(key, value)
                        is Int -> editor.putInt(key, value)
                        is Long -> editor.putLong(key, value)
                        is Float -> editor.putFloat(key, value)
                        is String -> editor.putString(key, value)
                        is Set<*> -> editor.putStringSet(key, (value as Set<String>).toMutableSet())
                    }
                }
                encode(mapOf(RESULT_OK to editor.commit()))
            }
            else -> null
        }
    }

    override fun query(uri: Uri, projection: Array<String>?, selection: String?, selectionArgs: Array<String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?) = 0

    companion object {
        /** Extras [ARG_PUT] (key to value), [ARG_REMOVE] (keys), [ARG_CLEAR]; applied with commit. Result [RESULT_OK]. */
        const val METHOD_APPLY = "apply"
        const val ARG_PUT = "put"
        const val ARG_REMOVE = "remove"
        const val ARG_CLEAR = "clear"
        const val RESULT_OK = "ok"
        /**
         * Every entry of each file named in [ARG_NAMES] as this process holds it now, in one call; result
         * [RESULT_FILES] (name to its entries, key to value). The `arg` name is unused.
         */
        const val METHOD_GET_ALL_FILES = "getAllFiles"
        const val ARG_NAMES = "names"
        const val RESULT_FILES = "files"
        /** The data root as [DataRoot.settled] answers in the main process; result [RESULT_PATH]. The `arg` name is unused. */
        const val METHOD_DATA_ROOT_SETTLED = "dataRootSettled"
        const val RESULT_PATH = "path"
        /** [ARG_TOKEN]: the game's netplay session over USB has ended; the menu's cable stops unless a newer start took it. */
        const val METHOD_USB_CABLE_STOP_IF = "usbCableStopIf"
        const val ARG_TOKEN = "token"
        /**
         * A game on the automatic route asks about the cable, and with [ARG_START] starts it for itself. Results
         * [RESULT_PEER] and [RESULT_LINK] (enum names), and [RESULT_TOKEN] when this call started it.
         */
        const val METHOD_USB_CABLE_AUTO = "usbCableAuto"
        const val ARG_START = "start"
        const val RESULT_PEER = "peer"
        const val RESULT_LINK = "link"
        const val RESULT_TOKEN = "token"
        private const val NO_TOKEN = -1L

        /** Kids Mode: the main process holds Parent mode now; result [RESULT_OK]. The `arg` name is unused. */
        const val METHOD_KIDS_PARENT = "kidsParent"
        const val METHOD_KIDS_SETTINGS_HIDDEN = "kidsSettingsHidden"

        /**
         * The game at [ARG_GAME_PATH] asks for the Game Switcher with itself as the first card: its picture's file
         * ([ARG_FRAME_PATH]) and place ([ARG_PLACE], a [PicturePlace]), when it has them, and whether it stays paused
         * behind the menu ([ARG_ALIVE]). Results: whether the menu took it in time ([RESULT_TAKEN]), its window
         * ([RESULT_WINDOW_W], [RESULT_WINDOW_H]) and content area ([RESULT_X], [RESULT_Y], [RESULT_W], [RESULT_H]; none
         * before its first layout). The `arg` name is unused.
         */
        const val METHOD_SWITCHER_OPEN = "switcherOpen"
        /** The menu's window and content area alone, as [METHOD_SWITCHER_OPEN] answers them. The `arg` name is unused. */
        const val METHOD_SWITCHER_AREA = "switcherArea"
        const val ARG_GAME_PATH = "gamePath"
        const val ARG_FRAME_PATH = "framePath"
        const val ARG_ALIVE = "alive"
        const val ARG_PLACE = "place"
        const val RESULT_TAKEN = "taken"
        const val RESULT_WINDOW_W = "windowW"
        const val RESULT_WINDOW_H = "windowH"
        const val RESULT_X = "x"
        const val RESULT_Y = "y"
        const val RESULT_W = "w"
        const val RESULT_H = "h"

        fun authority(context: Context) = context.packageName + ".prefs"

        /** From the game process: the main process holds Kids Mode's Parent mode. Blocking (a Binder call): off the main thread. */
        fun kidsParent(context: Context): Boolean = channel(context).call(METHOD_KIDS_PARENT, "", emptyMap())[RESULT_OK] == true

        /** From the game process: Kids Mode hides the game's settings from a kid (on, and no Parent mode in the main process). Blocking. */
        fun kidsSettingsHidden(context: Context): Boolean = channel(context).call(METHOD_KIDS_SETTINGS_HIDDEN, "", emptyMap())[RESULT_OK] == true

        /** From the game process: the Game Switcher, this game its first card; null when the call failed. Blocking. */
        fun switcherOpen(context: Context, gamePath: String, framePath: String?, alive: Boolean, place: PicturePlace?): SwitcherAnswer? = runCatching {
            val args = mapOf(ARG_GAME_PATH to gamePath, ARG_FRAME_PATH to framePath, ARG_ALIVE to alive, ARG_PLACE to place?.encode())
            switcherAnswer(channel(context).call(METHOD_SWITCHER_OPEN, "", args))
        }.onFailure { NxLog.w("NXAPP", "the menu did not answer for the Game Switcher", it) }.getOrNull()

        /** From the game process: where the menu would show the switcher; null when the call failed. Blocking. */
        fun switcherArea(context: Context): SwitcherAnswer? = runCatching {
            switcherAnswer(channel(context).call(METHOD_SWITCHER_AREA, "", emptyMap()))
        }.onFailure { NxLog.w("NXAPP", "the menu did not say where the Game Switcher is", it) }.getOrNull()

        private fun switcherResult(menu: SwitcherAnswer): Map<String, Any?> {
            val area = menu.area?.let { mapOf(RESULT_X to it.x, RESULT_Y to it.y, RESULT_W to it.width, RESULT_H to it.height) }
            return mapOf(RESULT_WINDOW_W to menu.windowW, RESULT_WINDOW_H to menu.windowH, RESULT_TAKEN to menu.taken) + area.orEmpty()
        }

        private fun switcherAnswer(r: Map<String, Any?>): SwitcherAnswer {
            val area = (r[RESULT_X] as? Float)?.let { PxRect(it, r[RESULT_Y] as Float, r[RESULT_W] as Float, r[RESULT_H] as Float) }
            return SwitcherAnswer(area, r[RESULT_WINDOW_W] as Int, r[RESULT_WINDOW_H] as Int, taken = r[RESULT_TAKEN] == true)
        }

        /** From the game process: [UsbCables]'s `stopIf(token)` in the main process, where the cable runs. Blocking. */
        fun usbCableStopIf(context: Context, token: Long) {
            channel(context).call(METHOD_USB_CABLE_STOP_IF, "", mapOf(ARG_TOKEN to token))
        }

        /** [UsbCableAnswer.token]: the start this call made, for [usbCableStopIf]; null when it made none. */
        class UsbCableAnswer(val status: UsbAutoStatus, val token: Long?)

        /** From the game process: the cable as [UsbCables] has it, started for this game when [start] (and none runs). Blocking. */
        fun usbCableAuto(context: Context, start: Boolean): UsbCableAnswer {
            val r = channel(context).call(METHOD_USB_CABLE_AUTO, "", mapOf(ARG_START to start))
            val status = UsbAutoStatus(UsbPeer.valueOf(r[RESULT_PEER] as String), UsbAutoLink.valueOf(r[RESULT_LINK] as String))
            return UsbCableAnswer(status, (r[RESULT_TOKEN] as? Long)?.takeIf { it != NO_TOKEN })
        }

        /** The calls from the game process, over the content resolver. */
        fun channel(context: Context): PrefsChannel {
            val resolver = context.applicationContext.contentResolver
            val uri = ("content://" + authority(context)).toUri()
            return PrefsChannel { method, name, args ->
                resolver.call(uri, method, name, encode(args))?.let(::decode) ?: error("No answer from the settings provider")
            }
        }

        private const val SCALARS = "v"
        private const val SETS = "s"
        private const val LISTS = "l"
        private const val MAPS = "m"

        /**
         * A Bundle cannot tell a `Set<String>` from a list (both go as an ArrayList), so each kind sits under its own
         * sub-bundle: scalars, sets, lists, nested maps.
         */
        @Suppress("UNCHECKED_CAST")
        fun encode(map: Map<String, Any?>): Bundle {
            val scalars = Bundle(); val sets = Bundle(); val lists = Bundle(); val maps = Bundle()
            for ((key, value) in map) when (value) {
                is Boolean -> scalars.putBoolean(key, value)
                is Int -> scalars.putInt(key, value)
                is Long -> scalars.putLong(key, value)
                is Float -> scalars.putFloat(key, value)
                is String -> scalars.putString(key, value)
                is Set<*> -> sets.putStringArrayList(key, ArrayList(value as Set<String>))
                is List<*> -> lists.putStringArrayList(key, ArrayList(value as List<String>))
                is Map<*, *> -> maps.putBundle(key, encode(value as Map<String, Any?>))
            }
            return Bundle().apply { putBundle(SCALARS, scalars); putBundle(SETS, sets); putBundle(LISTS, lists); putBundle(MAPS, maps) }
        }

        @Suppress("DEPRECATION")
        fun decode(bundle: Bundle): Map<String, Any?> {
            val out = HashMap<String, Any?>()
            bundle.getBundle(SCALARS)?.let { b -> b.keySet().forEach { out[it] = b.get(it) } }
            bundle.getBundle(SETS)?.let { b -> b.keySet().forEach { out[it] = HashSet(b.getStringArrayList(it).orEmpty()) } }
            bundle.getBundle(LISTS)?.let { b -> b.keySet().forEach { out[it] = ArrayList(b.getStringArrayList(it).orEmpty()) } }
            bundle.getBundle(MAPS)?.let { b -> b.keySet().forEach { out[it] = decode(b.getBundle(it)!!) } }
            return out
        }
    }
}

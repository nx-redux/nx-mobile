package com.nxredux.mobile.moonlight

import android.content.Context
import android.content.SharedPreferences
import android.preference.PreferenceManager
import com.nxredux.mobile.settings.Prefs
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The Keys tab's buttons, kept as JSON in the app's own preferences file (not Moonlight's: its preferences are streaming
 * options, and "Reset streaming settings" must not wipe the player's macros). Without a saved list the defaults show.
 */
class AndroidPadButtons(context: Context) : PadButtons {
    private val prefs = Prefs.open(context.applicationContext, FILE)
    private val state = MutableStateFlow(read())

    override val buttons: StateFlow<List<PadButton>> = state

    override fun set(buttons: List<PadButton>) {
        val kept = buttons.take(PadButton.MAX_BUTTONS)
        prefs.edit().putString(KEY, write(kept)).apply()
        state.value = kept
    }

    override fun reset() {
        prefs.edit().remove(KEY).apply()
        state.value = DEFAULT_PAD_BUTTONS
    }

    private fun read(): List<PadButton> {
        val json = prefs.getString(KEY, null) ?: return DEFAULT_PAD_BUTTONS
        return runCatching {
            val array = JSONArray(json)
            (0 until array.length()).map {
                val o = array.getJSONObject(it)
                PadButton(o.getString("id"), o.getString("label"), o.getString("script"))
            }
        }.getOrElse { DEFAULT_PAD_BUTTONS }
    }

    private fun write(list: List<PadButton>): String = JSONArray().also { array ->
        for (b in list) array.put(JSONObject().put("id", b.id).put("label", b.label).put("script", b.script))
    }.toString()

    private companion object {
        const val FILE = "nx_stream_pad"
        const val KEY = "buttons"
    }
}

/**
 * The bottom screen's options. They sit in the default preferences beside Moonlight's own, under the keys Settings →
 * Moonlight writes ([AndroidMoonlightSettings]): the trackpad's speed (percent), tapping, scrolling direction, the
 * tab the panel opens on, and whether the panel shows at all.
 */
@Suppress("DEPRECATION")
/** The console skins a stream can wear and their names in the settings; the first is the default. */
internal val STREAM_SKINS = listOf(
    com.nxredux.mobile.skin.SkinVariant.PS1 to "PlayStation",
    com.nxredux.mobile.skin.SkinVariant.WII_CLASSIC to "Classic Controller",
    com.nxredux.mobile.skin.SkinVariant.GC to "GameCube",
    com.nxredux.mobile.skin.SkinVariant.N64 to "Nintendo 64",
    com.nxredux.mobile.skin.SkinVariant.DC to "Dreamcast",
    com.nxredux.mobile.skin.SkinVariant.SINGLE to "NX (d-pad, A B X Y)",
)
internal const val SKIN = "nx_stream_skin"

class AndroidStreamPanelPrefs(context: Context) : StreamPanelPrefs {
    private val prefs: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
    private val state = MutableStateFlow(readTrackpad())

    // SharedPreferences keeps its listeners weakly: this field holds the one that follows the settings page.
    private val onChange = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == SPEED || key == TAP || key == NATURAL) state.value = readTrackpad()
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(onChange)
    }

    override val trackpad: StateFlow<TrackpadSettings> = state

    override val startTab: StreamPanelTab
        get() = StreamPanelTab.entries.firstOrNull { it.name == prefs.getString(TAB, null) } ?: StreamPanelTab.TRACKPAD

    override fun rememberTab(tab: StreamPanelTab) {
        prefs.edit().putString(TAB, tab.name).apply()
    }

    /** Settings → Moonlight → Bottom screen → Controller skin: the console's pad drawn round a stream. */
    val skin: com.nxredux.mobile.skin.SkinVariant
        get() = STREAM_SKINS.firstOrNull { it.first.name == prefs.getString(SKIN, null) }?.first ?: STREAM_SKINS.first().first

    /** Settings → Moonlight → Bottom screen → Show the panel while streaming. */
    val enabled: Boolean get() = prefs.getBoolean(ENABLED, true)

    private fun readTrackpad() = TrackpadSettings(
        speed = (prefs.getInt(SPEED, 100) / 100f).coerceIn(TrackpadSettings.MIN_SPEED, TrackpadSettings.MAX_SPEED),
        tapToClick = prefs.getBoolean(TAP, true),
        naturalScroll = prefs.getBoolean(NATURAL, false),
    )

    companion object {
        const val ENABLED = "nx_stream_panel"
        const val SPEED = "nx_trackpad_speed"
        const val TAP = "nx_trackpad_tap"
        const val NATURAL = "nx_trackpad_natural_scroll"
        const val TAB = "nx_panel_tab"
    }
}

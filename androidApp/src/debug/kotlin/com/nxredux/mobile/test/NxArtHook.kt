package com.nxredux.mobile.test

import android.content.Context
import android.content.Intent
import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.ui.AppState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * The art hooks of [NxTestReceiver], each through the running menu's [AppState] (the objects the screens use) off the main
 * thread, writing `<name>.json` with a state of "running", then "done" or "failed" (state, ok, detail and the hook's data).
 */
internal object NxArtHook {
    const val RESCAN = "art_rescan"
    const val DUMP = "art_dump"
    const val PICK = "art_pick"
    const val FETCH = "art_fetch"
    const val DELETE = "art_delete"
    const val BULK = "art_bulk"
    const val MOVED = "art_moved"

    fun rescan(app: Context, scope: CoroutineScope) = run(app, scope, RESCAN) { state ->
        // The rescan row's tap is a screen action: on the main thread, waited for from here.
        withContext(Dispatchers.Main) { state.rescanForTest() }
        emptyArray()
    }

    fun dump(app: Context, scope: CoroutineScope, intent: Intent) = run(app, scope, DUMP) { state ->
        val name = intent.getStringExtra("name") ?: return@run fail("name is required")
        val games = JSONArray()
        state.artDumpForTest(name).forEach { g ->
            val art = JSONObject()
            listOf(
                "box3d" to g.art.boxart, "box2d" to g.art.box2d, "screenshot" to g.art.screenshot, "wheel" to g.art.wheel,
                "mix" to g.art.mix, "square" to g.art.square, "landscape" to g.art.landscape, "portrait" to g.art.portrait, "hero" to g.art.hero,
            ).forEach { (kind, ref) -> art.put(kind, ref ?: JSONObject.NULL) }
            games.put(JSONObject().put("gamePath", g.gamePath).put("sourceId", g.sourceId).put("tag", g.tag).put("hidden", g.hidden).put("art", art))
        }
        arrayOf("games" to games)
    }

    fun pick(app: Context, scope: CoroutineScope, intent: Intent) = run(app, scope, PICK) { state ->
        val game = intent.getStringExtra("game") ?: return@run fail("game is required")
        val slot = slotOf(intent.getStringExtra("kind")) ?: return@run fail("kind must be an ArtSlot name")
        acted(state.artPickForTest(game, slot, intent.getIntExtra("index", 1)))
    }

    fun fetch(app: Context, scope: CoroutineScope, intent: Intent) = run(app, scope, FETCH) { state ->
        val game = intent.getStringExtra("game") ?: return@run fail("game is required")
        acted(state.artFetchForTest(game, intent.getBooleanExtra("replace", false)))
    }

    fun delete(app: Context, scope: CoroutineScope, intent: Intent) = run(app, scope, DELETE) { state ->
        val game = intent.getStringExtra("game") ?: return@run fail("game is required")
        val slot = slotOf(intent.getStringExtra("kind")) ?: return@run fail("kind must be an ArtSlot name")
        acted(state.artDeleteForTest(game, slot))
    }

    fun bulk(app: Context, scope: CoroutineScope, intent: Intent) = run(app, scope, BULK) { state ->
        val tag = intent.getStringExtra("tag") ?: return@run fail("tag is required")
        acted(state.artBulkForTest(tag))
    }

    fun moved(app: Context, scope: CoroutineScope, intent: Intent) = run(app, scope, MOVED) { state ->
        arrayOf("marker" to state.artMovedForTest(intent.getBooleanExtra("clear", false)))
    }

    private fun slotOf(name: String?): ArtSlot? = ArtSlot.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }

    private fun fail(reason: String): Array<Pair<String, Any?>> = arrayOf("ok" to false, "detail" to reason)

    private fun acted(r: AppState.ArtActionResult): Array<Pair<String, Any?>> =
        arrayOf("ok" to r.ok, "detail" to r.detail, "via" to r.via)

    private fun run(
        app: Context, scope: CoroutineScope, name: String, body: suspend (AppState) -> Array<Pair<String, Any?>>,
    ) {
        NxTestResults.write(app, name, "state" to "running")
        scope.launch(Dispatchers.Default) {
            val state = NxTestApp.state
            if (state == null) {
                NxTestResults.write(app, name, "state" to "failed", "ok" to false, "detail" to "no menu running")
                return@launch
            }
            val fields = try {
                body(state)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                NxTestResults.write(app, name, "state" to "failed", "ok" to false, "detail" to (t.message ?: t.javaClass.simpleName))
                return@launch
            }
            val ok = fields.firstOrNull { it.first == "ok" }?.second as? Boolean ?: true
            NxTestResults.write(app, name, "state" to (if (ok) "done" else "failed"), "ok" to ok, *fields.filter { it.first != "ok" }.toTypedArray())
        }
    }
}

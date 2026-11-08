package it.iu2tzo.stupisdr

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SavedServer(val name: String, val url: String)

/** Elenco dei server salvati (SharedPreferences, JSON). */
class ServerStore(context: Context) {
    private val prefs = context.getSharedPreferences("servers", Context.MODE_PRIVATE)

    fun load(): List<SavedServer> = try {
        val arr = JSONArray(prefs.getString("list", "[]"))
        List(arr.length()) { val o = arr.getJSONObject(it); SavedServer(o.getString("name"), o.getString("url")) }
    } catch (_: Exception) { emptyList() }

    fun save(list: List<SavedServer>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("name", it.name).put("url", it.url)) }
        prefs.edit().putString("list", arr.toString()).apply()
    }

    fun add(s: SavedServer): List<SavedServer> =
        (load().filterNot { it.url.equals(s.url, true) } + s).also(::save)

    /** Sostituisce un server mantenendone la posizione nell'elenco. */
    fun replace(old: SavedServer, new: SavedServer): List<SavedServer> {
        val cur = load()
        val i = cur.indexOfFirst { it.url == old.url }
        val out = (if (i < 0) cur + new else cur.toMutableList().also { it[i] = new })
            .let { l -> l.filterIndexed { idx, s -> idx == i || !s.url.equals(new.url, true) || i < 0 } }
        return out.also(::save)
    }

    fun remove(s: SavedServer): List<SavedServer> =
        load().filterNot { it.url == s.url }.also(::save)
}

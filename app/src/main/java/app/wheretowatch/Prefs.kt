package app.wheretowatch

import android.content.Context
import org.json.JSONObject

/** Settings stored only on this TV. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("prefs", Context.MODE_PRIVATE)

    var token: String
        get() = sp.getString("token", "") ?: ""
        set(v) { sp.edit().putString("token", v).apply() }

    val hasToken get() = token.isNotEmpty()

    /** The user's services: provider id -> name. */
    var myServices: Map<Int, String>
        get() = runCatching {
            val o = JSONObject(sp.getString("services", "{}") ?: "{}")
            o.keys().asSequence().associate { it.toInt() to o.getString(it) }
        }.getOrDefault(emptyMap())
        set(v) {
            val o = JSONObject()
            v.forEach { (id, name) -> o.put(id.toString(), name) }
            sp.edit().putString("services", o.toString()).apply()
        }

    /** Apps the user chose by hand: provider id -> package name. */
    var appFor: Map<Int, String>
        get() = runCatching {
            val o = JSONObject(sp.getString("apps", "{}") ?: "{}")
            o.keys().asSequence().associate { it.toInt() to o.getString(it) }
        }.getOrDefault(emptyMap())
        set(v) {
            val o = JSONObject()
            v.forEach { (id, pkg) -> o.put(id.toString(), pkg) }
            sp.edit().putString("apps", o.toString()).apply()
        }
}

package app.wheretowatch

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

/** A movie or TV show from a TMDB search. */
data class Title(
    val id: Int,
    val type: String, // "movie" or "tv"
    val name: String,
    val year: String,
    val posterPath: String?,
    val overview: String,
)

/** A streaming, rental or purchase service. */
data class Provider(val id: Int, val name: String, val logoPath: String?, val priority: Int)

/** One section of where-to-watch results, e.g. "Subscription". */
data class Category(val label: String, val providers: List<Provider>)

/** Where one title can be watched in one country. */
data class Availability(
    /** Every (category label, provider) pair, in display order. */
    val categories: List<Category>,
) {
    val isEmpty get() = categories.isEmpty()

    /** The user's own services that carry this title, each with the categories it appears in. */
    fun mine(myIds: Set<Int>): List<Pair<Provider, List<String>>> {
        val found = LinkedHashMap<Int, Pair<Provider, MutableList<String>>>()
        for (c in categories) for (p in c.providers) if (p.id in myIds) {
            found.getOrPut(p.id) { p to mutableListOf() }.second.add(c.label)
        }
        return found.values.map { it.first to it.second.toList() }
    }
}

class TokenRejectedException : IOException("TMDB did not accept the access token. Open Setup and enter it again.")

class Tmdb(private val token: () -> String) {

    fun search(query: String): List<Title> =
        parseSearch(get("/search/multi?include_adult=false&language=en-US&page=1&query=" + enc(query)))

    fun availability(type: String, id: Int): Availability =
        parseAvailability(get("/$type/$id/watch/providers"), REGION)

    /** All services TMDB lists for the region, movies and TV combined, most popular first. */
    fun providers(): List<Provider> {
        val q = "?language=en-US&watch_region=$REGION"
        return mergeProviders(
            parseProviderList(get("/watch/providers/movie$q"), REGION),
            parseProviderList(get("/watch/providers/tv$q"), REGION),
        )
    }

    /** Checks a token without saving it. Returns null if it works, otherwise a message. */
    fun check(candidate: String): String? {
        val r = Http.request("GET", "$BASE/configuration", auth(candidate))
        return when {
            r.ok -> null
            r.code == 401 -> "TMDB rejected that token (it said: ${statusMessage(r.body)}). " +
                "Make sure you pasted the long API Read Access Token, not the short API Key."
            else -> "TMDB answered with error ${r.code}: ${statusMessage(r.body)}"
        }
    }

    private fun get(path: String): JSONObject {
        val r = Http.request("GET", BASE + path, auth(token()))
        if (r.code == 401) throw TokenRejectedException()
        if (!r.ok) throw IOException("TMDB error ${r.code}: ${statusMessage(r.body)}")
        return JSONObject(r.body)
    }

    private fun auth(t: String) = mapOf("Authorization" to "Bearer $t", "Accept" to "application/json")

    companion object {
        const val BASE = "https://api.themoviedb.org/3"
        const val IMAGES = "https://image.tmdb.org/t/p/"
        const val REGION = "US"

        fun poster(path: String?) = path?.let { IMAGES + "w342" + it }
        fun logo(path: String?) = path?.let { IMAGES + "w92" + it }

        private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

        private fun statusMessage(body: String) =
            runCatching { JSONObject(body).optString("status_message") }.getOrNull()?.ifEmpty { null } ?: "no details"

        private fun JSONObject.str(key: String) = if (isNull(key)) "" else optString(key)

        /** Movies and TV shows only; people are dropped. */
        fun parseSearch(json: JSONObject): List<Title> {
            val arr = json.optJSONArray("results") ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                when (o.optString("media_type")) {
                    "movie" -> Title(o.getInt("id"), "movie", o.str("title"), o.str("release_date").take(4),
                        o.str("poster_path").ifEmpty { null }, o.str("overview"))
                    "tv" -> Title(o.getInt("id"), "tv", o.str("name"), o.str("first_air_date").take(4),
                        o.str("poster_path").ifEmpty { null }, o.str("overview"))
                    else -> null
                }
            }
        }

        /** TMDB's category keys, in the order and wording shown in the app. "free" and "ads" are shown together. */
        val CATEGORIES = listOf(
            "Subscription" to listOf("flatrate"),
            "Free" to listOf("free", "ads"),
            "Rent" to listOf("rent"),
            "Buy" to listOf("buy"),
        )

        fun parseAvailability(json: JSONObject, region: String): Availability {
            val r = json.optJSONObject("results")?.optJSONObject(region) ?: return Availability(emptyList())
            val cats = CATEGORIES.mapNotNull { (label, keys) ->
                val seen = HashSet<Int>()
                val list = keys.flatMap { k -> providerArray(r.optJSONArray(k)) }
                    .filter { seen.add(it.id) }
                    .sortedBy { it.priority }
                if (list.isEmpty()) null else Category(label, list)
            }
            return Availability(cats)
        }

        private fun providerArray(arr: JSONArray?): List<Provider> {
            if (arr == null) return emptyList()
            return (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Provider(o.getInt("provider_id"), o.str("provider_name"),
                    o.str("logo_path").ifEmpty { null }, o.optInt("display_priority", 999))
            }
        }

        fun parseProviderList(json: JSONObject, region: String): List<Provider> {
            val arr = json.optJSONArray("results") ?: return emptyList()
            return (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val prio = o.optJSONObject("display_priorities")?.optInt(region, 999) ?: 999
                Provider(o.getInt("provider_id"), o.str("provider_name"), o.str("logo_path").ifEmpty { null }, prio)
            }
        }

        fun mergeProviders(a: List<Provider>, b: List<Provider>): List<Provider> {
            val byId = LinkedHashMap<Int, Provider>()
            for (p in a + b) {
                val old = byId[p.id]
                if (old == null || p.priority < old.priority) byId[p.id] = p
            }
            return byId.values.sortedWith(compareBy({ it.priority }, { it.name.lowercase() }))
        }
    }
}

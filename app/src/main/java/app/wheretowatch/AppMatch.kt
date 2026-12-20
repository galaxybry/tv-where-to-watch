package app.wheretowatch

/** An app installed on the TV that can be launched. */
data class InstalledApp(val label: String, val pkg: String)

/**
 * Guesses which installed app belongs to a TMDB service name, e.g. "Disney Plus" -> "Disney+".
 * It only compares names, so it can miss or be wrong; the user can pick the app by hand instead.
 */
object AppMatch {

    fun norm(s: String): String =
        s.lowercase().replace("+", " plus ").replace("&", " and ")
            .replace(Regex("[^a-z0-9]+"), " ").trim()

    /** Names the service's app is likely to have, best first. */
    fun candidates(providerName: String): List<String> {
        val n = norm(providerName)
        return when {
            // Channels sold inside another service, and Amazon's rent/buy store, open in the parent app.
            n.endsWith("amazon channel") || n.startsWith("amazon prime video") || n == "amazon video" ->
                listOf("prime video", "amazon prime video")
            n.endsWith("apple tv channel") || n == "apple tv store" || n.startsWith("apple tv") ->
                listOf("apple tv")
            n.endsWith("roku premium channel") || n == "the roku channel" ->
                listOf("the roku channel", "roku channel")
            n == "hbo max" || n == "max" -> listOf("hbo max", "max")
            else -> {
                var core = n
                for (suffix in listOf(" with ads", " premium", " essential", " standard", " basic")) {
                    core = core.removeSuffix(suffix)
                }
                listOf(n, core).distinct()
            }
        }
    }

    fun find(providerName: String, apps: List<InstalledApp>): InstalledApp? {
        val wanted = candidates(providerName)
        val byName = apps.groupBy { norm(it.label) }
        // 1. An app with exactly one of the expected names.
        for (w in wanted) byName[w]?.singleOrNull()?.let { return it }
        // 2. Same, ignoring a trailing "tv" ("Tubi TV" / "Tubi", "Peacock" / "Peacock TV").
        //    Not for YouTube, where "YouTube TV" and "YouTube" are different services.
        fun base(s: String) = s.removeSuffix(" tv")
        val bases = wanted.map(::base).filter { it != "youtube" }
        val loose = apps.filter { base(norm(it.label)) in bases }
        return loose.singleOrNull()
    }
}

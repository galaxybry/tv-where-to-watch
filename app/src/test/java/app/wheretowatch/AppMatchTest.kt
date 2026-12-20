package app.wheretowatch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Provider names are real TMDB US names; app labels are examples, not confirmed Fire TV labels. */
class AppMatchTest {
    private val apps = listOf(
        InstalledApp("Netflix", "n"), InstalledApp("Disney+", "d"), InstalledApp("Hulu", "h"),
        InstalledApp("Prime Video", "p"), InstalledApp("Paramount+", "pp"), InstalledApp("Peacock TV", "pk"),
        InstalledApp("Tubi", "t"), InstalledApp("YouTube", "y"), InstalledApp("Max", "m"),
        InstalledApp("Apple TV", "a"), InstalledApp("The Roku Channel", "r"),
    )
    private fun pkg(name: String) = AppMatch.find(name, apps)?.pkg

    @Test fun exactAndPlusNames() {
        assertEquals("n", pkg("Netflix"))
        assertEquals("d", pkg("Disney Plus"))
        assertEquals("pp", pkg("Paramount Plus Premium"))
        assertEquals("pp", pkg("Paramount Plus Essential"))
    }

    @Test fun parentApps() {
        assertEquals("p", pkg("Amazon Prime Video"))
        assertEquals("p", pkg("Amazon Video"))
        assertEquals("p", pkg("HBO Max Amazon Channel"))
        assertEquals("a", pkg("Apple TV Store"))
        assertEquals("a", pkg("AMC Plus Apple TV channel"))
        assertEquals("r", pkg("MGM Plus Roku Premium Channel"))
        assertEquals("m", pkg("HBO Max"))
    }

    @Test fun trailingTv() {
        assertEquals("pk", pkg("Peacock Premium"))
        assertEquals("t", pkg("Tubi TV"))
    }

    @Test fun youTubeTvIsNotYouTube() {
        assertNull(pkg("YouTube TV"))
        assertEquals("y", pkg("YouTube"))
    }

    @Test fun unknownOrAmbiguousGivesNull() {
        assertNull(pkg("Crunchyroll"))
        assertNull(AppMatch.find("Hulu", listOf(InstalledApp("Hulu", "1"), InstalledApp("Hulu", "2"))))
    }
}

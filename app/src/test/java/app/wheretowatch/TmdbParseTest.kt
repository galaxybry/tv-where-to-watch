package app.wheretowatch

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Samples are trimmed copies of real TMDB responses. */
class TmdbParseTest {

    private val search = JSONObject("""
        {"page":1,"results":[
          {"id":136315,"media_type":"tv","name":"The Bear","first_air_date":"2022-06-23","poster_path":"/eKfVzzEazSIjJMrw9ADa2x8ksLz.jpg","overview":"x"},
          {"id":4240049,"media_type":"person","name":"The Bear","profile_path":null},
          {"id":550,"media_type":"movie","title":"Fight Club","release_date":"1999-10-15","poster_path":null,"overview":""},
          {"id":1,"media_type":"movie","title":"No Date","release_date":"","poster_path":"/a.jpg"}
        ]}""")

    @Test fun searchKeepsMoviesAndTvOnly() {
        val r = Tmdb.parseSearch(search)
        assertEquals(listOf(136315, 550, 1), r.map { it.id })
        assertEquals(Title(136315, "tv", "The Bear", "2022", "/eKfVzzEazSIjJMrw9ADa2x8ksLz.jpg", "x"), r[0])
        assertEquals(null, r[1].posterPath)
        assertEquals("", r[2].year)
    }

    private val movieProviders = JSONObject("""
        {"id":550,"results":{
          "US":{"link":"https://www.themoviedb.org/movie/550-fight-club/watch?locale=US",
            "ads":[{"logo_path":"/p.png","provider_id":300,"provider_name":"Pluto TV","display_priority":77}],
            "free":[{"logo_path":"/t.png","provider_id":73,"provider_name":"Tubi TV","display_priority":20},
                    {"logo_path":"/p.png","provider_id":300,"provider_name":"Pluto TV","display_priority":77}],
            "buy":[{"logo_path":"/a.png","provider_id":10,"provider_name":"Amazon Video","display_priority":11}],
            "rent":[{"logo_path":"/g.png","provider_id":3,"provider_name":"Google Play Movies","display_priority":25},
                    {"logo_path":"/a.png","provider_id":10,"provider_name":"Amazon Video","display_priority":11}]},
          "GB":{"flatrate":[{"logo_path":"/n.png","provider_id":8,"provider_name":"Netflix","display_priority":1}]}
        }}""")

    @Test fun availabilityGroupsAndOrders() {
        val a = Tmdb.parseAvailability(movieProviders, "US")
        assertEquals(listOf("Free", "Rent", "Buy"), a.categories.map { it.label })
        // free + ads merged, duplicates removed, sorted by priority
        assertEquals(listOf("Tubi TV", "Pluto TV"), a.categories[0].providers.map { it.name })
        assertEquals(listOf(10, 3), a.categories[1].providers.map { it.id })
    }

    @Test fun mineListsEachServiceOnceWithItsCategories() {
        val a = Tmdb.parseAvailability(movieProviders, "US")
        val mine = a.mine(setOf(10, 999))
        assertEquals(1, mine.size)
        assertEquals("Amazon Video", mine[0].first.name)
        assertEquals(listOf("Rent", "Buy"), mine[0].second)
    }

    @Test fun missingRegionIsEmpty() {
        assertTrue(Tmdb.parseAvailability(movieProviders, "FR").isEmpty)
        assertTrue(Tmdb.parseAvailability(JSONObject("""{"id":1,"results":{}}"""), "US").isEmpty)
    }

    @Test fun providerListUsesRegionPriorityAndMerges() {
        val movies = Tmdb.parseProviderList(JSONObject("""{"results":[
            {"display_priorities":{"US":2,"GB":0},"logo_path":"/n.png","provider_name":"Netflix","provider_id":8},
            {"display_priorities":{"GB":3},"logo_path":"/x.png","provider_name":"UK Only","provider_id":50}]}"""), "US")
        val tv = Tmdb.parseProviderList(JSONObject("""{"results":[
            {"display_priorities":{"US":1},"logo_path":"/n.png","provider_name":"Netflix","provider_id":8},
            {"display_priorities":{"US":5},"logo_path":"/h.png","provider_name":"Hulu","provider_id":15}]}"""), "US")
        val merged = Tmdb.mergeProviders(movies, tv)
        assertEquals(listOf(8, 15, 50), merged.map { it.id })
        assertEquals(1, merged[0].priority)
    }
}

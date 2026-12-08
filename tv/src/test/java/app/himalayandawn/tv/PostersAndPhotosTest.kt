package app.himalayandawn.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PostersAndPhotosTest {
    @Test
    fun posterEndpoints() {
        assertEquals("/trending/movie/week", PosterSources.endpoint("movie:trending"))
        assertEquals("/trending/tv/week", PosterSources.endpoint("tv:trending"))
        assertEquals("/tv/popular", PosterSources.endpoint("tv:popular"))
        assertEquals("/movie/top_rated", PosterSources.endpoint("movie:top_rated"))
        assertTrue(PosterSources.endpoint("movie:genre:18").startsWith("/discover/movie?with_genres=18"))
        assertTrue(PosterSources.endpoint("tv:genre:10765").startsWith("/discover/tv?with_genres=10765"))
    }

    @Test
    fun everyListedSourceHasAnEndpoint() {
        for ((key, _) in PosterSources.all) assertTrue(key, PosterSources.endpoint(key).startsWith("/"))
    }

    @Test
    fun uploadedNamesAreMadeSafe() {
        assertEquals("My_Trip_01", Backgrounds.safeName("My Trip 01.JPG"))
        assertEquals("photo", Backgrounds.safeName(""))
        assertEquals("a_b", Backgrounds.safeName("a/b.png"))
    }
}

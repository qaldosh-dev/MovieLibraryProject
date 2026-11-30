package com.example.movielibraryproject.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesBackupParserTest {
    @Test
    fun readsMovieWithNoteAndTimestamp() {
        val backup = FavoritesBackupParser.parse(
            """
            {
              "version": 1,
              "movies": [{
                "id": 1726,
                "title": "Iron Man",
                "year": 2008,
                "genres": ["Action"],
                "rating": 7.7,
                "overview": "Example overview",
                "note": "Пересмотреть",
                "addedAt": 1760000000000
              }]
            }
            """.trimIndent()
        )
        val movie = backup.movies.single()

        assertEquals(1726, movie.id)
        assertEquals("Пересмотреть", movie.note)
        assertEquals(1760000000000L, movie.addedAt)
    }

    @Test
    fun acceptsEmptyFavorites() {
        val backup = FavoritesBackupParser.parse("""{"version":1,"movies":[]}""")

        assertTrue(backup.movies.isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnsupportedVersion() {
        FavoritesBackupParser.parse("""{"version":2,"movies":[]}""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMalformedJson() {
        FavoritesBackupParser.parse("""{"version":1,"movies":[""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMovieWithMissingId() {
        FavoritesBackupParser.parse(
            """
            {
              "version": 1,
              "movies": [{
                "title": "Iron Man",
                "genres": ["Action"],
                "rating": 7.7,
                "overview": "Example overview",
                "note": "",
                "addedAt": 1760000000000
              }]
            }
            """.trimIndent()
        )
    }
}

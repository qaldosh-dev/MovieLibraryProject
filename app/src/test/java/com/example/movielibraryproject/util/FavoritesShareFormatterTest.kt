package com.example.movielibraryproject.util

import com.example.movielibraryproject.model.Movie
import org.junit.Assert.assertEquals
import org.junit.Test

class FavoritesShareFormatterTest {

    private fun movie(
        title: String = "Interstellar",
        year: Int = 2014,
        genre: String = "Science Fiction",
        genres: List<String> = listOf(genre)
    ) = Movie(
        id = 1,
        title = title,
        year = year,
        genre = genre,
        rating = 8.7,
        description = "",
        genres = genres
    )

    @Test
    fun formatsMovieWithYearAndGenre() {
        assertEquals(
            "Interstellar (2014) · Science Fiction",
            formatFavoritesForShare(listOf(movie()))
        )
    }

    @Test
    fun formatsMultipleMovies() {
        val movies = listOf(
            movie(),
            movie("Paddington", 2014, "Family")
        )

        assertEquals(
            "Interstellar (2014) · Science Fiction\nPaddington (2014) · Family",
            formatFavoritesForShare(movies)
        )
    }

    @Test
    fun handlesMissingYear() {
        assertEquals(
            "Interstellar · Science Fiction",
            formatFavoritesForShare(listOf(movie(year = 0)))
        )
    }

    @Test
    fun handlesMissingGenres() {
        assertEquals(
            "Interstellar (2014)",
            formatFavoritesForShare(listOf(movie(genre = "")))
        )
    }

    @Test
    fun handlesMultipleGenres() {
        assertEquals(
            "Interstellar (2014) · Science Fiction, Adventure",
            formatFavoritesForShare(
                listOf(movie(genres = listOf("Science Fiction", "Adventure")))
            )
        )
    }

    @Test
    fun handlesMissingMetadata() {
        assertEquals(
            "Interstellar",
            formatFavoritesForShare(
                listOf(movie(year = 0, genre = "", genres = emptyList()))
            )
        )
    }

    @Test
    fun handlesEmptyList() {
        assertEquals("", formatFavoritesForShare(emptyList()))
    }
}

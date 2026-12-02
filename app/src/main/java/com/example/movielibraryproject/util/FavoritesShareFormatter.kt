package com.example.movielibraryproject.util

import com.example.movielibraryproject.model.Movie

fun formatFavoritesForShare(movies: List<Movie>): String {
    return movies.joinToString("\n") { movie ->
        val title = movie.title
        val year = if (movie.year > 0) " (${movie.year})" else ""

        val genres = movie.genres
            .filter { it.isNotBlank() }
            .ifEmpty { listOf(movie.genre).filter { it.isNotBlank() } }
            .joinToString(", ")

        val genreText = if (genres.isNotBlank()) " · $genres" else ""

        "$title$year$genreText"
    }
}
